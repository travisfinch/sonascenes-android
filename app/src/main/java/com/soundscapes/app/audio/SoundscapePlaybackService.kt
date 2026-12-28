package com.soundscapes.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.soundscapes.app.MainActivity
import com.soundscapes.app.R
import com.soundscapes.app.model.Soundscape
import kotlinx.coroutines.flow.StateFlow

/**
 * Foreground media playback service hosting [SoundscapeAudioEngine] and a [MediaSessionCompat]
 * so ambient soundscapes (including two-sound blends) continue seamlessly in the background
 * while publishing real-time [AudioDynamics] for organic scene reactivity, and stopping cleanly
 * when swiped away from Recents.
 */
class SoundscapePlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "soundscapes_ambient_playback"
        private const val NOTIFICATION_ID = 1007

        const val ACTION_PLAY = "com.soundscapes.app.action.PLAY"
        const val ACTION_PAUSE = "com.soundscapes.app.action.PAUSE"
        const val ACTION_TOGGLE = "com.soundscapes.app.action.TOGGLE"
        const val ACTION_SELECT = "com.soundscapes.app.action.SELECT"
        const val ACTION_SET_SECONDARY = "com.soundscapes.app.action.SET_SECONDARY"
        const val ACTION_SET_BLEND_MIX = "com.soundscapes.app.action.SET_BLEND_MIX"
        const val ACTION_NEXT = "com.soundscapes.app.action.NEXT"
        const val ACTION_PREVIOUS = "com.soundscapes.app.action.PREVIOUS"
        const val ACTION_SET_VOLUME = "com.soundscapes.app.action.SET_VOLUME"
        const val ACTION_SET_FADE = "com.soundscapes.app.action.SET_FADE"
        const val ACTION_STOP = "com.soundscapes.app.action.STOP"

        const val EXTRA_SOUNDSCAPE_ID = "extra_soundscape_id"
        const val EXTRA_AUTO_PLAY = "extra_auto_play"
        const val EXTRA_BLEND_MIX = "extra_blend_mix"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_FADE = "extra_fade"

        fun createController(context: Context): PlaybackController =
            ServicePlaybackController(context.applicationContext)
    }

    private lateinit var audioEngine: SoundscapeAudioEngine
    private lateinit var mediaSession: MediaSessionCompat
    private var fadeMultiplier: Float = 1f
    private var isForeground: Boolean = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        audioEngine = SoundscapeAudioEngine(
            context = this,
            onAudioFocusLost = {
                SoundscapePlaybackBus.update { it.copy(isPlaying = false) }
                updateMediaSessionAndNotification()
            },
            onAudioDynamics = { dynamics ->
                SoundscapePlaybackBus.emitDynamics(dynamics)
            }
        )

        mediaSession = MediaSessionCompat(this, "SoundscapesSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = handlePlay(SoundscapePlaybackBus.state.value.activeSoundscape)
                override fun onPause() = handlePause()
                override fun onSkipToNext() = handleStep(1)
                override fun onSkipToPrevious() = handleStep(-1)
                override fun onStop() = handleStop()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val id = intent.getStringExtra(EXTRA_SOUNDSCAPE_ID)
                val target = if (id != null) Soundscape.fromId(id) else SoundscapePlaybackBus.state.value.activeSoundscape
                handlePlay(target)
            }
            ACTION_PAUSE -> handlePause()
            ACTION_TOGGLE -> {
                val current = SoundscapePlaybackBus.state.value
                if (current.isPlaying) handlePause() else handlePlay(current.activeSoundscape)
            }
            ACTION_SELECT -> {
                val target = Soundscape.fromId(intent.getStringExtra(EXTRA_SOUNDSCAPE_ID))
                val autoPlay = intent.getBooleanExtra(EXTRA_AUTO_PLAY, false)
                handleSelect(target, autoPlay)
            }
            ACTION_SET_SECONDARY -> {
                val secondary = Soundscape.fromIdOrNull(intent.getStringExtra(EXTRA_SOUNDSCAPE_ID))
                SoundscapePlaybackBus.update { it.copy(secondarySoundscape = secondary) }
                audioEngine.selectSecondarySoundscape(secondary)
                if (SoundscapePlaybackBus.state.value.isPlaying || isForeground) {
                    updateMediaSessionAndNotification()
                }
            }
            ACTION_SET_BLEND_MIX -> {
                val mix = intent.getFloatExtra(EXTRA_BLEND_MIX, SoundscapePlaybackBus.state.value.blendMix)
                    .coerceIn(0f, 1f)
                SoundscapePlaybackBus.update { it.copy(blendMix = mix) }
                audioEngine.setBlendMix(mix)
            }
            ACTION_NEXT -> handleStep(1)
            ACTION_PREVIOUS -> handleStep(-1)
            ACTION_SET_VOLUME -> {
                val vol = intent.getFloatExtra(EXTRA_VOLUME, SoundscapePlaybackBus.state.value.volume)
                    .coerceIn(0f, 1f)
                SoundscapePlaybackBus.update { it.copy(volume = vol) }
                audioEngine.setVolume(vol * fadeMultiplier)
            }
            ACTION_SET_FADE -> {
                fadeMultiplier = intent.getFloatExtra(EXTRA_FADE, 1f).coerceIn(0f, 1f)
                audioEngine.setVolume(SoundscapePlaybackBus.state.value.volume * fadeMultiplier)
            }
            ACTION_STOP -> handleStop()
        }
        return START_NOT_STICKY
    }

    private fun handlePlay(soundscape: Soundscape) {
        fadeMultiplier = 1f
        val state = SoundscapePlaybackBus.state.value
        audioEngine.selectSoundscape(soundscape, crossfade = state.isPlaying)
        audioEngine.selectSecondarySoundscape(state.secondarySoundscape)
        audioEngine.setBlendMix(state.blendMix)
        audioEngine.setVolume(state.volume * fadeMultiplier)
        audioEngine.play()

        SoundscapePlaybackBus.update {
            it.copy(activeSoundscape = soundscape, isPlaying = true)
        }
        updateMediaSessionAndNotification()
    }

    private fun handleSelect(soundscape: Soundscape, autoPlay: Boolean) {
        val current = SoundscapePlaybackBus.state.value
        val shouldPlay = autoPlay || current.isPlaying
        audioEngine.selectSoundscape(soundscape, crossfade = current.isPlaying)
        audioEngine.selectSecondarySoundscape(current.secondarySoundscape)
        audioEngine.setBlendMix(current.blendMix)
        if (shouldPlay) {
            fadeMultiplier = 1f
            audioEngine.setVolume(current.volume)
            audioEngine.play()
        }
        SoundscapePlaybackBus.update {
            it.copy(activeSoundscape = soundscape, isPlaying = shouldPlay)
        }
        if (shouldPlay || isForeground) {
            updateMediaSessionAndNotification()
        }
    }

    private fun handlePause() {
        audioEngine.pause()
        SoundscapePlaybackBus.update { it.copy(isPlaying = false) }
        updateMediaSessionAndNotification()
        stopForeground(STOP_FOREGROUND_DETACH)
        isForeground = false
    }

    private fun handleStep(delta: Int) {
        val all = Soundscape.all
        val current = SoundscapePlaybackBus.state.value
        val currentIndex = all.indexOf(current.activeSoundscape).coerceAtLeast(0)
        val nextIndex = (currentIndex + delta + all.size) % all.size
        handleSelect(all[nextIndex], autoPlay = current.isPlaying)
    }

    private fun handleStop() {
        audioEngine.pause()
        SoundscapePlaybackBus.emitDynamics(AudioDynamics.IDLE)
        SoundscapePlaybackBus.update { it.copy(isPlaying = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        isForeground = false
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        handleStop()
        super.onTaskRemoved(rootIntent)
    }

    private fun updateMediaSessionAndNotification() {
        val state = SoundscapePlaybackBus.state.value
        val soundscape = state.activeSoundscape
        val secondary = state.secondarySoundscape?.takeIf { it != soundscape }
        val sceneTitle = if (secondary != null) {
            "${soundscape.title} + ${secondary.title}"
        } else {
            soundscape.title
        }
        val displayTitle = "SoundScenes · $sceneTitle"
        val displaySubtitle = if (secondary != null) {
            "Blended ambient scene"
        } else {
            soundscape.subtitle
        }

        val artwork = SoundscapeMediaArtwork.getOrCreate(soundscape, secondary)

        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, displayTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "SoundScenes")
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, displaySubtitle)
            .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artwork)
            .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, artwork)
            .build()
        mediaSession.setMetadata(metadata)

        val playbackState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_STOP
            )
            .setState(
                if (state.isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN,
                1f
            )
            .build()
        mediaSession.setPlaybackState(playbackState)

        val accentColor = soundscape.primaryColor.toArgb()
        val notification = buildNotification(displayTitle, displaySubtitle, state.isPlaying, artwork, accentColor)
        if (state.isPlaying) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForeground = true
        } else {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artwork: android.graphics.Bitmap,
        accentColor: Int
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = servicePendingIntent(ACTION_PREVIOUS, 1)
        val toggleIntent = servicePendingIntent(ACTION_TOGGLE, 2)
        val nextIntent = servicePendingIntent(ACTION_NEXT, 3)

        val toggleIcon = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val toggleLabel = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_soundscapes)
            .setLargeIcon(artwork)
            .setColor(accentColor)
            .setColorized(true)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(toggleIcon, toggleLabel, toggleIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, SoundscapePlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        audioEngine.release()
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class ServicePlaybackController(
        private val appContext: Context
    ) : PlaybackController {

        override val state: StateFlow<PlaybackState> = SoundscapePlaybackBus.state
        override val dynamics: StateFlow<AudioDynamics> = SoundscapePlaybackBus.dynamics

        override fun play(soundscape: Soundscape) {
            val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_SOUNDSCAPE_ID, soundscape.id)
            }
            ContextCompat.startForegroundService(appContext, intent)
        }

        override fun selectSoundscape(soundscape: Soundscape, autoPlay: Boolean) {
            val current = SoundscapePlaybackBus.state.value
            if (!current.isPlaying && !autoPlay) {
                SoundscapePlaybackBus.update { it.copy(activeSoundscape = soundscape) }
                return
            }
            val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                action = ACTION_SELECT
                putExtra(EXTRA_SOUNDSCAPE_ID, soundscape.id)
                putExtra(EXTRA_AUTO_PLAY, autoPlay)
            }
            if (autoPlay || current.isPlaying) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
        }

        override fun setSecondarySoundscape(soundscape: Soundscape?) {
            SoundscapePlaybackBus.update { it.copy(secondarySoundscape = soundscape) }
            if (SoundscapePlaybackBus.state.value.isPlaying) {
                val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                    action = ACTION_SET_SECONDARY
                    putExtra(EXTRA_SOUNDSCAPE_ID, soundscape?.id)
                }
                appContext.startService(intent)
            }
        }

        override fun setBlendMix(mix: Float) {
            val clamped = mix.coerceIn(0f, 1f)
            SoundscapePlaybackBus.update { it.copy(blendMix = clamped) }
            if (SoundscapePlaybackBus.state.value.isPlaying) {
                val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                    action = ACTION_SET_BLEND_MIX
                    putExtra(EXTRA_BLEND_MIX, clamped)
                }
                appContext.startService(intent)
            }
        }

        override fun togglePlayPause() {
            val current = SoundscapePlaybackBus.state.value
            if (current.isPlaying) {
                pause()
            } else {
                play(current.activeSoundscape)
            }
        }

        override fun pause() {
            val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                action = ACTION_PAUSE
            }
            appContext.startService(intent)
        }

        override fun nextSoundscape() {
            val current = SoundscapePlaybackBus.state.value
            val all = Soundscape.all
            val next = all[(all.indexOf(current.activeSoundscape) + 1) % all.size]
            selectSoundscape(next, autoPlay = current.isPlaying)
        }

        override fun previousSoundscape() {
            val current = SoundscapePlaybackBus.state.value
            val all = Soundscape.all
            val prev = all[(all.indexOf(current.activeSoundscape) - 1 + all.size) % all.size]
            selectSoundscape(prev, autoPlay = current.isPlaying)
        }

        override fun setVolume(volume: Float) {
            val clamped = volume.coerceIn(0f, 1f)
            SoundscapePlaybackBus.update { it.copy(volume = clamped) }
            if (SoundscapePlaybackBus.state.value.isPlaying) {
                val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                    action = ACTION_SET_VOLUME
                    putExtra(EXTRA_VOLUME, clamped)
                }
                appContext.startService(intent)
            }
        }

        override fun setSleepFadeMultiplier(multiplier: Float) {
            if (!SoundscapePlaybackBus.state.value.isPlaying) return
            val intent = Intent(appContext, SoundscapePlaybackService::class.java).apply {
                action = ACTION_SET_FADE
                putExtra(EXTRA_FADE, multiplier.coerceIn(0f, 1f))
            }
            appContext.startService(intent)
        }

        override fun triggerSceneTouch(normX: Float, normY: Float, intensity: Float) {
            if (!SoundscapePlaybackBus.state.value.isPlaying) return
            SoundscapePlaybackBus.emitTouch(normX, normY, intensity)
        }
    }
}
