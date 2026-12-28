package com.soundscapes.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass container modeled after Apple's translucent glass surfaces:
 * layered soft vertical luminance gradient, subtle dark frost backing, and
 * a delicate top-to-bottom specular rim border without harsh drop shadows.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tintColor: Color = Color.White,
    surfaceAlpha: Float = 0.14f,
    borderAlpha: Float = 0.30f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            tintColor.copy(alpha = (surfaceAlpha + 0.08f).coerceAtMost(0.45f)),
            Color(0xFF101420).copy(alpha = (surfaceAlpha + 0.24f).coerceAtMost(0.68f)),
            tintColor.copy(alpha = (surfaceAlpha * 0.65f).coerceAtLeast(0.05f))
        )
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = borderAlpha + 0.14f),
            Color.White.copy(alpha = borderAlpha * 0.45f),
            Color.White.copy(alpha = borderAlpha * 0.22f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * High-contrast dark smoked Liquid Glass surface (~92% opaque) for modal dialogs
 * (Sound Blending, Sleep Timer, Display Settings) so controls remain effortlessly
 * legible over bright daytime scenes while preserving the subtle glass rim aesthetic.
 */
@Composable
fun LiquidGlassModalSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(32.dp),
    tintColor: Color = Color.White,
    borderAlpha: Float = 0.36f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val smokedBase = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF111624).copy(alpha = 0.91f),
            Color(0xFF0C101B).copy(alpha = 0.93f),
            Color(0xFF090D16).copy(alpha = 0.94f)
        )
    )
    val sceneTintSheen = Brush.verticalGradient(
        colors = listOf(
            tintColor.copy(alpha = 0.18f),
            tintColor.copy(alpha = 0.06f),
            Color.Transparent
        )
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = borderAlpha + 0.12f),
            Color.White.copy(alpha = borderAlpha * 0.48f),
            Color.White.copy(alpha = borderAlpha * 0.22f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(smokedBase)
            .background(sceneTintSheen)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Circular Liquid Glass icon button designed for large, comfortable tablet touch targets.
 */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 26.dp,
    tintColor: Color = Color.White,
    iconTint: Color = Color.White,
    active: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.35f)),
                onClick = onClick
            ),
        shape = CircleShape,
        tintColor = if (active) tintColor else Color.White,
        surfaceAlpha = if (active) 0.28f else 0.14f,
        borderAlpha = if (active) 0.48f else 0.28f
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}
