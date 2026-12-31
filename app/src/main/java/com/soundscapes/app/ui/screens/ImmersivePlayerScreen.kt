package com.soundscapes.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soundscapes.app.audio.AudioDynamics
import com.soundscapes.app.model.Soundscape
import com.soundscapes.app.ui.components.AmbientClockOverlay
import com.soundscapes.app.ui.components.formatCountdown
import com.soundscapes.app.ui.theme.LiquidGlassIconButton
import com.soundscapes.app.ui.theme.LiquidGlassSurface
import com.soundscapes.app.ui.visuals.SceneTouchState
import com.soundscapes.app.ui.visuals.SoundscapeCanvas
import com.soundscapes.app.ui.visuals.TouchTrailPoint
import com.soundscapes.app.viewmodel.SoundscapesUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Full-screen immersive tablet player:
 * - Horizontal swipe left/right between all 12 soundscapes with live crossfade
 * - Full-bleed audio-reactive living abstract visuals harmonized with any blended second sound
 * - Kid-safe Interactive Touch Mode: locks the scene, hides the HUD, and turns every tap & drag
 *   (including multi-touch) into instant visual + acoustic interaction until exiting via hold-to-unlock
 * - Auto-hiding Liquid Glass HUD with Blend, Sleep Timer, Ambient Clock, and prominent bottom-right Play/Pause
 */
@Composable
fun ImmersivePlayerScreen(
    uiState: SoundscapesUiState,
    audioDynamics: AudioDynamics,
    onSwipeSoundscape: (Soundscape) -> Unit,
    onTogglePlayPause: () -> Unit,
    onReturnToGallery: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSoundBlend: () -> Unit,
    onOpenSoundControls: () -> Unit,
    onToggleClock: () -> Unit,
    onSceneTouch: (normX: Float, normY: Float, intensity: Float) -> Unit,
    onSetTouchPlayMode: (Boolean) -> Unit
) {
    val allSoundscapes = Soundscape.all
    val initialIndex = allSoundscapes.indexOf(uiState.activeSoundscape).coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { allSoundscapes.size }
    )
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var activeTouchPointer by remember { mutableStateOf<Offset?>(null) }
    val touchTrail = remember { mutableStateListOf<TouchTrailPoint>() }

    LaunchedEffect(uiState.activeSoundscape) {
        val targetIndex = allSoundscapes.indexOf(uiState.activeSoundscape).coerceAtLeast(0)
        if (pagerState.currentPage != targetIndex) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                onSwipeSoundscape(allSoundscapes[page])
            }
    }

    // Reset transient touch trails when switching pages
    LaunchedEffect(pagerState.currentPage) {
        activeTouchPointer = null
        touchTrail.clear()
    }

    // Clear active finger halo when leaving Touch Play Mode
    LaunchedEffect(uiState.touchPlayMode) {
        if (!uiState.touchPlayMode) {
            activeTouchPointer = null
        }
    }

    // Clear fully faded trail points once the user finishes touching
    LaunchedEffect(activeTouchPointer, touchTrail.size) {
        if (activeTouchPointer == null && touchTrail.isNotEmpty()) {
            delay(3800L)
            if (activeTouchPointer == null) {
                touchTrail.clear()
            }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun markInteraction() {
        lastInteractionTimestamp = System.currentTimeMillis()
        controlsVisible = true
    }

    val latestOnSceneTouch by rememberUpdatedState(onSceneTouch)
    val latestToggleControls by rememberUpdatedState {
        if (controlsVisible) {
            controlsVisible = false
        } else {
            markInteraction()
        }
    }

    fun appendTrailPoint(normX: Float, normY: Float, strength: Float) {
        val now = System.nanoTime()
        touchTrail.removeAll { now - it.createdAtNanos > 3_700_000_000L }
        if (touchTrail.size >= 48) {
            touchTrail.removeAt(0)
        }
        touchTrail.add(
            TouchTrailPoint(
                normX = normX,
                normY = normY,
                createdAtNanos = now,
                strength = strength
            )
        )
    }

    LaunchedEffect(controlsVisible, uiState.isPlaying, uiState.touchPlayMode, lastInteractionTimestamp) {
        if (controlsVisible && uiState.isPlaying && !uiState.touchPlayMode) {
            delay(6500L)
            controlsVisible = false
        }
    }

    val active = allSoundscapes[pagerState.currentPage]
    val secondary = uiState.secondarySoundscape?.takeIf { it != active }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Full-bleed swipeable audio-reactive living abstract scene visuals
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !uiState.touchPlayMode,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(0.dp)),
            beyondViewportPageCount = 1
        ) { page ->
            val pageSoundscape = allSoundscapes[page]
            val isCurrentPage = page == pagerState.currentPage
            val currentPageState by rememberUpdatedState(isCurrentPage)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(0.dp))
                    .pointerInput(pageSoundscape, uiState.touchPlayMode) {
                        if (uiState.touchPlayMode) {
                            // Kid-safe Instant Multi-Touch Play Mode: every tap & drag responds immediately
                            val lastTrailNanos = HashMap<PointerId, Long>()
                            val lastTrailPos = HashMap<PointerId, Offset>()
                            val lastAudioNanos = HashMap<PointerId, Long>()
                            val lastAudioPos = HashMap<PointerId, Offset>()
                            val trailStepPx = 18.dp.toPx()
                            val audioStepPx = 14.dp.toPx()

                            awaitPointerEventScope {
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        if (!currentPageState) continue
                                        val w = size.width.coerceAtLeast(1).toFloat()
                                        val h = size.height.coerceAtLeast(1).toFloat()
                                        val now = System.nanoTime()
                                        var anyPressed = false

                                        for (change in event.changes) {
                                            if (change.isConsumed) continue

                                            val pos = change.position
                                            val nx = (pos.x / w).coerceIn(0f, 1f)
                                            val ny = (pos.y / h).coerceIn(0f, 1f)

                                            if (change.pressed && !change.previousPressed) {
                                                // Fresh tap/touch — instant visual + sound response!
                                                change.consume()
                                                anyPressed = true
                                                activeTouchPointer = Offset(nx, ny)
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                appendTrailPoint(nx, ny, 0.90f)
                                                latestOnSceneTouch(nx, ny, 0.90f)
                                                lastTrailNanos[change.id] = now
                                                lastTrailPos[change.id] = pos
                                                lastAudioNanos[change.id] = now
                                                lastAudioPos[change.id] = pos
                                            } else if (change.pressed) {
                                                // Active drag or hold — smooth continuous trail + audio
                                                change.consume()
                                                anyPressed = true
                                                val prevTrailPos = lastTrailPos[change.id] ?: pos
                                                val trailDist = (pos - prevTrailPos).getDistance()
                                                if (trailDist > 4f || event.changes.size == 1) {
                                                    activeTouchPointer = Offset(nx, ny)
                                                }

                                                val prevTrailTime = lastTrailNanos[change.id] ?: 0L
                                                if (now - prevTrailTime >= 55_000_000L || trailDist >= trailStepPx) {
                                                    val strength = (0.50f + (trailDist / (trailStepPx * 4.5f)).coerceIn(0f, 0.40f))
                                                    appendTrailPoint(nx, ny, strength)
                                                    lastTrailNanos[change.id] = now
                                                    lastTrailPos[change.id] = pos
                                                }

                                                val prevAudioTime = lastAudioNanos[change.id] ?: 0L
                                                val prevAudioPos = lastAudioPos[change.id] ?: pos
                                                val audioElapsed = now - prevAudioTime
                                                val audioDist = (pos - prevAudioPos).getDistance()
                                                val singlePointerHoldPulse = event.changes.count { it.pressed } == 1 && audioElapsed >= 460_000_000L
                                                if (audioElapsed >= 160_000_000L && (audioDist >= audioStepPx || singlePointerHoldPulse)) {
                                                    val intensity = (0.48f + (audioDist / (audioStepPx * 5.5f)).coerceIn(0f, 0.38f))
                                                    latestOnSceneTouch(nx, ny, intensity)
                                                    lastAudioNanos[change.id] = now
                                                    lastAudioPos[change.id] = pos
                                                }
                                            } else {
                                                lastTrailNanos.remove(change.id)
                                                lastTrailPos.remove(change.id)
                                                lastAudioNanos.remove(change.id)
                                                lastAudioPos.remove(change.id)
                                            }
                                        }

                                        if (!anyPressed && event.changes.none { it.pressed }) {
                                            activeTouchPointer = null
                                            lastTrailNanos.clear()
                                            lastTrailPos.clear()
                                            lastAudioNanos.clear()
                                            lastAudioPos.clear()
                                        }
                                    }
                                } finally {
                                    activeTouchPointer = null
                                }
                            }
                        } else {
                            // Normal Calm Mode: quick tap toggles HUD, horizontal swipe switches scenes
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                val slop = viewConfiguration.touchSlop
                                var movedTooFar = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.isConsumed) {
                                        movedTooFar = true
                                        break
                                    }
                                    if ((change.position - down.position).getDistance() > slop) {
                                        movedTooFar = true
                                        break
                                    }
                                    if (!change.pressed) {
                                        if (!movedTooFar && currentPageState) {
                                            latestToggleControls()
                                        }
                                        break
                                    }
                                }
                            }
                        }
                    }
            ) {
                SoundscapeCanvas(
                    soundscape = pageSoundscape,
                    isPlaying = uiState.isPlaying && isCurrentPage,
                    dynamics = if (isCurrentPage) audioDynamics else AudioDynamics.IDLE,
                    secondarySoundscape = if (isCurrentPage) secondary else null,
                    blendMix = uiState.blendMix,
                    touchState = if (isCurrentPage) {
                        SceneTouchState(
                            activePointer = activeTouchPointer,
                            trail = touchTrail.toList()
                        )
                    } else {
                        SceneTouchState()
                    }
                )
            }
        }

        // Optional nightstand dimming scrim
        if (uiState.dimDisplayMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
            )
        }

        // Optional live ambient clock overlay
        if (uiState.showAmbientClock) {
            AmbientClockOverlay(
                soundscape = allSoundscapes[pagerState.currentPage],
                dimmed = uiState.dimDisplayMode,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 44.dp)
            )
        }

        // Kid-safe Hold-to-Exit corner pill while Interactive Touch Mode is locked on
        AnimatedVisibility(
            visible = uiState.touchPlayMode,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            TouchModeExitPill(
                highlightColor = active.highlightColor,
                onExit = {
                    onSetTouchPlayMode(false)
                    markInteraction()
                }
            )
        }

        // Auto-hiding Liquid Glass HUD (hidden while Touch Play Mode is locked on)
        AnimatedVisibility(
            visible = controlsVisible && !uiState.touchPlayMode,
            enter = fadeIn(tween(320)),
            exit = fadeOut(tween(500)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.34f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.58f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 32.dp, vertical = 22.dp)
            ) {
                // TOP BAR: Activity Pill (left) | Gallery, Touch Play, Clock & Settings (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val pillTitle = if (secondary != null) {
                        "${active.title} + ${secondary.title}"
                    } else {
                        active.title
                    }
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(30.dp),
                        tintColor = active.accentColor,
                        surfaceAlpha = 0.24f,
                        borderAlpha = 0.40f
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (uiState.isPlaying) {
                                AnimatedSoundBars(color = active.highlightColor)
                            }
                            Text(
                                text = pillTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            if (uiState.hasSleepTimer && uiState.sleepTimerRemainingSeconds != null) {
                                Text(
                                    text = "· ${formatCountdown(uiState.sleepTimerRemainingSeconds)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = active.highlightColor
                                )
                            }
                            if (uiState.hasAutoSwitchCountdown && uiState.autoSwitchRemainingSeconds != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "·",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = active.highlightColor
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Autorenew,
                                        contentDescription = "Auto-switch countdown",
                                        tint = active.highlightColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = formatCountdown(uiState.autoSwitchRemainingSeconds),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = active.highlightColor
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.GridView,
                            contentDescription = "All soundscapes",
                            onClick = {
                                markInteraction()
                                onReturnToGallery()
                            },
                            size = 54.dp,
                            iconSize = 24.dp
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.TouchApp,
                            contentDescription = "Interactive touch mode",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                controlsVisible = false
                                onSetTouchPlayMode(true)
                            },
                            size = 54.dp,
                            iconSize = 24.dp,
                            tintColor = active.accentColor,
                            active = uiState.touchPlayMode
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Schedule,
                            contentDescription = "Toggle ambient clock",
                            onClick = {
                                markInteraction()
                                onToggleClock()
                            },
                            size = 54.dp,
                            iconSize = 24.dp,
                            tintColor = active.accentColor,
                            active = uiState.showAmbientClock
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "Sound and display settings",
                            onClick = {
                                markInteraction()
                                onOpenSoundControls()
                            },
                            size = 54.dp,
                            iconSize = 24.dp
                        )
                    }
                }

                // BOTTOM HUD: Description, dots, Blend + Sleep + Auto-Switch | Bottom-right Play/Pause
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 28.dp)
                    ) {
                        val subtitleLine = if (secondary != null) {
                            "Blended with ${secondary.title}  ·  Swipe to switch primary"
                        } else {
                            "${active.subtitle}  ·  Swipe to switch soundscape"
                        }
                        Text(
                            text = subtitleLine,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                            color = Color.White.copy(alpha = 0.86f)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Interactive soundscape pagination dots for all 12 environments
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            allSoundscapes.forEachIndexed { index, sc ->
                                val selected = index == pagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .height(8.dp)
                                        .width(if (selected) 26.dp else 8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                selected -> sc.highlightColor
                                                sc == secondary -> sc.accentColor.copy(alpha = 0.78f)
                                                else -> Color.White.copy(alpha = 0.32f)
                                            }
                                        )
                                        .clickable {
                                            markInteraction()
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(index)
                                            }
                                        }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Blend pill + Sleep Timer pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Two-Sound Blend pill
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .clickable {
                                        markInteraction()
                                        onOpenSoundBlend()
                                    },
                                shape = RoundedCornerShape(28.dp),
                                tintColor = secondary?.accentColor ?: Color.White,
                                surfaceAlpha = if (secondary != null) 0.30f else 0.16f,
                                borderAlpha = if (secondary != null) 0.50f else 0.30f
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Layers,
                                        contentDescription = "Blend second sound",
                                        tint = secondary?.highlightColor ?: Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = if (secondary != null) "+ ${secondary.title}" else "Blend",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }

                            // Sleep Timer pill
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .clickable {
                                        markInteraction()
                                        onOpenSleepTimer()
                                    },
                                shape = RoundedCornerShape(28.dp),
                                tintColor = if (uiState.hasSleepTimer) active.accentColor else Color.White,
                                surfaceAlpha = if (uiState.hasSleepTimer) 0.28f else 0.16f,
                                borderAlpha = if (uiState.hasSleepTimer) 0.46f else 0.30f
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = "Sleep timer",
                                        tint = if (uiState.hasSleepTimer) active.highlightColor else Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = if (uiState.hasSleepTimer && uiState.sleepTimerRemainingSeconds != null) {
                                            formatCountdown(uiState.sleepTimerRemainingSeconds)
                                        } else {
                                            "Sleep"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }

                            // Auto-Switch Scene active countdown pill
                            if (uiState.hasAutoSwitchCountdown && uiState.autoSwitchRemainingSeconds != null) {
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(28.dp))
                                        .clickable {
                                            markInteraction()
                                            onOpenSoundControls()
                                        },
                                    shape = RoundedCornerShape(28.dp),
                                    tintColor = active.accentColor,
                                    surfaceAlpha = 0.28f,
                                    borderAlpha = 0.46f
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Autorenew,
                                            contentDescription = "Auto-switch countdown",
                                            tint = active.highlightColor,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Text(
                                            text = formatCountdown(uiState.autoSwitchRemainingSeconds),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Prominent Bottom-Right Play / Pause button
                    LiquidGlassIconButton(
                        icon = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause soundscape" else "Play soundscape",
                        onClick = {
                            markInteraction()
                            onTogglePlayPause()
                        },
                        size = 82.dp,
                        iconSize = 40.dp,
                        tintColor = active.accentColor,
                        active = uiState.isPlaying
                    )
                }
            }
        }
    }
}

/**
 * Kid-safe corner pill shown while Interactive Touch Mode is locked on.
 * Requires pressing and holding for ~1 second to unlock and restore controls so quick taps
 * by small children cannot accidentally exit the scene.
 */
@Composable
private fun TouchModeExitPill(
    highlightColor: Color,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnExit by rememberUpdatedState(onExit)
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }

    val bgAlpha = if (isHolding) 0.76f else 0.46f
    val borderColor = if (isHolding) highlightColor.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.30f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF0A0D16).copy(alpha = bgAlpha))
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(26.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isHolding = true
                    holdProgress = 0f
                    var exited = false

                    val holdJob = scope.launch {
                        val holdDurationMs = 950L
                        val startNanos = System.nanoTime()
                        while (true) {
                            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                            val progress = (elapsedMs.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
                            holdProgress = progress
                            if (progress >= 1f) {
                                exited = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnExit()
                                break
                            }
                            delay(16L)
                        }
                    }

                    try {
                        val margin = 36f
                        while (!exited) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            change.consume()
                            val p = change.position
                            val outside = p.x < -margin || p.y < -margin ||
                                p.x > size.width + margin || p.y > size.height + margin
                            if (outside) break
                        }
                    } finally {
                        holdJob.cancel()
                        isHolding = false
                        holdProgress = 0f
                    }
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 2.4.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        style = Stroke(width = strokeW)
                    )
                    if (holdProgress > 0.01f) {
                        drawArc(
                            color = highlightColor,
                            startAngle = -90f,
                            sweepAngle = 360f * holdProgress,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Hold to exit touch mode",
                    tint = if (isHolding) highlightColor else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = if (isHolding) "Keep holding..." else "Hold to exit",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = if (isHolding) 0.96f else 0.78f)
            )
        }
    }
}

