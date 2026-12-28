package com.soundscapes.app.audio

import com.soundscapes.app.model.Soundscape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared playback state synchronized between [SoundscapePlaybackService]
 * (notification/media controls) and the UI [com.soundscapes.app.viewmodel.SoundscapesViewModel].
 */
data class PlaybackState(
    val activeSoundscape: Soundscape = Soundscape.THUNDERSTORM,
    val secondarySoundscape: Soundscape? = null,
    val blendMix: Float = 0.38f,
    val isPlaying: Boolean = false,
    val volume: Float = 1.0f
)

/**
 * Abstraction over playback control to decouple [com.soundscapes.app.viewmodel.SoundscapesViewModel]
 * from Android service lifecycle details and enable pure JVM unit testing.
 */
interface PlaybackController {
    val state: StateFlow<PlaybackState>
    val dynamics: StateFlow<AudioDynamics>
    fun play(soundscape: Soundscape)
    fun selectSoundscape(soundscape: Soundscape, autoPlay: Boolean = false)
    fun setSecondarySoundscape(soundscape: Soundscape?)
    fun setBlendMix(mix: Float)
    fun togglePlayPause()
    fun pause()
    fun nextSoundscape()
    fun previousSoundscape()
    fun setVolume(volume: Float)
    fun setSleepFadeMultiplier(multiplier: Float)
    fun triggerSceneTouch(normX: Float, normY: Float, intensity: Float) {}
}

/**
 * Process-scoped state repository updated by [SoundscapePlaybackService],
 * including a lock-free real-time channel for Living Touch Interaction impulses.
 */
object SoundscapePlaybackBus {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _dynamics = MutableStateFlow(AudioDynamics.IDLE)
    val dynamics: StateFlow<AudioDynamics> = _dynamics.asStateFlow()

    @Volatile
    var latestTouchX: Float = 0.5f
        private set

    @Volatile
    var latestTouchY: Float = 0.5f
        private set

    @Volatile
    var latestTouchIntensity: Float = 0f
        private set

    private val touchCounter = java.util.concurrent.atomic.AtomicLong(0L)

    fun currentTouchSequence(): Long = touchCounter.get()

    fun emitTouch(normX: Float, normY: Float, intensity: Float) {
        latestTouchX = normX.coerceIn(0f, 1f)
        latestTouchY = normY.coerceIn(0f, 1f)
        latestTouchIntensity = intensity.coerceIn(0f, 1f)
        touchCounter.incrementAndGet()
    }

    fun update(transform: (PlaybackState) -> PlaybackState) {
        _state.update(transform)
    }

    fun emitDynamics(frame: AudioDynamics) {
        _dynamics.value = frame
    }
}
