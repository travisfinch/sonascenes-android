package com.soundscapes.app.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.soundscapes.app.audio.AudioDynamics
import com.soundscapes.app.audio.PlaybackController
import com.soundscapes.app.audio.SoundscapePlaybackService
import com.soundscapes.app.model.Soundscape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Navigation destination between the spacious tablet soundscape gallery
 * and the full-screen immersive living visual player.
 */
enum class AppScreen {
    GALLERY,
    PLAYER
}

/**
 * Immutable UI state for the Soundscapes tablet experience.
 */
data class SoundscapesUiState(
    val screen: AppScreen = AppScreen.GALLERY,
    val activeSoundscape: Soundscape = Soundscape.THUNDERSTORM,
    val secondarySoundscape: Soundscape? = null,
    val blendMix: Float = 0.38f,
    val isPlaying: Boolean = false,
    val sleepTimerRemainingSeconds: Int? = null,
    val sleepTimerTotalSeconds: Int? = null,
    val showAmbientClock: Boolean = false,
    val dimDisplayMode: Boolean = false,
    val keepScreenOn: Boolean = true,
    val autoSwitchEnabled: Boolean = false,
    val autoSwitchIntervalMinutes: Int = 30,
    val autoSwitchRemainingSeconds: Int? = null,
    val autoSwitchScenicOnly: Boolean = true,
    val autoSwitchShuffle: Boolean = false,
    val touchPlayMode: Boolean = false,
    val pinScreenEnabled: Boolean = false
) {
    val hasSleepTimer: Boolean get() = sleepTimerRemainingSeconds != null && sleepTimerRemainingSeconds > 0
    val hasAutoSwitchCountdown: Boolean
        get() = autoSwitchEnabled && autoSwitchRemainingSeconds != null && autoSwitchRemainingSeconds > 0
    val activeSecondarySoundscape: Soundscape? get() = secondarySoundscape?.takeIf { it != activeSoundscape }
    val isBlending: Boolean get() = activeSecondarySoundscape != null
}

/**
 * Lightweight preference store abstraction for persisting user settings cleanly.
 */
interface SoundscapesPreferences {
    fun getLastSoundscapeId(): String?
    fun setLastSoundscapeId(id: String)
    fun getSecondarySoundscapeId(): String?
    fun setSecondarySoundscapeId(id: String?)
    fun getBlendMix(): Float
    fun setBlendMix(mix: Float)
    fun getShowClock(): Boolean
    fun setShowClock(enabled: Boolean)
    fun getKeepScreenOn(): Boolean
    fun setKeepScreenOn(enabled: Boolean)
    fun getAutoSwitchEnabled(): Boolean
    fun setAutoSwitchEnabled(enabled: Boolean)
    fun getAutoSwitchIntervalMinutes(): Int
    fun setAutoSwitchIntervalMinutes(minutes: Int)
    fun getAutoSwitchScenicOnly(): Boolean
    fun setAutoSwitchScenicOnly(scenicOnly: Boolean)
    fun getAutoSwitchShuffle(): Boolean
    fun setAutoSwitchShuffle(shuffle: Boolean)
}

class SharedPrefsSoundscapesPreferences(context: Context) : SoundscapesPreferences {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("soundscapes_prefs", Context.MODE_PRIVATE)

    override fun getLastSoundscapeId(): String? = prefs.getString("last_soundscape", null)
    override fun setLastSoundscapeId(id: String) = prefs.edit().putString("last_soundscape", id).apply()
    override fun getSecondarySoundscapeId(): String? = prefs.getString("secondary_soundscape", null)
    override fun setSecondarySoundscapeId(id: String?) = prefs.edit().putString("secondary_soundscape", id).apply()
    override fun getBlendMix(): Float = prefs.getFloat("blend_mix", 0.38f)
    override fun setBlendMix(mix: Float) = prefs.edit().putFloat("blend_mix", mix).apply()
    override fun getShowClock(): Boolean = prefs.getBoolean("show_clock", false)
    override fun setShowClock(enabled: Boolean) = prefs.edit().putBoolean("show_clock", enabled).apply()
    override fun getKeepScreenOn(): Boolean = prefs.getBoolean("keep_screen_on", true)
    override fun setKeepScreenOn(enabled: Boolean) = prefs.edit().putBoolean("keep_screen_on", enabled).apply()
    override fun getAutoSwitchEnabled(): Boolean = prefs.getBoolean("auto_switch_enabled", false)
    override fun setAutoSwitchEnabled(enabled: Boolean) = prefs.edit().putBoolean("auto_switch_enabled", enabled).apply()
    override fun getAutoSwitchIntervalMinutes(): Int = prefs.getInt("auto_switch_interval_min", 30)
    override fun setAutoSwitchIntervalMinutes(minutes: Int) = prefs.edit().putInt("auto_switch_interval_min", minutes).apply()
    override fun getAutoSwitchScenicOnly(): Boolean = prefs.getBoolean("auto_switch_scenic_only", true)
    override fun setAutoSwitchScenicOnly(scenicOnly: Boolean) = prefs.edit().putBoolean("auto_switch_scenic_only", scenicOnly).apply()
    override fun getAutoSwitchShuffle(): Boolean = prefs.getBoolean("auto_switch_shuffle", false)
    override fun setAutoSwitchShuffle(shuffle: Boolean) = prefs.edit().putBoolean("auto_switch_shuffle", shuffle).apply()
}

class SoundscapesViewModel(
    private val playbackController: PlaybackController,
    private val preferences: SoundscapesPreferences? = null,
    private val tickIntervalMs: Long = 1000L
) : ViewModel() {

    companion object {
        const val SLEEP_FADE_SECONDS = 15
        const val MIN_AUTO_SWITCH_MINUTES = 5
        const val MAX_AUTO_SWITCH_MINUTES = 120

        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SoundscapesViewModel(
                        playbackController = SoundscapePlaybackService.createController(context),
                        preferences = SharedPrefsSoundscapesPreferences(context)
                    ) as T
                }
            }
    }

    private val initialSoundscape = Soundscape.fromId(preferences?.getLastSoundscapeId())
    private val initialAutoSwitchEnabled = preferences?.getAutoSwitchEnabled() ?: false
    private val initialSecondary = if (initialAutoSwitchEnabled) {
        null
    } else {
        Soundscape.fromIdOrNull(preferences?.getSecondarySoundscapeId())
            ?.takeIf { it != initialSoundscape }
    }
    private val initialBlendMix = (preferences?.getBlendMix() ?: 0.38f).coerceIn(0f, 1f)
    private val initialAutoSwitchInterval = (preferences?.getAutoSwitchIntervalMinutes() ?: 30)
        .coerceIn(MIN_AUTO_SWITCH_MINUTES, MAX_AUTO_SWITCH_MINUTES)

    private val _uiState = MutableStateFlow(
        SoundscapesUiState(
            activeSoundscape = initialSoundscape,
            secondarySoundscape = initialSecondary,
            blendMix = initialBlendMix,
            showAmbientClock = preferences?.getShowClock() ?: false,
            keepScreenOn = preferences?.getKeepScreenOn() ?: true,
            autoSwitchEnabled = initialAutoSwitchEnabled,
            autoSwitchIntervalMinutes = initialAutoSwitchInterval,
            autoSwitchScenicOnly = preferences?.getAutoSwitchScenicOnly() ?: true,
            autoSwitchShuffle = preferences?.getAutoSwitchShuffle() ?: false
        )
    )
    val uiState: StateFlow<SoundscapesUiState> = _uiState.asStateFlow()

    val audioDynamics: StateFlow<AudioDynamics> = playbackController.dynamics

    private var sleepTimerJob: Job? = null
    private var autoSwitchJob: Job? = null
    private var autoSwitchOverrideSeconds: Int? = null
    private val shuffleRng = kotlin.random.Random(System.currentTimeMillis())

    init {
        if (!playbackController.state.value.isPlaying) {
            playbackController.selectSoundscape(initialSoundscape, autoPlay = false)
            playbackController.setSecondarySoundscape(initialSecondary)
            playbackController.setBlendMix(initialBlendMix)
            playbackController.setVolume(1.0f)
        }

        viewModelScope.launch {
            playbackController.state.collect { playback ->
                val wasPlaying = _uiState.value.isPlaying
                _uiState.update { current ->
                    current.copy(
                        activeSoundscape = playback.activeSoundscape,
                        secondarySoundscape = playback.secondarySoundscape,
                        blendMix = playback.blendMix,
                        isPlaying = playback.isPlaying
                    )
                }
                if (wasPlaying != playback.isPlaying) {
                    syncAutoSwitchJob(resetCountdown = playback.isPlaying)
                }
            }
        }
    }

    fun openAndPlaySoundscape(soundscape: Soundscape) {
        preferences?.setLastSoundscapeId(soundscape.id)
        playbackController.play(soundscape)
        _uiState.update {
            it.copy(
                screen = AppScreen.PLAYER,
                activeSoundscape = soundscape,
                isPlaying = true
            )
        }
        syncAutoSwitchJob(resetCountdown = true)
    }

    fun onSwipeToSoundscape(soundscape: Soundscape) {
        if (_uiState.value.activeSoundscape == soundscape) return
        preferences?.setLastSoundscapeId(soundscape.id)
        playbackController.selectSoundscape(soundscape, autoPlay = _uiState.value.isPlaying)
        _uiState.update { it.copy(activeSoundscape = soundscape) }
        syncAutoSwitchJob(resetCountdown = true)
    }

    fun setSecondarySoundscape(soundscape: Soundscape?) {
        val cleaned = soundscape?.takeIf { it != _uiState.value.activeSoundscape }
        preferences?.setSecondarySoundscapeId(cleaned?.id)
        playbackController.setSecondarySoundscape(cleaned)
        if (cleaned != null && _uiState.value.autoSwitchEnabled) {
            preferences?.setAutoSwitchEnabled(false)
            _uiState.update { it.copy(secondarySoundscape = cleaned, autoSwitchEnabled = false) }
            syncAutoSwitchJob(resetCountdown = false)
        } else {
            _uiState.update { it.copy(secondarySoundscape = cleaned) }
        }
    }

    fun setBlendMix(mix: Float) {
        val clamped = mix.coerceIn(0f, 1f)
        preferences?.setBlendMix(clamped)
        playbackController.setBlendMix(clamped)
        _uiState.update { it.copy(blendMix = clamped) }
    }

    fun onSceneTouch(normX: Float, normY: Float, intensity: Float) {
        val state = _uiState.value
        if (state.isPlaying && state.touchPlayMode) {
            playbackController.triggerSceneTouch(
                normX = normX.coerceIn(0f, 1f),
                normY = normY.coerceIn(0f, 1f),
                intensity = intensity.coerceIn(0f, 1f)
            )
        }
    }

    fun setTouchPlayMode(enabled: Boolean) {
        if (_uiState.value.touchPlayMode == enabled) return
        _uiState.update { it.copy(touchPlayMode = enabled) }
        syncAutoSwitchJob(resetCountdown = !enabled)
    }

    fun openImmersivePlayer() {
        _uiState.update { it.copy(screen = AppScreen.PLAYER) }
    }

    fun returnToGallery() {
        val wasLocked = _uiState.value.touchPlayMode
        _uiState.update { it.copy(screen = AppScreen.GALLERY, touchPlayMode = false) }
        if (wasLocked) {
            syncAutoSwitchJob(resetCountdown = true)
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value
        if (!current.isPlaying) {
            playbackController.setSleepFadeMultiplier(1f)
        }
        playbackController.togglePlayPause()
    }

    fun nextSoundscape() {
        playbackController.nextSoundscape()
        preferences?.setLastSoundscapeId(playbackController.state.value.activeSoundscape.id)
        syncAutoSwitchJob(resetCountdown = true)
    }

    fun previousSoundscape() {
        playbackController.previousSoundscape()
        preferences?.setLastSoundscapeId(playbackController.state.value.activeSoundscape.id)
        syncAutoSwitchJob(resetCountdown = true)
    }

    fun setShowAmbientClock(enabled: Boolean) {
        preferences?.setShowClock(enabled)
        _uiState.update { it.copy(showAmbientClock = enabled) }
    }

    fun setDimDisplayMode(enabled: Boolean) {
        _uiState.update { it.copy(dimDisplayMode = enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        preferences?.setKeepScreenOn(enabled)
        _uiState.update { it.copy(keepScreenOn = enabled) }
    }

    fun setPinScreenEnabled(enabled: Boolean) {
        _uiState.update { it.copy(pinScreenEnabled = enabled) }
    }

    fun setAutoSwitchEnabled(enabled: Boolean) {
        preferences?.setAutoSwitchEnabled(enabled)
        if (enabled && _uiState.value.secondarySoundscape != null) {
            preferences?.setSecondarySoundscapeId(null)
            playbackController.setSecondarySoundscape(null)
            _uiState.update { it.copy(autoSwitchEnabled = true, secondarySoundscape = null) }
        } else {
            _uiState.update { it.copy(autoSwitchEnabled = enabled) }
        }
        syncAutoSwitchJob(resetCountdown = true)
    }

    fun setAutoSwitchIntervalMinutes(minutes: Int) {
        val snapped = (((minutes + 2) / 5) * 5).coerceIn(MIN_AUTO_SWITCH_MINUTES, MAX_AUTO_SWITCH_MINUTES)
        autoSwitchOverrideSeconds = null
        preferences?.setAutoSwitchIntervalMinutes(snapped)
        _uiState.update { it.copy(autoSwitchIntervalMinutes = snapped) }
        syncAutoSwitchJob(resetCountdown = true)
    }

    fun setAutoSwitchScenicOnly(scenicOnly: Boolean) {
        preferences?.setAutoSwitchScenicOnly(scenicOnly)
        _uiState.update { it.copy(autoSwitchScenicOnly = scenicOnly) }
    }

    fun setAutoSwitchShuffle(shuffle: Boolean) {
        preferences?.setAutoSwitchShuffle(shuffle)
        _uiState.update { it.copy(autoSwitchShuffle = shuffle) }
    }

    internal fun setAutoSwitchIntervalSecondsForTest(seconds: Int) {
        autoSwitchOverrideSeconds = seconds.coerceAtLeast(1)
        syncAutoSwitchJob(resetCountdown = true)
    }

    private fun syncAutoSwitchJob(resetCountdown: Boolean) {
        val state = _uiState.value
        if (!state.autoSwitchEnabled || !state.isPlaying || state.touchPlayMode) {
            autoSwitchJob?.cancel()
            autoSwitchJob = null
            if (state.autoSwitchRemainingSeconds != null) {
                _uiState.update { it.copy(autoSwitchRemainingSeconds = null) }
            }
            return
        }
        if (autoSwitchJob?.isActive == true && !resetCountdown) return

        autoSwitchJob?.cancel()
        val initialWaitSeconds = autoSwitchOverrideSeconds ?: (state.autoSwitchIntervalMinutes * 60)
        _uiState.update { it.copy(autoSwitchRemainingSeconds = initialWaitSeconds) }

        autoSwitchJob = viewModelScope.launch {
            while (true) {
                val current = _uiState.value
                if (!current.autoSwitchEnabled || !current.isPlaying || current.touchPlayMode) break
                val waitSeconds = autoSwitchOverrideSeconds ?: (current.autoSwitchIntervalMinutes * 60)
                var remaining = waitSeconds
                _uiState.update { it.copy(autoSwitchRemainingSeconds = remaining) }
                while (remaining > 0) {
                    delay(tickIntervalMs)
                    remaining -= 1
                    val latest = _uiState.value
                    if (!latest.autoSwitchEnabled || !latest.isPlaying || latest.touchPlayMode) {
                        _uiState.update { it.copy(autoSwitchRemainingSeconds = null) }
                        return@launch
                    }
                    if (remaining > 0) {
                        _uiState.update { it.copy(autoSwitchRemainingSeconds = remaining) }
                    }
                }
                advanceAutoSwitchScene()
            }
            _uiState.update { it.copy(autoSwitchRemainingSeconds = null) }
        }
    }

    private fun advanceAutoSwitchScene() {
        val state = _uiState.value
        if (!state.autoSwitchEnabled || !state.isPlaying || state.touchPlayMode) return
        val pool = if (state.autoSwitchScenicOnly) Soundscape.scenic else Soundscape.all
        val current = state.activeSoundscape
        val next = if (state.autoSwitchShuffle) {
            val candidates = pool.filter { it != current }
            if (candidates.isNotEmpty()) candidates[shuffleRng.nextInt(candidates.size)] else current
        } else {
            val idx = pool.indexOf(current)
            if (idx >= 0) pool[(idx + 1) % pool.size] else pool.first()
        }
        if (next == current) return
        if (state.secondarySoundscape != null) {
            preferences?.setSecondarySoundscapeId(null)
            playbackController.setSecondarySoundscape(null)
        }
        preferences?.setLastSoundscapeId(next.id)
        playbackController.selectSoundscape(next, autoPlay = true)
        _uiState.update { it.copy(activeSoundscape = next, secondarySoundscape = null) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        playbackController.setSleepFadeMultiplier(1f)

        if (minutes == null || minutes <= 0) {
            _uiState.update {
                it.copy(sleepTimerRemainingSeconds = null, sleepTimerTotalSeconds = null)
            }
            return
        }

        startSleepTimerSeconds(minutes * 60)
    }

    internal fun startSleepTimerSeconds(totalSeconds: Int) {
        sleepTimerJob?.cancel()
        if (totalSeconds <= 0) {
            cancelSleepTimer()
            return
        }

        _uiState.update {
            it.copy(
                sleepTimerRemainingSeconds = totalSeconds,
                sleepTimerTotalSeconds = totalSeconds
            )
        }

        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                if (remaining <= SLEEP_FADE_SECONDS) {
                    val fade = remaining.toFloat() / SLEEP_FADE_SECONDS.toFloat()
                    playbackController.setSleepFadeMultiplier(fade)
                }
                delay(tickIntervalMs)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerRemainingSeconds = remaining) }
            }

            playbackController.pause()
            playbackController.setSleepFadeMultiplier(1f)
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    sleepTimerRemainingSeconds = null,
                    sleepTimerTotalSeconds = null
                )
            }
            syncAutoSwitchJob(resetCountdown = false)
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        playbackController.setSleepFadeMultiplier(1f)
        _uiState.update {
            it.copy(sleepTimerRemainingSeconds = null, sleepTimerTotalSeconds = null)
        }
    }
}
