package com.soundscapes.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundscapes.app.model.Soundscape
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ClockPalette(
    val primaryInk: Color,
    val secondaryInk: Color,
    val shadowColor: Color,
    val shadowOffsetY: Float,
    val shadowBlur: Float
)

private fun clockPaletteFor(soundscape: Soundscape, dimmed: Boolean): ClockPalette {
    if (dimmed) {
        return ClockPalette(
            primaryInk = Color.White.copy(alpha = 0.56f),
            secondaryInk = Color.White.copy(alpha = 0.40f),
            shadowColor = Color.Black.copy(alpha = 0.65f),
            shadowOffsetY = 2f,
            shadowBlur = 14f
        )
    }

    return when (soundscape) {
        Soundscape.FOREST -> ClockPalette(
            primaryInk = Color(0xFF0D232E).copy(alpha = 0.90f),
            secondaryInk = Color(0xFF143544).copy(alpha = 0.80f),
            shadowColor = Color(0xFFEAF7FF).copy(alpha = 0.82f),
            shadowOffsetY = 1.5f,
            shadowBlur = 14f
        )
        Soundscape.WINTER_WIND -> ClockPalette(
            primaryInk = Color(0xFF0D2238).copy(alpha = 0.90f),
            secondaryInk = Color(0xFF163554).copy(alpha = 0.80f),
            shadowColor = Color(0xFFF2FAFF).copy(alpha = 0.85f),
            shadowOffsetY = 1.5f,
            shadowBlur = 14f
        )
        Soundscape.SOFT_NOISE -> ClockPalette(
            primaryInk = Color(0xFF281D18).copy(alpha = 0.88f),
            secondaryInk = Color(0xFF3E2E26).copy(alpha = 0.78f),
            shadowColor = Color(0xFFFFF5EB).copy(alpha = 0.82f),
            shadowOffsetY = 1.5f,
            shadowBlur = 14f
        )
        Soundscape.WATERFALL -> ClockPalette(
            primaryInk = Color(0xFF092221).copy(alpha = 0.92f),
            secondaryInk = Color(0xFF113533).copy(alpha = 0.82f),
            shadowColor = Color(0xFFE8FFF9).copy(alpha = 0.88f),
            shadowOffsetY = 1.5f,
            shadowBlur = 16f
        )
        Soundscape.OCEAN -> ClockPalette(
            primaryInk = Color.White.copy(alpha = 0.95f),
            secondaryInk = Color.White.copy(alpha = 0.84f),
            shadowColor = Color(0xFF0B1424).copy(alpha = 0.86f),
            shadowOffsetY = 3f,
            shadowBlur = 22f
        )
        else -> ClockPalette(
            primaryInk = Color.White.copy(alpha = 0.94f),
            secondaryInk = Color.White.copy(alpha = 0.78f),
            shadowColor = Color(0xFF050812).copy(alpha = 0.78f),
            shadowOffsetY = 2.5f,
            shadowBlur = 18f
        )
    }
}

/**
 * Subtle HomeView-inspired ambient clock overlay for bedside or desk tablet display,
 * using scene-adaptive ink and soft contrast shadows for legibility across day and night scenes.
 */
@Composable
fun AmbientClockOverlay(
    soundscape: Soundscape,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }

    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm", Locale.getDefault()) }
    val amPmFormatter = remember { DateTimeFormatter.ofPattern("a", Locale.getDefault()) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()) }

    val targetPalette = remember(soundscape, dimmed) { clockPaletteFor(soundscape, dimmed) }
    val primaryInk by animateColorAsState(
        targetValue = targetPalette.primaryInk,
        animationSpec = tween(durationMillis = 420),
        label = "clockPrimaryInk"
    )
    val secondaryInk by animateColorAsState(
        targetValue = targetPalette.secondaryInk,
        animationSpec = tween(durationMillis = 420),
        label = "clockSecondaryInk"
    )
    val shadowColor by animateColorAsState(
        targetValue = targetPalette.shadowColor,
        animationSpec = tween(durationMillis = 420),
        label = "clockShadowColor"
    )

    val timeShadow = Shadow(
        color = shadowColor,
        offset = Offset(0f, targetPalette.shadowOffsetY),
        blurRadius = targetPalette.shadowBlur
    )
    val dateShadow = Shadow(
        color = shadowColor,
        offset = Offset(0f, targetPalette.shadowOffsetY * 0.75f),
        blurRadius = targetPalette.shadowBlur * 0.80f
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${now.format(timeFormatter)} ${now.format(amPmFormatter)}",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 78.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.5).sp,
                fontFeatureSettings = "tnum",
                shadow = timeShadow
            ),
            color = primaryInk
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = now.format(dateFormatter),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
                shadow = dateShadow
            ),
            color = secondaryInk
        )
    }
}

fun formatCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
