package com.soundscapes.app

import android.Manifest
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soundscapes.app.ui.screens.SoundscapesApp
import com.soundscapes.app.ui.theme.SoundscapesTheme
import com.soundscapes.app.viewmodel.AppScreen
import com.soundscapes.app.viewmodel.SoundscapesViewModel

/**
 * Edge-to-edge tablet Activity for SonaScenes.
 * Manages immersive system bar hiding in full-screen visual mode,
 * automatic Android App Pinning (kiosk lock) while Kid-Safe Touch Mode is active,
 * keeps the tablet screen awake when requested, and handles Android 13+ notification permission.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: SoundscapesViewModel by viewModels {
        SoundscapesViewModel.factory(applicationContext)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Playback continues gracefully whether granted or denied */ }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        requestNotificationPermissionIfNeeded()

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val shouldPinScreen = uiState.pinScreenEnabled

            // Dynamically keep tablet awake and hide system chrome in full-screen immersive player
            LaunchedEffect(uiState.screen, uiState.keepScreenOn, uiState.isPlaying, uiState.touchPlayMode, uiState.pinScreenEnabled) {
                val shouldKeepAwake = uiState.touchPlayMode ||
                    uiState.pinScreenEnabled ||
                    (uiState.keepScreenOn && (uiState.screen == AppScreen.PLAYER || uiState.isPlaying))
                if (shouldKeepAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }

                updateSystemBars(immersive = uiState.screen == AppScreen.PLAYER)
            }

            // Enter/exit Android App Pinning (kiosk lock) whenever 'Pin Screen' is toggled in Display Settings.
            LaunchedEffect(shouldPinScreen) {
                if (shouldPinScreen) {
                    if (!isInLockTaskMode()) {
                        runCatching { startLockTask() }
                    }
                } else {
                    if (isInLockTaskMode()) {
                        runCatching { stopLockTask() }
                    }
                }
            }

            SoundscapesTheme {
                SoundscapesApp(
                    viewModel = viewModel,
                    widthSizeClass = windowSizeClass.widthSizeClass
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // Re-hide system bars after dismissing system dialogs (e.g., Android's "Pin this app?" prompt)
            updateSystemBars(immersive = viewModel.uiState.value.screen == AppScreen.PLAYER)
            // Keep the Pin Screen switch synced if the user declined pinning or unpinned via OS gesture
            window.decorView.postDelayed({
                if (hasWindowFocus()) {
                    val pinned = isInLockTaskMode()
                    if (viewModel.uiState.value.pinScreenEnabled != pinned) {
                        viewModel.setPinScreenEnabled(pinned)
                    }
                }
            }, 350L)
        }
    }

    private fun updateSystemBars(immersive: Boolean) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun isInLockTaskMode(): Boolean {
        val activityManager = getSystemService(ActivityManager::class.java) ?: return false
        return activityManager.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
