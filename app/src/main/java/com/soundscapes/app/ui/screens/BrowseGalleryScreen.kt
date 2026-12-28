package com.soundscapes.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soundscapes.app.model.Soundscape
import com.soundscapes.app.ui.components.formatCountdown
import com.soundscapes.app.ui.theme.LiquidGlassIconButton
import com.soundscapes.app.ui.theme.LiquidGlassSurface
import com.soundscapes.app.ui.visuals.SoundscapeCardArtwork
import com.soundscapes.app.ui.visuals.SoundscapesOrbEmblem
import com.soundscapes.app.viewmodel.SoundscapesUiState
import kotlin.math.abs
import kotlin.math.sin

/**
 * Spacious tablet-first Soundscapes gallery presenting all twelve Soundscapes
 * in a balanced 4x3 landscape (3x4 portrait) grid with Liquid Glass controls,
 * two-sound blending badges, and a floating Now Playing dock.
 */
@Composable
fun BrowseGalleryScreen(
    uiState: SoundscapesUiState,
    widthSizeClass: WindowWidthSizeClass,
    onSelectSoundscape: (Soundscape) -> Unit,
    onOpenImmersivePlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSoundBlend: () -> Unit,
    onOpenSoundControls: () -> Unit
) {
    val active = uiState.activeSoundscape
    val secondary = uiState.activeSecondarySoundscape

    val ambientTop by animateColorAsState(
        targetValue = active.secondaryColor.copy(alpha = 0.65f),
        animationSpec = tween(900),
        label = "gallery_bg_top"
    )
    val ambientBottom by animateColorAsState(
        targetValue = active.deepBackground,
        animationSpec = tween(900),
        label = "gallery_bg_bottom"
    )

    val columns = when (widthSizeClass) {
        WindowWidthSizeClass.Expanded -> 4
        WindowWidthSizeClass.Medium -> 3
        else -> 2
    }
    val horizontalPadding = when (widthSizeClass) {
        WindowWidthSizeClass.Expanded -> 44.dp
        WindowWidthSizeClass.Medium -> 28.dp
        else -> 18.dp
    }
    val cardAspectRatio = when (widthSizeClass) {
        WindowWidthSizeClass.Expanded -> 1.18f
        WindowWidthSizeClass.Medium -> 1.08f
        else -> 0.98f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ambientTop, Color(0xFF0A0D16), ambientBottom)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding)
        ) {
            Spacer(modifier = Modifier.height(22.dp))

            // Top tablet header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SoundscapesOrbEmblem(size = 52.dp)
                    Column {
                        Text(
                            text = "SoundScenes",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Relaxing sounds and visuals to help you focus or unwind",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick Two-Sound Blend button
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Layers,
                        contentDescription = "Blend a second sound",
                        onClick = onOpenSoundBlend,
                        size = 52.dp,
                        iconSize = 24.dp,
                        tintColor = secondary?.accentColor ?: active.accentColor,
                        active = secondary != null
                    )

                    // Sleep timer button or active countdown pill
                    if (uiState.hasSleepTimer && uiState.sleepTimerRemainingSeconds != null) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(28.dp))
                                .clickable(onClick = onOpenSleepTimer),
                            shape = RoundedCornerShape(28.dp),
                            tintColor = active.accentColor,
                            surfaceAlpha = 0.26f,
                            borderAlpha = 0.44f
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = "Sleep timer active",
                                    tint = active.highlightColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = formatCountdown(uiState.sleepTimerRemainingSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep timer",
                            onClick = onOpenSleepTimer,
                            size = 52.dp,
                            iconSize = 24.dp
                        )
                    }

                    // Display settings button or active Auto-Switch countdown pill
                    if (uiState.hasAutoSwitchCountdown && uiState.autoSwitchRemainingSeconds != null) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(28.dp))
                                .clickable(onClick = onOpenSoundControls),
                            shape = RoundedCornerShape(28.dp),
                            tintColor = active.accentColor,
                            surfaceAlpha = 0.26f,
                            borderAlpha = 0.44f
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Autorenew,
                                    contentDescription = "Auto-switch active",
                                    tint = active.highlightColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = formatCountdown(uiState.autoSwitchRemainingSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "Sound and display settings",
                            onClick = onOpenSoundControls,
                            size = 52.dp,
                            iconSize = 24.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Curated twelve-soundscape balanced 4x3 grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(bottom = 116.dp)
            ) {
                items(Soundscape.all, key = { it.id }) { soundscape ->
                    SoundscapeGalleryCard(
                        soundscape = soundscape,
                        isSelected = soundscape == active,
                        isBlendedLayer = soundscape == secondary,
                        isPlaying = (soundscape == active || soundscape == secondary) && uiState.isPlaying,
                        aspectRatio = cardAspectRatio,
                        onClick = { onSelectSoundscape(soundscape) }
                    )
                }
            }
        }

        // Floating Liquid Glass Now Playing dock at bottom center
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            NowPlayingFloatingBar(
                soundscape = active,
                secondarySoundscape = secondary,
                isPlaying = uiState.isPlaying,
                sleepTimerRemainingSeconds = uiState.sleepTimerRemainingSeconds,
                autoSwitchRemainingSeconds = uiState.autoSwitchRemainingSeconds,
                onOpenPlayer = onOpenImmersivePlayer,
                onOpenBlend = onOpenSoundBlend,
                onTogglePlayPause = onTogglePlayPause
            )
        }
    }
}

@Composable
private fun SoundscapeGalleryCard(
    soundscape: Soundscape,
    isSelected: Boolean,
    isBlendedLayer: Boolean,
    isPlaying: Boolean,
    aspectRatio: Float,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val highlighted = isSelected || isBlendedLayer
    val borderBrush = Brush.verticalGradient(
        colors = if (highlighted) {
            listOf(
                soundscape.highlightColor.copy(alpha = if (isSelected) 0.88f else 0.65f),
                soundscape.accentColor.copy(alpha = 0.45f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.08f)
            )
        }
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(shape)
            .border(
                width = if (highlighted) 2.dp else 1.dp,
                brush = borderBrush,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        SoundscapeCardArtwork(soundscape = soundscape)

        if (isBlendedLayer) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                tintColor = soundscape.accentColor,
                surfaceAlpha = 0.32f,
                borderAlpha = 0.50f,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "Blended",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                )
            }
        }

        if (isPlaying) {
            LiquidGlassSurface(
                shape = CircleShape,
                tintColor = soundscape.highlightColor,
                surfaceAlpha = 0.30f,
                borderAlpha = 0.50f,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .size(34.dp)
            ) {
                AnimatedSoundBars(color = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = soundscape.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = soundscape.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NowPlayingFloatingBar(
    soundscape: Soundscape,
    secondarySoundscape: Soundscape?,
    isPlaying: Boolean,
    sleepTimerRemainingSeconds: Int?,
    autoSwitchRemainingSeconds: Int?,
    onOpenPlayer: () -> Unit,
    onOpenBlend: () -> Unit,
    onTogglePlayPause: () -> Unit
) {
    val displayTitle = if (secondarySoundscape != null) {
        "${soundscape.title} + ${secondarySoundscape.title}"
    } else {
        soundscape.title
    }

    LiquidGlassSurface(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .clickable(onClick = onOpenPlayer),
        shape = RoundedCornerShape(32.dp),
        tintColor = soundscape.primaryColor,
        surfaceAlpha = 0.28f,
        borderAlpha = 0.42f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                ) {
                    SoundscapeCardArtwork(soundscape = soundscape)
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isPlaying) {
                            AnimatedSoundBars(color = soundscape.highlightColor)
                        }
                    }
                    val statusLine = buildString {
                        append(
                            when {
                                isPlaying && secondarySoundscape != null -> "Blended ambient mix"
                                isPlaying -> "Playing ambient sound"
                                else -> "Paused — tap for full screen"
                            }
                        )
                        if (sleepTimerRemainingSeconds != null && sleepTimerRemainingSeconds > 0) {
                            append(" · ")
                            append(formatCountdown(sleepTimerRemainingSeconds))
                        }
                        if (autoSwitchRemainingSeconds != null && autoSwitchRemainingSeconds > 0) {
                            append(" · Next ")
                            append(formatCountdown(autoSwitchRemainingSeconds))
                        }
                    }
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Layers,
                    contentDescription = "Blend second sound",
                    onClick = onOpenBlend,
                    size = 46.dp,
                    iconSize = 21.dp,
                    tintColor = secondarySoundscape?.accentColor ?: soundscape.accentColor,
                    active = secondarySoundscape != null
                )
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Fullscreen,
                    contentDescription = "Enter full-screen visuals",
                    onClick = onOpenPlayer,
                    size = 46.dp,
                    iconSize = 22.dp
                )
                LiquidGlassIconButton(
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    onClick = onTogglePlayPause,
                    size = 50.dp,
                    iconSize = 26.dp,
                    tintColor = soundscape.accentColor,
                    active = isPlaying
                )
            }
        }
    }
}

@Composable
fun AnimatedSoundBars(
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "sound_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bar_phase"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val heights = listOf(
            6f + abs(sin(phase)) * 10f,
            6f + abs(sin(phase + 1.1f)) * 12f,
            6f + abs(sin(phase + 2.2f)) * 9f
        )
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
