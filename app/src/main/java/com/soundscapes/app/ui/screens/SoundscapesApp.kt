package com.soundscapes.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soundscapes.app.ui.components.SleepTimerDialog
import com.soundscapes.app.ui.components.SoundBlendDialog
import com.soundscapes.app.ui.components.SoundControlDialog
import com.soundscapes.app.viewmodel.AppScreen
import com.soundscapes.app.viewmodel.SoundscapesViewModel

/**
 * Top-level adaptive Soundscapes application scaffold coordinating smooth crossfade transitions
 * between the 12-card tablet gallery, full-screen audio-reactive immersive player, and modal sheets.
 */
@Composable
fun SoundscapesApp(
    viewModel: SoundscapesViewModel,
    widthSizeClass: WindowWidthSizeClass
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioDynamics by viewModel.audioDynamics.collectAsStateWithLifecycle()

    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showSoundBlendDialog by remember { mutableStateOf(false) }
    var showSoundControlsDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.screen == AppScreen.PLAYER) {
        if (!uiState.touchPlayMode) {
            viewModel.returnToGallery()
        }
    }

    Crossfade(
        targetState = uiState.screen,
        animationSpec = tween(durationMillis = 420),
        label = "screen_crossfade"
    ) { screen ->
        when (screen) {
            AppScreen.GALLERY -> {
                BrowseGalleryScreen(
                    uiState = uiState,
                    widthSizeClass = widthSizeClass,
                    onSelectSoundscape = viewModel::openAndPlaySoundscape,
                    onOpenImmersivePlayer = viewModel::openImmersivePlayer,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onOpenSleepTimer = { showSleepTimerDialog = true },
                    onOpenSoundBlend = { showSoundBlendDialog = true },
                    onOpenSoundControls = { showSoundControlsDialog = true }
                )
            }
            AppScreen.PLAYER -> {
                ImmersivePlayerScreen(
                    uiState = uiState,
                    audioDynamics = audioDynamics,
                    onSwipeSoundscape = viewModel::onSwipeToSoundscape,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onReturnToGallery = viewModel::returnToGallery,
                    onOpenSleepTimer = { showSleepTimerDialog = true },
                    onOpenSoundBlend = { showSoundBlendDialog = true },
                    onOpenSoundControls = { showSoundControlsDialog = true },
                    onToggleClock = { viewModel.setShowAmbientClock(!uiState.showAmbientClock) },
                    onSceneTouch = viewModel::onSceneTouch,
                    onSetTouchPlayMode = viewModel::setTouchPlayMode
                )
            }
        }
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            soundscape = uiState.activeSoundscape,
            remainingSeconds = uiState.sleepTimerRemainingSeconds,
            onSelectMinutes = viewModel::setSleepTimerMinutes,
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    if (showSoundBlendDialog) {
        SoundBlendDialog(
            primarySoundscape = uiState.activeSoundscape,
            secondarySoundscape = uiState.secondarySoundscape,
            blendMix = uiState.blendMix,
            onSelectSecondary = viewModel::setSecondarySoundscape,
            onBlendMixChange = viewModel::setBlendMix,
            onDismiss = { showSoundBlendDialog = false }
        )
    }

    if (showSoundControlsDialog) {
        SoundControlDialog(
            soundscape = uiState.activeSoundscape,
            showAmbientClock = uiState.showAmbientClock,
            dimDisplayMode = uiState.dimDisplayMode,
            keepScreenOn = uiState.keepScreenOn,
            pinScreenEnabled = uiState.pinScreenEnabled,
            autoSwitchEnabled = uiState.autoSwitchEnabled,
            autoSwitchIntervalMinutes = uiState.autoSwitchIntervalMinutes,
            autoSwitchRemainingSeconds = uiState.autoSwitchRemainingSeconds,
            autoSwitchScenicOnly = uiState.autoSwitchScenicOnly,
            autoSwitchShuffle = uiState.autoSwitchShuffle,
            onShowClockChange = viewModel::setShowAmbientClock,
            onDimDisplayChange = viewModel::setDimDisplayMode,
            onKeepScreenOnChange = viewModel::setKeepScreenOn,
            onPinScreenChange = viewModel::setPinScreenEnabled,
            onAutoSwitchEnabledChange = viewModel::setAutoSwitchEnabled,
            onAutoSwitchIntervalChange = viewModel::setAutoSwitchIntervalMinutes,
            onAutoSwitchScenicOnlyChange = viewModel::setAutoSwitchScenicOnly,
            onAutoSwitchShuffleChange = viewModel::setAutoSwitchShuffle,
            onDismiss = { showSoundControlsDialog = false }
        )
    }
}
