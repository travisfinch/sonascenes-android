package com.soundscapes.app

import com.soundscapes.app.audio.AudioDynamics
import com.soundscapes.app.audio.PlaybackController
import com.soundscapes.app.audio.PlaybackState
import com.soundscapes.app.model.Soundscape
import com.soundscapes.app.viewmodel.AppScreen
import com.soundscapes.app.viewmodel.SoundscapesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SoundscapesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun tappingSoundscapeStartsPlaybackAndOpensImmersivePlayer() = runTest {
        val fakeController = FakePlaybackController()
        val vm = SoundscapesViewModel(fakeController, preferences = null, tickIntervalMs = 1000L)
        runCurrent()

        vm.openAndPlaySoundscape(Soundscape.FOREST)
        runCurrent()

        assertEquals(AppScreen.PLAYER, vm.uiState.value.screen)
        assertEquals(Soundscape.FOREST, vm.uiState.value.activeSoundscape)
        assertTrue(vm.uiState.value.isPlaying)

        vm.returnToGallery()
        assertEquals(AppScreen.GALLERY, vm.uiState.value.screen)
        assertTrue(vm.uiState.value.isPlaying)
    }

    @Test
    fun swipingUpdatesActiveSoundscapeWhilePreservingPlayback() = runTest {
        val fakeController = FakePlaybackController()
        val vm = SoundscapesViewModel(fakeController, preferences = null, tickIntervalMs = 1000L)
        vm.openAndPlaySoundscape(Soundscape.THUNDERSTORM)
        runCurrent()

        vm.onSwipeToSoundscape(Soundscape.NIGHT_TRAIN)
        runCurrent()

        assertEquals(Soundscape.NIGHT_TRAIN, vm.uiState.value.activeSoundscape)
        assertTrue(vm.uiState.value.isPlaying)
    }

    @Test
    fun twoSoundBlendingConfiguresLayerAndClampsMix() = runTest {
        val fakeController = FakePlaybackController()
        val vm = SoundscapesViewModel(fakeController, preferences = null)
        vm.openAndPlaySoundscape(Soundscape.THUNDERSTORM)
        runCurrent()

        vm.setSecondarySoundscape(Soundscape.FIREPLACE)
        vm.setBlendMix(0.62f)
        runCurrent()

        assertTrue(vm.uiState.value.isBlending)
        assertEquals(Soundscape.FIREPLACE, vm.uiState.value.activeSecondarySoundscape)
        assertEquals(0.62f, vm.uiState.value.blendMix, 0.001f)

        vm.setSecondarySoundscape(Soundscape.THUNDERSTORM)
        runCurrent()
        assertFalse(vm.uiState.value.isBlending)
        assertNull(vm.uiState.value.secondarySoundscape)
    }

    @Test
    fun sleepTimerCountsDownAppliesFadeAndPausesAtZero() = runTest {
        val fakeController = FakePlaybackController()
        val vm = SoundscapesViewModel(fakeController, preferences = null, tickIntervalMs = 1000L)
        vm.openAndPlaySoundscape(Soundscape.NIGHT)
        runCurrent()

        vm.startSleepTimerSeconds(5)
        runCurrent()
        assertEquals(5, vm.uiState.value.sleepTimerRemainingSeconds)
        assertTrue(fakeController.lastFadeMultiplier < 1f)

        advanceTimeBy(3000L)
        runCurrent()
        assertEquals(2, vm.uiState.value.sleepTimerRemainingSeconds)

        advanceTimeBy(2000L)
        runCurrent()
        assertFalse(vm.uiState.value.isPlaying)
        assertNull(vm.uiState.value.sleepTimerRemainingSeconds)
        assertEquals(1f, fakeController.lastFadeMultiplier, 0.001f)
    }

    @Test
    fun audioInitializesAtFullReferenceGain() = runTest {
        val fakeController = FakePlaybackController()
        SoundscapesViewModel(fakeController, preferences = null)
        runCurrent()

        assertEquals(1f, fakeController.state.value.volume, 0.001f)
    }

    @Test
    fun autoSwitchCyclesScenicOnlyOrAllTwelveAndStopsOnPause() = runTest {
        val fakeController = FakePlaybackController()
        val vm = SoundscapesViewModel(fakeController, preferences = null, tickIntervalMs = 1000L)
        vm.openAndPlaySoundscape(Soundscape.NIGHT_TRAIN)
        runCurrent()

        // Interval slider snaps cleanly to 5-minute increments within 5..120
        vm.setAutoSwitchIntervalMinutes(37)
        assertEquals(35, vm.uiState.value.autoSwitchIntervalMinutes)

        // Enabling Auto-Switch disables any active secondary blend
        vm.setSecondarySoundscape(Soundscape.FIREPLACE)
        runCurrent()
        assertTrue(vm.uiState.value.isBlending)

        // 9 Scenic mode: NIGHT_TRAIN wraps back to FIREPLACE (skipping Soft/Dark/Resonance)
        vm.setAutoSwitchScenicOnly(true)
        vm.setAutoSwitchShuffle(false)
        vm.setAutoSwitchEnabled(true)
        vm.setAutoSwitchIntervalSecondsForTest(3)
        runCurrent()
        assertFalse(vm.uiState.value.isBlending)
        assertNull(vm.uiState.value.secondarySoundscape)
        assertEquals(3, vm.uiState.value.autoSwitchRemainingSeconds)

        advanceTimeBy(1000L)
        runCurrent()
        assertEquals(2, vm.uiState.value.autoSwitchRemainingSeconds)

        advanceTimeBy(2000L)
        runCurrent()
        assertEquals(Soundscape.FIREPLACE, vm.uiState.value.activeSoundscape)
        assertFalse(vm.uiState.value.isBlending)
        assertEquals(3, vm.uiState.value.autoSwitchRemainingSeconds)

        // All 12 mode: NIGHT_TRAIN advances into SOFT_NOISE
        vm.onSwipeToSoundscape(Soundscape.NIGHT_TRAIN)
        vm.setAutoSwitchScenicOnly(false)
        vm.setAutoSwitchIntervalSecondsForTest(2)
        runCurrent()
        assertEquals(2, vm.uiState.value.autoSwitchRemainingSeconds)

        advanceTimeBy(2000L)
        runCurrent()
        assertEquals(Soundscape.SOFT_NOISE, vm.uiState.value.activeSoundscape)

        // Pausing stops auto-switch and clears active countdown
        vm.togglePlayPause()
        runCurrent()
        assertFalse(vm.uiState.value.isPlaying)
        assertNull(vm.uiState.value.autoSwitchRemainingSeconds)
        advanceTimeBy(6000L)
        runCurrent()
        assertEquals(Soundscape.SOFT_NOISE, vm.uiState.value.activeSoundscape)

        // Selecting a blended layer turns Auto-Switch back off
        vm.setSecondarySoundscape(Soundscape.OCEAN)
        runCurrent()
        assertTrue(vm.uiState.value.isBlending)
        assertFalse(vm.uiState.value.autoSwitchEnabled)
    }

    @Test
    fun touchPlayModeGatesSceneTouchLocksAutoSwitchAndClampsCoordinates() = runTest {
        val fakeController = FakePlaybackController()
        val vm = SoundscapesViewModel(fakeController, preferences = null, tickIntervalMs = 1000L)
        vm.openAndPlaySoundscape(Soundscape.NIGHT)
        vm.setAutoSwitchScenicOnly(true)
        vm.setAutoSwitchShuffle(false)
        vm.setAutoSwitchEnabled(true)
        vm.setAutoSwitchIntervalSecondsForTest(2)
        runCurrent()

        // Normal calm mode ignores touch audio impulses
        vm.onSceneTouch(normX = 0.5f, normY = 0.5f, intensity = 0.8f)
        assertEquals(0, fakeController.touchCount)

        // Enabling Touch Play Mode locks the scene (pauses auto-switch) and forwards clamped touch impulses
        vm.setTouchPlayMode(true)
        runCurrent()
        assertTrue(vm.uiState.value.touchPlayMode)

        advanceTimeBy(5000L)
        runCurrent()
        assertEquals(Soundscape.NIGHT, vm.uiState.value.activeSoundscape)

        vm.onSceneTouch(normX = 1.4f, normY = -0.2f, intensity = 1.8f)
        assertEquals(1, fakeController.touchCount)
        assertEquals(1f, fakeController.lastTouchX, 0.001f)
        assertEquals(0f, fakeController.lastTouchY, 0.001f)
        assertEquals(1f, fakeController.lastTouchIntensity, 0.001f)

        // Exiting Touch Play Mode restores Auto-Switch cleanly
        vm.setTouchPlayMode(false)
        runCurrent()
        assertFalse(vm.uiState.value.touchPlayMode)
        advanceTimeBy(2000L)
        runCurrent()
        assertEquals(Soundscape.OCEAN, vm.uiState.value.activeSoundscape)

        // Pin Screen defaults to OFF and toggles cleanly independent of Touch Mode
        assertFalse(vm.uiState.value.pinScreenEnabled)
        vm.setPinScreenEnabled(true)
        assertTrue(vm.uiState.value.pinScreenEnabled)
        vm.setPinScreenEnabled(false)
        assertFalse(vm.uiState.value.pinScreenEnabled)

        vm.setAutoSwitchEnabled(false)
        runCurrent()
    }

    private class FakePlaybackController : PlaybackController {
        private val _state = MutableStateFlow(PlaybackState())
        override val state: StateFlow<PlaybackState> = _state.asStateFlow()

        private val _dynamics = MutableStateFlow(AudioDynamics.IDLE)
        override val dynamics: StateFlow<AudioDynamics> = _dynamics.asStateFlow()

        var lastFadeMultiplier: Float = 1f
        var touchCount: Int = 0
        var lastTouchX: Float = -1f
        var lastTouchY: Float = -1f
        var lastTouchIntensity: Float = -1f

        override fun play(soundscape: Soundscape) {
            _state.update { it.copy(activeSoundscape = soundscape, isPlaying = true) }
        }

        override fun selectSoundscape(soundscape: Soundscape, autoPlay: Boolean) {
            _state.update {
                it.copy(
                    activeSoundscape = soundscape,
                    isPlaying = autoPlay || it.isPlaying
                )
            }
        }

        override fun setSecondarySoundscape(soundscape: Soundscape?) {
            _state.update { it.copy(secondarySoundscape = soundscape) }
        }

        override fun setBlendMix(mix: Float) {
            _state.update { it.copy(blendMix = mix.coerceIn(0f, 1f)) }
        }

        override fun togglePlayPause() {
            _state.update { it.copy(isPlaying = !it.isPlaying) }
        }

        override fun pause() {
            _state.update { it.copy(isPlaying = false) }
        }

        override fun nextSoundscape() {
            val all = Soundscape.all
            val idx = (all.indexOf(_state.value.activeSoundscape) + 1) % all.size
            _state.update { it.copy(activeSoundscape = all[idx]) }
        }

        override fun previousSoundscape() {
            val all = Soundscape.all
            val idx = (all.indexOf(_state.value.activeSoundscape) - 1 + all.size) % all.size
            _state.update { it.copy(activeSoundscape = all[idx]) }
        }

        override fun setVolume(volume: Float) {
            _state.update { it.copy(volume = volume.coerceIn(0f, 1f)) }
        }

        override fun setSleepFadeMultiplier(multiplier: Float) {
            lastFadeMultiplier = multiplier
        }

        override fun triggerSceneTouch(normX: Float, normY: Float, intensity: Float) {
            touchCount++
            lastTouchX = normX
            lastTouchY = normY
            lastTouchIntensity = intensity
        }
    }
}
