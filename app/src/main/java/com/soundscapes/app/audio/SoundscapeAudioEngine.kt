package com.soundscapes.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.soundscapes.app.model.Soundscape
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Streams real-time stereo audio from [SoundscapeSynthesizer] to Android's [AudioTrack]
 * on a dedicated high-priority audio thread with AudioFocus management and lightweight
 * real-time [AudioDynamics] extraction to subtly animate each living scene.
 */
class SoundscapeAudioEngine(
    context: Context,
    private val onAudioFocusLost: () -> Unit = {},
    private val onAudioDynamics: (AudioDynamics) -> Unit = {}
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val synthesizer = SoundscapeSynthesizer()
    private val dynamicsAnalyzer = AudioDynamicsAnalyzer()
    private val isRunning = AtomicBoolean(false)
    private var renderThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var isPlayingState = false

    @Volatile
    private var duckMultiplier = 1f

    @Volatile
    private var baseVolume = 0.78f

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pause()
                onAudioFocusLost()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                synthesizer.setPlaying(false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckMultiplier = 0.35f
                synthesizer.volume = baseVolume * duckMultiplier
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckMultiplier = 1f
                synthesizer.volume = baseVolume
                if (isPlayingState) {
                    synthesizer.setPlaying(true)
                }
            }
        }
    }

    fun selectSoundscape(soundscape: Soundscape, crossfade: Boolean = true) {
        synthesizer.selectSoundscape(soundscape, crossfade)
    }

    fun selectSecondarySoundscape(soundscape: Soundscape?) {
        synthesizer.selectSecondarySoundscape(soundscape)
    }

    fun setBlendMix(mix: Float) {
        synthesizer.blendMix = mix.coerceIn(0f, 1f)
    }

    fun setVolume(volume: Float) {
        baseVolume = volume.coerceIn(0f, 1f)
        synthesizer.volume = baseVolume * duckMultiplier
    }

    fun play() {
        isPlayingState = true
        requestAudioFocus()
        ensureThreadStarted()
        synthesizer.volume = baseVolume * duckMultiplier
        synthesizer.setPlaying(true)
    }

    fun pause() {
        isPlayingState = false
        synthesizer.setPlaying(false)
        abandonAudioFocus()
        onAudioDynamics(AudioDynamics.IDLE)
    }

    fun release() {
        isPlayingState = false
        isRunning.set(false)
        synthesizer.setPlaying(false)
        abandonAudioFocus()
        try {
            renderThread?.join(500)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        renderThread = null
        releaseTrack()
        onAudioDynamics(AudioDynamics.IDLE)
    }

    private fun requestAudioFocus() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = request
        audioManager.requestAudioFocus(request)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    @Synchronized
    private fun ensureThreadStarted() {
        if (isRunning.get()) return
        isRunning.set(true)

        val sampleRate = SoundscapeSynthesizer.DEFAULT_SAMPLE_RATE
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        val chunkSamples = 2048 // 1024 stereo frames (~23 ms latency, ~43 Hz dynamics cadence)
        val pcmBuffer = ShortArray(chunkSamples)

        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var lastTouchSeq = SoundscapePlaybackBus.currentTouchSequence()
            while (isRunning.get()) {
                val touchSeq = SoundscapePlaybackBus.currentTouchSequence()
                if (touchSeq != lastTouchSeq) {
                    lastTouchSeq = touchSeq
                    synthesizer.triggerTouch(
                        SoundscapePlaybackBus.latestTouchX,
                        SoundscapePlaybackBus.latestTouchY,
                        SoundscapePlaybackBus.latestTouchIntensity
                    )
                }
                synthesizer.renderPcm16(pcmBuffer, chunkSamples)
                val dynamics = dynamicsAnalyzer.analyzeInterleavedPcm16(pcmBuffer, chunkSamples)
                onAudioDynamics(dynamics)
                val written = track.write(pcmBuffer, 0, chunkSamples, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    break
                }
            }
            releaseTrack()
        }, "SoundscapesAudioThread")
        thread.start()
        renderThread = thread
    }

    @Synchronized
    private fun releaseTrack() {
        audioTrack?.let { track ->
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            } catch (_: IllegalStateException) {
                // Already released
            }
        }
        audioTrack = null
    }
}
