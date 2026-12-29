package com.soundscapes.app.ui.visuals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.soundscapes.app.audio.AudioDynamics
import com.soundscapes.app.model.Soundscape
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * A single living-touch impulse dropped onto a live scene canvas.
 */
data class TouchTrailPoint(
    val normX: Float,
    val normY: Float,
    val createdAtNanos: Long,
    val strength: Float
)

/**
 * Current live touch interaction state rendered directly inside [SoundscapeCanvas].
 */
data class SceneTouchState(
    val activePointer: Offset? = null,
    val trail: List<TouchTrailPoint> = emptyList()
)

/**
 * Full-bleed audio-reactive living abstract visual canvas tailored to each of the twelve Soundscapes.
 *
 * Driven by a continuous, unbounded frame clock ([withFrameNanos]) and strictly clipped to its
 * own page bounds ([clipToBounds]) so particles, swaying trees, clouds, and waves evolve smoothly
 * at a calm, unhurried pace with zero loop jumps and zero bleed across pager pages.
 */
@Composable
fun SoundscapeCanvas(
    soundscape: Soundscape,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    dynamics: AudioDynamics = AudioDynamics.IDLE,
    secondarySoundscape: Soundscape? = null,
    blendMix: Float = 0f,
    touchState: SceneTouchState = SceneTouchState()
) {
    var elapsedSeconds by remember { mutableDoubleStateOf(0.0) }
    var speedFactor by remember { mutableFloatStateOf(if (isPlaying) 1f else 0.25f) }
    var frameClockNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val playingState by rememberUpdatedState(isPlaying)

    LaunchedEffect(Unit) {
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                    val targetSpeed = if (playingState) 1f else 0.25f
                    speedFactor += (targetSpeed - speedFactor) * (dt.toFloat() * 2.5f).coerceAtMost(1f)
                    elapsedSeconds += dt * speedFactor
                }
                lastFrameNanos = frameNanos
                frameClockNanos = System.nanoTime()
            }
        }
    }

    val seeds = remember(soundscape) {
        val rng = Random(soundscape.ordinal * 9973 + 42)
        List(84) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                size = 0.4f + rng.nextFloat() * 1.1f,
                speed = 0.55f + rng.nextFloat() * 1.15f,
                phase = rng.nextFloat() * (2.0 * PI).toFloat()
            )
        }
    }

    val activeDynamics = if (isPlaying) dynamics else AudioDynamics.IDLE
    val t = elapsedSeconds
    val nowNanos = frameClockNanos

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    soundscape.deepBackground,
                    soundscape.secondaryColor.copy(alpha = 0.95f),
                    soundscape.deepBackground
                )
            )
        )

        when (soundscape) {
            Soundscape.FIREPLACE -> drawFireplaceVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.FOREST -> drawForestVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.NIGHT -> drawNightVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.OCEAN -> drawOceanVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.THUNDERSTORM -> drawThunderstormVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.WATERFALL -> drawWaterfallVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.SOFT_NOISE -> drawSoftNoiseVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.CITY_NIGHT -> drawCityNightVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.DARK_NOISE -> drawDarkNoiseVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.WINTER_WIND -> drawWinterWindVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.RESONANCE -> drawResonanceVisual(soundscape, t, seeds, activeDynamics)
            Soundscape.NIGHT_TRAIN -> drawNightTrainVisual(soundscape, t, seeds, activeDynamics)
        }

        // Subtle harmonized color aura from the blended secondary layer
        if (secondarySoundscape != null && secondarySoundscape != soundscape && blendMix > 0.02f) {
            val breathLift = activeDynamics.overallBreath * 0.09f
            val auraAlpha = (0.12f + blendMix * 0.22f + breathLift).coerceAtMost(0.42f)
            val auraScale = 0.50f + activeDynamics.lowSurge * 0.10f
            drawGlowingOrb(
                center = Offset(
                    size.width * (0.76f + 0.06f * sin(t * 0.09).toFloat()),
                    size.height * (0.28f + 0.04f * cos(t * 0.12).toFloat())
                ),
                radius = size.width.coerceAtLeast(size.height) * auraScale,
                color = secondarySoundscape.accentColor,
                alpha = auraAlpha
            )
        }

        // Living Touch Interaction visual response layer
        if (touchState.activePointer != null || touchState.trail.isNotEmpty()) {
            drawSceneTouchOverlay(soundscape, t, touchState, nowNanos)
        }
    }
}

private data class ParticleSeed(
    val x: Float,
    val y: Float,
    val size: Float,
    val speed: Float,
    val phase: Float
)

/** Positive modulo in [0f, 1f) so continuous time never causes particle wrap glitches. */
private fun wrap01(value: Double): Float {
    val m = value % 1.0
    return (if (m < 0.0) m + 1.0 else m).toFloat()
}

private fun DrawScope.drawGlowingOrb(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float
) {
    val safeAlpha = alpha.coerceIn(0f, 0.95f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = safeAlpha),
                color.copy(alpha = safeAlpha * 0.42f),
                Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawOrganicRibbon(
    yBaseFraction: Float,
    amplitudeFraction: Float,
    frequency: Float,
    phase: Float,
    topColor: Color,
    bottomColor: Color
) {
    val w = size.width
    val h = size.height
    val path = Path()
    val steps = 44
    val baseY = h * yBaseFraction
    val amp = h * amplitudeFraction

    path.moveTo(0f, h)
    for (i in 0..steps) {
        val frac = i.toFloat() / steps
        val x = w * frac
        val wave = sin(frac * frequency * PI.toFloat() + phase) * amp +
            cos(frac * (frequency * 0.63f) * PI.toFloat() - phase * 0.71f) * (amp * 0.45f)
        path.lineTo(x, baseY + wave)
    }
    path.lineTo(w, h)
    path.close()

    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(topColor, bottomColor),
            startY = baseY - amp * 1.5f,
            endY = h
        )
    )
}

/**
 * Draws a layered evergreen pine silhouette whose upper tiers gently lean and sway in the wind.
 */
private fun DrawScope.drawSwayingPineTree(
    baseX: Float,
    baseY: Float,
    height: Float,
    baseWidth: Float,
    swayOffsetPx: Float,
    color: Color
) {
    val trunkWidth = baseWidth * 0.14f
    val trunkTopY = baseY - height * 0.24f
    drawRect(
        color = color,
        topLeft = Offset(baseX - trunkWidth * 0.5f, trunkTopY),
        size = Size(trunkWidth, baseY - trunkTopY + 8f)
    )

    val tiers = 4
    for (tier in 0 until tiers) {
        val fracBottom = 0.14f + tier * 0.21f
        val fracTop = (fracBottom + 0.34f).coerceAtMost(1.02f)
        val yBottom = baseY - height * fracBottom
        val yTop = baseY - height * fracTop
        val tierHalfW = baseWidth * (0.52f - tier * 0.105f)

        val bottomSway = swayOffsetPx * (fracBottom * fracBottom)
        val topSway = swayOffsetPx * (fracTop * fracTop)

        val path = Path().apply {
            moveTo(baseX + topSway, yTop)
            quadraticTo(
                baseX + tierHalfW * 0.45f + bottomSway,
                yBottom - (yBottom - yTop) * 0.18f,
                baseX + tierHalfW + bottomSway,
                yBottom
            )
            quadraticTo(
                baseX + bottomSway,
                yBottom - (yBottom - yTop) * 0.10f,
                baseX - tierHalfW + bottomSway,
                yBottom
            )
            quadraticTo(
                baseX - tierHalfW * 0.45f + bottomSway,
                yBottom - (yBottom - yTop) * 0.18f,
                baseX + topSway,
                yTop
            )
            close()
        }
        drawPath(path = path, color = color)
    }
}

// 1. FIREPLACE: Calm, warm hearth pulse, layered curling flames, glowing coals & unhurried drifting embers
private fun DrawScope.drawFireplaceVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val hearthPulse = 0.90f + 0.06f * sin(t * 0.45).toFloat() + 0.04f * sin(t * 1.05).toFloat() + d.lowSurge * 0.15f
    val crackleFlare = d.highTransient
    val hearthBaseY = h * 0.94f

    // Warm hearth radiance illuminating the darkened firebox behind the taller flames
    drawGlowingOrb(
        center = Offset(w * (0.50f + 0.04f * sin(t * 0.24).toFloat()), h * 0.78f),
        radius = w.coerceAtLeast(h) * 0.70f * hearthPulse,
        color = s.primaryColor,
        alpha = 0.58f + d.lowEnergy * 0.16f
    )
    drawGlowingOrb(
        center = Offset(w * (0.38f + 0.05f * cos(t * 0.20).toFloat()), h * 0.70f),
        radius = w.coerceAtLeast(h) * (0.45f + crackleFlare * 0.10f),
        color = s.accentColor,
        alpha = 0.34f + crackleFlare * 0.18f
    )
    drawGlowingOrb(
        center = Offset(w * (0.62f + 0.05f * sin(t * 0.28).toFloat()), h * 0.72f),
        radius = w.coerceAtLeast(h) * (0.39f + d.lowSurge * 0.08f),
        color = s.highlightColor,
        alpha = 0.20f + crackleFlare * 0.16f
    )

    // Helper: sculpted curling vertical flame tongue with smooth organic S-curve taper
    fun drawFlameTongue(
        cx: Float,
        baseY: Float,
        halfW: Float,
        height: Float,
        tipLean: Float,
        midCurl: Float,
        tipColor: Color,
        midColor: Color,
        baseColor: Color
    ) {
        val tipX = cx + tipLean
        val tipY = baseY - height
        val flamePath = Path().apply {
            moveTo(cx - halfW, baseY)
            cubicTo(
                cx - halfW * 1.15f + midCurl * 0.35f, baseY - height * 0.28f,
                cx - halfW * 0.42f + midCurl, baseY - height * 0.68f,
                tipX, tipY
            )
            cubicTo(
                cx + halfW * 0.42f + midCurl * 0.75f, baseY - height * 0.64f,
                cx + halfW * 1.15f + midCurl * 0.25f, baseY - height * 0.26f,
                cx + halfW, baseY
            )
            close()
        }
        drawPath(
            path = flamePath,
            brush = Brush.verticalGradient(
                colors = listOf(tipColor, midColor, baseColor),
                startY = tipY,
                endY = baseY
            )
        )
    }

    // Back flame layer: tall, broad, slow-swaying deep crimson-orange flames
    val backFlames = listOf(
        Triple(0.28f, 0.098f, 0.36f),
        Triple(0.39f, 0.118f, 0.49f),
        Triple(0.50f, 0.132f, 0.58f),
        Triple(0.61f, 0.114f, 0.48f),
        Triple(0.72f, 0.095f, 0.35f)
    )
    for ((idx, spec) in backFlames.withIndex()) {
        val (xFrac, wFrac, hFrac) = spec
        val stretch = 1f + 0.09f * sin(t * (0.72 + idx * 0.11) + idx * 1.7).toFloat() +
            0.05f * cos(t * (1.35 + idx * 0.09) + idx).toFloat() + d.lowSurge * 0.12f
        val lean = (sin(t * (0.64 + idx * 0.08) + idx * 2.1).toFloat() +
            0.4f * sin(t * 1.28 + idx).toFloat()) * w * 0.036f
        val curl = cos(t * (0.78 + idx * 0.07) + idx * 1.3).toFloat() * w * 0.025f

        drawFlameTongue(
            cx = w * xFrac,
            baseY = hearthBaseY,
            halfW = w * wFrac,
            height = h * hFrac * stretch,
            tipLean = lean,
            midCurl = curl,
            tipColor = s.primaryColor.copy(alpha = 0.04f),
            midColor = s.primaryColor.copy(alpha = 0.62f + d.lowEnergy * 0.12f),
            baseColor = Color(0xFF7A1D0E).copy(alpha = 0.85f)
        )
    }

    // Mid flame layer: tall lively amber-tangerine tongues reacting to crackles
    val midFlames = listOf(
        Triple(0.34f, 0.080f, 0.37f),
        Triple(0.45f, 0.098f, 0.47f),
        Triple(0.55f, 0.095f, 0.45f),
        Triple(0.66f, 0.078f, 0.35f)
    )
    for ((idx, spec) in midFlames.withIndex()) {
        val (xFrac, wFrac, hFrac) = spec
        val stretch = 1f + 0.11f * sin(t * (0.98 + idx * 0.14) + idx * 2.3).toFloat() +
            0.05f * sin(t * 1.72 + idx * 1.1).toFloat() + crackleFlare * 0.16f
        val lean = (cos(t * (0.88 + idx * 0.11) + idx * 1.6).toFloat() +
            0.35f * sin(t * 1.56 + idx).toFloat()) * w * 0.032f
        val curl = sin(t * (1.02 + idx * 0.09) + idx * 2.0).toFloat() * w * 0.022f

        drawFlameTongue(
            cx = w * xFrac,
            baseY = hearthBaseY,
            halfW = w * wFrac,
            height = h * hFrac * stretch,
            tipLean = lean,
            midCurl = curl,
            tipColor = s.accentColor.copy(alpha = 0.06f),
            midColor = s.accentColor.copy(alpha = (0.72f + crackleFlare * 0.16f).coerceAtMost(0.92f)),
            baseColor = s.primaryColor.copy(alpha = 0.88f)
        )
    }

    // Inner core layer: bright warm golden-white flame hearts rising from the logs
    val coreFlames = listOf(
        Triple(0.42f, 0.058f, 0.27f),
        Triple(0.50f, 0.070f, 0.34f),
        Triple(0.58f, 0.056f, 0.26f)
    )
    for ((idx, spec) in coreFlames.withIndex()) {
        val (xFrac, wFrac, hFrac) = spec
        val stretch = 1f + 0.12f * sin(t * (1.22 + idx * 0.18) + idx * 1.4).toFloat() + crackleFlare * 0.20f
        val lean = sin(t * (1.12 + idx * 0.15) + idx * 2.5).toFloat() * w * 0.022f
        val curl = cos(t * (1.26 + idx * 0.12) + idx).toFloat() * w * 0.016f

        drawFlameTongue(
            cx = w * xFrac,
            baseY = hearthBaseY,
            halfW = w * wFrac,
            height = h * hFrac * stretch,
            tipLean = lean,
            midCurl = curl,
            tipColor = s.highlightColor.copy(alpha = 0.10f),
            midColor = s.highlightColor.copy(alpha = (0.78f + crackleFlare * 0.18f).coerceAtMost(0.95f)),
            baseColor = Color(0xFFFFF4D6).copy(alpha = 0.86f)
        )
    }

    // Dark charred hearth logs & glowing ember coal bed grounding the flames
    val leftLog = Path().apply {
        moveTo(w * 0.22f, h * 0.99f)
        lineTo(w * 0.24f, h * 0.91f)
        lineTo(w * 0.56f, h * 0.885f)
        lineTo(w * 0.55f, h * 0.99f)
        close()
    }
    val rightLog = Path().apply {
        moveTo(w * 0.45f, h * 0.99f)
        lineTo(w * 0.46f, h * 0.89f)
        lineTo(w * 0.77f, h * 0.915f)
        lineTo(w * 0.79f, h * 0.99f)
        close()
    }
    drawPath(leftLog, Color(0xFF1A0A06).copy(alpha = 0.92f))
    drawPath(rightLog, Color(0xFF140704).copy(alpha = 0.94f))

    // Glowing red-orange coal bed simmering around the base of the logs
    for (coal in 0..6) {
        val cx = w * (0.26f + coal * 0.08f)
        val cy = h * (0.945f + (coal % 2) * 0.018f)
        val coalPulse = 0.55f + 0.45f * (0.5f + 0.5f * sin(t * (0.55 + coal * 0.09) + coal * 1.3).toFloat())
        drawGlowingOrb(
            center = Offset(cx, cy),
            radius = w * 0.07f,
            color = if (coal % 2 == 0) s.accentColor else s.primaryColor,
            alpha = (0.34f * coalPulse + crackleFlare * 0.16f).coerceAtMost(0.68f)
        )
    }

    // 56 unhurried drifting embers rising smoothly out of the flame column
    for (seed in seeds.take(56)) {
        val progress = wrap01(seed.y + t * (0.042 + seed.speed * 0.052))
        val emberY = h * (0.92f - progress * 0.98f)
        val fanOut = 0.26f + progress * 0.42f
        val swirl = sin(t * (0.42 + seed.speed * 0.28) + seed.phase).toFloat() * w * 0.036f +
            cos(progress * 6f + seed.phase) * w * 0.016f
        val emberX = w * (0.50f + (seed.x - 0.5f) * fanOut) + swirl
        val fade = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
        val flareBoost = 1f + crackleFlare * 0.55f
        val radius = (2.0f + seed.size * 3.8f) * (1f - progress * 0.44f) * flareBoost

        drawCircle(
            color = s.highlightColor.copy(alpha = (fade * (0.74f + crackleFlare * 0.22f)).coerceAtMost(0.95f)),
            radius = radius,
            center = Offset(emberX, emberY)
        )
        drawCircle(
            color = s.accentColor.copy(alpha = fade * (0.28f + crackleFlare * 0.20f)),
            radius = radius * 2.8f,
            center = Offset(emberX, emberY)
        )
    }
}

// 2. FOREST: Sunlit golden-morning daytime woodland, swaying layered evergreen pines & drifting sunbeams
private fun DrawScope.drawForestVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val gust = d.lowSurge
    val birdShimmer = d.highTransient

    // Bright golden-morning daytime woodland sky
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF4F9ED6),
                Color(0xFF8FD0D8),
                Color(0xFFD9EED6),
                Color(0xFFF6ECC8)
            ),
            startY = 0f,
            endY = h * 0.66f
        ),
        topLeft = Offset.Zero,
        size = Size(w, h)
    )

    // Warm radiant morning sun & golden canopy glow
    val sunCenter = Offset(
        w * (0.28f + 0.03f * sin(t * 0.06).toFloat()),
        h * 0.17f
    )
    drawGlowingOrb(
        center = sunCenter,
        radius = w.coerceAtLeast(h) * (0.48f + gust * 0.08f),
        color = Color(0xFFFFF4C8),
        alpha = 0.56f + gust * 0.12f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFDF0).copy(alpha = 0.96f),
                Color(0xFFFFEBA8).copy(alpha = 0.64f),
                Color.Transparent
            ),
            center = sunCenter,
            radius = w.coerceAtMost(h) * 0.10f
        ),
        radius = w.coerceAtMost(h) * 0.10f,
        center = sunCenter
    )

    // Soft lazy sunlit morning clouds drifting across the sky
    for (c in 0..2) {
        val cx = wrap01(0.18 + c * 0.34 + t * (0.005 + c * 0.0015)) * w * 1.24f - w * 0.12f
        val cy = h * (0.14f + (c % 2) * 0.10f)
        val rx = w * (0.11f + (c % 2) * 0.04f)
        val ry = h * 0.034f
        drawOval(
            color = Color.White.copy(alpha = 0.32f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f)
        )
    }

    // Warm golden sunbeams streaming diagonally from the upper-left morning sun
    for (beam in 0..3) {
        val bx = w * (0.12f + beam * 0.21f + 0.025f * sin(t * 0.09 + beam * 1.4).toFloat())
        val beamW = w * (0.09f + (beam % 2) * 0.04f)
        val beamAlpha = (0.14f + 0.05f * sin(t * 0.14 + beam).toFloat() + gust * 0.06f).coerceIn(0.08f, 0.28f)
        val beamPath = Path().apply {
            moveTo(bx, 0f)
            lineTo(bx + beamW, 0f)
            lineTo(bx + beamW + w * 0.24f, h)
            lineTo(bx + w * 0.16f, h)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFF7D6).copy(alpha = beamAlpha),
                    Color(0xFFE6F4C8).copy(alpha = beamAlpha * 0.50f),
                    Color.Transparent
                )
            )
        )
    }

    // Nimble morning woodland songbirds (warblers & finches) flitting in gentle bounding arcs across the sunlit sky
    for (b in 0..4) {
        val goingRight = b % 2 == 0
        val speed = 0.015 + (b % 3) * 0.0045
        val rawX = if (goingRight) {
            wrap01(0.08 + b * 0.21 + t * speed) * 1.24f - 0.12f
        } else {
            wrap01(0.88 - b * 0.19 - t * speed) * 1.24f - 0.12f
        }
        val bx = rawX * w
        // Characteristic songbird undulating "bounding" flight arc (gentle dip-and-lift wave)
        val boundWave = sin(t * (1.55 + b * 0.22) + b * 2.1).toFloat()
        val by = h * (0.14f + b * 0.056f) + boundWave * h * 0.018f
        val dir = if (goingRight) 1f else -1f
        val scale = 0.80f + (b % 3) * 0.22f
        val span = 8.5f * scale
        // Quick intermittent songbird wingbeats (fluttering on the lift, tucked briefly on the glide)
        val flapBurst = (0.5f + 0.5f * sin(t * (1.55 + b * 0.22) + b * 2.1 + 0.8).toFloat()).pow(1.2f)
        val flap = sin(t * (7.2 + b * 0.9) + b * 1.4).toFloat() * span * (0.36f + 0.34f * flapBurst)
        val fade = sin(rawX.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
        val birdColor = Color(0xFF193C32).copy(alpha = (fade * (0.64f + birdShimmer * 0.18f)).coerceAtMost(0.86f))

        // Compact songbird silhouette: tiny arched body + slender trailing tail + nimble curved wings
        drawOval(
            color = birdColor,
            topLeft = Offset(bx - 3.6f * scale, by - 1.8f * scale),
            size = Size(7.2f * scale, 3.6f * scale)
        )
        drawLine(
            color = birdColor,
            start = Offset(bx - dir * 2.5f * scale, by + 0.3f * scale),
            end = Offset(bx - dir * 7.5f * scale, by + 1.8f * scale),
            strokeWidth = 1.6f * scale,
            cap = StrokeCap.Round
        )
        val wingPath = Path().apply {
            moveTo(bx - span * 0.95f, by - flap)
            quadraticTo(bx - span * 0.35f, by - span * 0.38f - flap * 0.35f, bx, by - 0.5f * scale)
            quadraticTo(bx + span * 0.35f, by - span * 0.38f - flap * 0.35f, bx + span * 0.95f, by - flap)
        }
        drawPath(
            path = wingPath,
            color = birdColor,
            style = Stroke(width = 1.8f * scale, cap = StrokeCap.Round)
        )
    }

    // Still distant sunlit misty woodland ridge anchoring the far pines
    val farRidge = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.62f)
        cubicTo(w * 0.24f, h * 0.54f, w * 0.48f, h * 0.64f, w * 0.74f, h * 0.56f)
        cubicTo(w * 0.87f, h * 0.53f, w * 0.95f, h * 0.58f, w, h * 0.59f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = farRidge,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF66AC93), Color(0xFF3E846B)),
            startY = h * 0.53f,
            endY = h
        )
    )

    // Layer 1 (Distant sunlit misty blue-green ridge pines)
    val farTrees = listOf(0.06f, 0.15f, 0.25f, 0.36f, 0.47f, 0.58f, 0.69f, 0.80f, 0.91f)
    for ((idx, xf) in farTrees.withIndex()) {
        val treeH = h * (0.28f + (idx % 3) * 0.06f)
        val sway = (sin(t * 0.24 + idx * 0.9).toFloat() + 0.35f * sin(t * 0.52 + idx).toFloat()) * (4f + gust * 7f)
        drawSwayingPineTree(
            baseX = w * xf,
            baseY = h * 0.78f,
            height = treeH,
            baseWidth = treeH * 0.42f,
            swayOffsetPx = sway,
            color = Color(0xFF478F76).copy(alpha = 0.88f)
        )
    }

    // Soft warm sunlit morning mist drifting lazily between the distant & mid pine layers
    for (m in 0..3) {
        val mx = w * (0.14f + m * 0.24f + 0.05f * sin(t * (0.08 + m * 0.02) + m * 1.5).toFloat())
        val my = h * (0.69f + (m % 2) * 0.04f)
        drawGlowingOrb(
            center = Offset(mx, my),
            radius = w * 0.22f,
            color = Color(0xFFFFF8DC),
            alpha = 0.24f + gust * 0.08f
        )
    }

    // Still mid-ground sunlit mossy hillside anchoring the mid-ground evergreens
    val midHill = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.76f)
        cubicTo(w * 0.26f, h * 0.70f, w * 0.54f, h * 0.79f, w * 0.80f, h * 0.72f)
        cubicTo(w * 0.90f, h * 0.70f, w * 0.96f, h * 0.74f, w, h * 0.75f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = midHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF347C5B), Color(0xFF1F583E)),
            startY = h * 0.70f,
            endY = h
        )
    )

    // Layer 2 (Mid-ground lush sunlit emerald evergreens gently swaying in the breeze)
    val midTrees = listOf(
        Pair(0.09f, 0.48f),
        Pair(0.22f, 0.56f),
        Pair(0.36f, 0.44f),
        Pair(0.52f, 0.52f),
        Pair(0.67f, 0.46f),
        Pair(0.80f, 0.58f),
        Pair(0.92f, 0.49f)
    )
    for ((idx, spec) in midTrees.withIndex()) {
        val (xf, hf) = spec
        val treeH = h * hf
        val sway = (sin(t * 0.30 + xf * 5.0).toFloat() + 0.32f * cos(t * 0.64 + idx).toFloat()) * (7f + gust * 13f)
        drawSwayingPineTree(
            baseX = w * xf,
            baseY = h * 0.92f,
            height = treeH,
            baseWidth = treeH * 0.44f,
            swayOffsetPx = sway,
            color = Color(0xFF216246).copy(alpha = 0.94f)
        )
    }

    // Layer 3 (Foreground framing woodland pines on left & right edges, lush deep spruce green)
    val nearTrees = listOf(
        Pair(0.02f, 0.68f),
        Pair(0.13f, 0.60f),
        Pair(0.87f, 0.62f),
        Pair(0.98f, 0.70f)
    )
    for ((idx, spec) in nearTrees.withIndex()) {
        val (xf, hf) = spec
        val treeH = h * hf
        val sway = (sin(t * 0.35 + idx * 1.7).toFloat() + 0.30f * sin(t * 0.72 + idx).toFloat()) * (10f + gust * 16f)
        drawSwayingPineTree(
            baseX = w * xf,
            baseY = h * 1.02f,
            height = treeH,
            baseWidth = treeH * 0.46f,
            swayOffsetPx = sway,
            color = Color(0xFF134231).copy(alpha = 0.96f)
        )
    }

    // Lazily drifting warm sunlit woodland pollen motes
    for (seed in seeds.take(40)) {
        val xFrac = wrap01(seed.x + t * (0.009 + seed.speed * 0.012))
        val yFrac = wrap01(seed.y + t * (0.005 + seed.speed * 0.006))
        val x = xFrac * w
        val y = (0.08f + yFrac * 0.78f) * h + sin(t * (0.35 + seed.speed * 0.20) + seed.phase).toFloat() * h * 0.025f
        val shimmer = (0.42f + 0.48f * (0.5f + 0.5f * sin(t * (0.52 + seed.speed * 0.35) + seed.phase).toFloat()) + birdShimmer * 0.28f)
            .coerceAtMost(1f)
        val r = (2.4f + seed.size * 4.0f) * (1f + birdShimmer * 0.25f)
        drawGlowingOrb(
            center = Offset(x, y),
            radius = r * 3.2f,
            color = Color(0xFFFFF6CC),
            alpha = shimmer * 0.50f
        )
    }
}

// 3. NIGHT: Northern Lights (Aurora Borealis) dancing across a starry midnight sky over still arctic hills
private fun DrawScope.drawNightVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val noteShimmer = d.highTransient
    val padBreath = d.lowEnergy
    val auroraMint = Color(0xFF4CF2B2)
    val auroraCyan = Color(0xFF39D2E8)
    val auroraViolet = Color(0xFF9C6BFF)
    val auroraRose = Color(0xFFD16CD8)

    // 1. Ambient arctic sky glow behind the aurora curtains
    drawGlowingOrb(
        center = Offset(w * (0.34f + 0.06f * sin(t * 0.06).toFloat()), h * 0.30f),
        radius = w.coerceAtLeast(h) * (0.56f + padBreath * 0.10f),
        color = auroraMint,
        alpha = 0.12f + padBreath * 0.07f
    )
    drawGlowingOrb(
        center = Offset(w * (0.68f + 0.05f * cos(t * 0.05).toFloat()), h * 0.24f),
        radius = w.coerceAtLeast(h) * (0.50f + d.overallBreath * 0.08f),
        color = auroraViolet,
        alpha = 0.14f + noteShimmer * 0.07f
    )

    // 2. Serene glowing crescent-halo moon tucked softly in the upper-right starry sky
    val moonCenter = Offset(
        w * (0.80f + 0.018f * sin(t * 0.04).toFloat()),
        h * (0.20f + 0.014f * cos(t * 0.05).toFloat())
    )
    drawGlowingOrb(
        center = moonCenter,
        radius = w.coerceAtLeast(h) * (0.26f + padBreath * 0.05f),
        color = s.primaryColor,
        alpha = 0.34f + padBreath * 0.08f
    )
    drawGlowingOrb(
        center = moonCenter,
        radius = w.coerceAtLeast(h) * (0.11f + d.overallBreath * 0.03f),
        color = s.highlightColor,
        alpha = 0.30f + noteShimmer * 0.10f
    )
    val moonR = w.coerceAtMost(h) * 0.036f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF6FBFF), s.highlightColor.copy(alpha = 0.85f)),
            center = moonCenter,
            radius = moonR
        ),
        radius = moonR,
        center = moonCenter
    )

    // 3. Crisp starry arctic night field twinkling gently behind the aurora
    for (seed in seeds.take(76)) {
        val x = seed.x * w
        val y = seed.y * h * 0.72f
        val twinkle = (0.24f + 0.62f * (0.5f + 0.5f * sin(t * (0.32 + seed.speed * 0.44) + seed.phase).toFloat()) + noteShimmer * 0.22f)
            .coerceAtMost(1f)
        val radius = (1.05f + seed.size * 1.95f) * (1f + noteShimmer * 0.18f)
        drawCircle(
            color = s.highlightColor.copy(alpha = twinkle * 0.86f),
            radius = radius,
            center = Offset(x, y)
        )
    }

    // 4. Shimmering Northern Lights (Aurora Borealis) — 2 layered vertical light curtains arching across the sky
    for (curtain in 0..1) {
        val isFront = curtain == 1
        val cols = if (isFront) 68 else 48
        val startX = if (isFront) w * 0.02f else -w * 0.04f
        val spanW = if (isFront) w * 0.96f else w * 1.08f
        val colStep = spanW / cols.toFloat()
        val baseYFrac = if (isFront) 0.46f else 0.38f
        val maxCurtainH = h * (if (isFront) 0.34f else 0.30f)
        val speed = if (isFront) 0.24 else 0.15
        val phaseShift = if (isFront) 0.6 else 2.9

        for (i in 0..cols) {
            val u = i.toFloat() / cols.toFloat()
            val x = startX + u * spanW
            // Graceful horizontal envelope fading softly at both ends of the sky
            val endFade = sin(u * PI.toFloat()).pow(0.75f).coerceIn(0f, 1f)

            // Sweeping S-curve sky arc along which the aurora curtain drapes
            val arcLift = sin(u * PI.toFloat() * 1.15f + (if (isFront) 0.35f else -0.25f)) * h * 0.085f
            val ribbonWave = (
                sin(u * 6.8 + t * speed + phaseShift) * 0.52 +
                    sin(u * 11.5 - t * (speed * 0.72) + phaseShift * 1.7) * 0.30 +
                    cos(u * 4.2 + t * (speed * 0.45)) * 0.18
                ).toFloat()
            val bottomY = h * baseYFrac - arcLift + ribbonWave * h * (if (isFront) 0.055f else 0.042f)

            // Vertical ray shimmer — individual luminous streaks ripple smoothly along the curtain
            val rayRipple = (
                0.42f +
                    0.34f * (0.5f + 0.5f * sin(u * 18.0 - t * (speed * 2.1) + phaseShift).toFloat()) +
                    0.24f * (0.5f + 0.5f * cos(u * 29.0 + t * (speed * 1.6)).toFloat())
                )
            val rayHeight = maxCurtainH * (0.56f + 0.44f * rayRipple) * (1f + padBreath * 0.14f + noteShimmer * 0.10f)
            val topY = (bottomY - rayHeight).coerceAtLeast(h * 0.02f)

            // Subtle rightward/upward perspective slant of magnetic field lines
            val slantX = (u - 0.5f) * w * 0.07f + sin(t * 0.12 + u * 3.0).toFloat() * 10f
            val intensity = endFade * rayRipple * (if (isFront) 0.44f else 0.28f) *
                (0.88f + padBreath * 0.22f + noteShimmer * 0.18f)

            if (intensity > 0.015f) {
                val lowerColor = if (isFront) auroraMint else auroraCyan
                val midColor = if (isFront) auroraCyan else auroraMint
                val upperColor = if (isFront) auroraViolet else auroraRose

                drawLine(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.24f to upperColor.copy(alpha = (intensity * 0.42f).coerceAtMost(0.45f)),
                        0.58f to midColor.copy(alpha = (intensity * 0.72f).coerceAtMost(0.62f)),
                        0.86f to lowerColor.copy(alpha = (intensity * 1.00f).coerceAtMost(0.75f)),
                        0.96f to Color(0xFFA8FFE0).copy(alpha = (intensity * 0.65f).coerceAtMost(0.55f)),
                        1.00f to Color.Transparent,
                        startY = topY,
                        endY = bottomY + h * 0.025f
                    ),
                    start = Offset(x + slantX, topY),
                    end = Offset(x, bottomY + h * 0.025f),
                    strokeWidth = colStep * (if (isFront) 1.85f else 2.25f),
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 5. Rare, unhurried shooting star gliding softly across the upper sky (~every 22s)
    val meteorCycle = wrap01(t / 22.0)
    if (meteorCycle < 0.10f) {
        val p = meteorCycle / 0.10f
        val mx = w * (0.14f + p * 0.30f)
        val my = h * (0.10f + p * 0.13f)
        val tail = w * 0.080f
        val fade = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, s.highlightColor.copy(alpha = fade * 0.74f)),
                start = Offset(mx - tail, my - tail * 0.44f),
                end = Offset(mx, my)
            ),
            start = Offset(mx - tail, my - tail * 0.44f),
            end = Offset(mx, my),
            strokeWidth = 2.1f,
            cap = StrokeCap.Round
        )
    }

    // 6. Still distant arctic midnight hill silhouette catching subtle aurora emerald-indigo sky bounce
    val farHill = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.74f)
        cubicTo(w * 0.22f, h * 0.65f, w * 0.44f, h * 0.77f, w * 0.68f, h * 0.68f)
        cubicTo(w * 0.84f, h * 0.63f, w * 0.93f, h * 0.70f, w, h * 0.69f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = farHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF152947).copy(alpha = 0.88f), s.deepBackground),
            startY = h * 0.63f,
            endY = h
        )
    )

    // Soft aurora-tinted valley mist resting quietly between the midnight hills
    for (m in 0..2) {
        val mx = w * (0.20f + m * 0.30f + 0.05f * sin(t * (0.06 + m * 0.02) + m * 1.8).toFloat())
        val my = h * (0.77f + (m % 2) * 0.03f)
        drawGlowingOrb(
            center = Offset(mx, my),
            radius = w * 0.28f,
            color = if (m == 1) auroraMint else auroraCyan,
            alpha = 0.09f + padBreath * 0.06f
        )
    }

    // 7. Still dark foreground arctic slope
    val nearHill = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.85f)
        cubicTo(w * 0.28f, h * 0.79f, w * 0.56f, h * 0.89f, w * 0.82f, h * 0.82f)
        cubicTo(w * 0.91f, h * 0.80f, w * 0.96f, h * 0.83f, w, h * 0.84f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = nearHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF091226).copy(alpha = 0.95f), s.deepBackground),
            startY = h * 0.79f,
            endY = h
        )
    )
}

// 4. OCEAN: Golden-hour coastal sunset, backlit drifting clouds, turquoise swells & molten gold surf
private fun DrawScope.drawOceanVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val swell = d.lowSurge
    val foam = d.highTransient
    val horizonY = h * 0.45f

    // 1. Rich golden-hour sunset sky: deep twilight indigo -> dusty rose -> coral -> warm amber horizon
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF182747),
                Color(0xFF4F385E),
                Color(0xFFC96A5B),
                Color(0xFFF3A76A),
                Color(0xFFFCD68E)
            ),
            startY = 0f,
            endY = horizonY
        ),
        topLeft = Offset.Zero,
        size = Size(w, horizonY + 2f)
    )

    // 2. Luminous low sunset sun hovering gently just above the sea horizon
    val sunX = w * (0.50f + 0.02f * sin(t * 0.035).toFloat())
    val sunR = w.coerceAtMost(h) * 0.072f
    val sunY = horizonY - sunR * 0.78f

    drawGlowingOrb(
        center = Offset(sunX, horizonY - sunR * 0.35f),
        radius = w.coerceAtLeast(h) * (0.44f + swell * 0.06f),
        color = Color(0xFFFFB266),
        alpha = 0.42f + d.overallBreath * 0.08f
    )
    drawGlowingOrb(
        center = Offset(sunX, sunY),
        radius = sunR * 3.0f,
        color = Color(0xFFFFE096),
        alpha = 0.56f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFCEB),
                Color(0xFFFFDF8E),
                Color(0xFFF6995C)
            ),
            center = Offset(sunX, sunY - sunR * 0.12f),
            radius = sunR * 1.15f
        ),
        radius = sunR,
        center = Offset(sunX, sunY)
    )

    // 3. Soft backlit coastal clouds drifting lazily across the sunset sky
    for (c in 0..4) {
        val cx = wrap01(0.10 + c * 0.22 + t * (0.0045 + (c % 2) * 0.002)) * w * 1.28f - w * 0.14f
        val cy = h * (0.13f + (c % 3) * 0.085f)
        val rx = w * (0.11f + (c % 2) * 0.055f)
        val ry = h * (0.024f + (c % 2) * 0.010f)

        // Warm apricot-gold sunlit underside rim
        drawOval(
            color = Color(0xFFFFC78A).copy(alpha = 0.34f),
            topLeft = Offset(cx - rx * 0.94f, cy - ry * 0.55f),
            size = Size(rx * 1.88f, ry * 1.65f)
        )
        // Soft dusty twilight-plum upper cloud body
        drawOval(
            color = Color(0xFF473357).copy(alpha = 0.38f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 1.6f)
        )
    }

    // 4. Distant serene seabirds gliding gently across the golden sky
    for (b in 0..3) {
        val rawX = wrap01(0.15 + b * 0.24 + t * (0.011 + b * 0.0025)) * 1.24f - 0.12f
        val bx = rawX * w
        val by = h * (0.16f + b * 0.048f) + sin(t * 0.45 + b * 1.9).toFloat() * h * 0.012f
        val span = (10f + (b % 2) * 4.5f)
        val flap = sin(t * (2.2 + b * 0.3) + b * 1.7).toFloat() * (span * 0.28f)
        val fade = sin(rawX.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
        val birdPath = Path().apply {
            moveTo(bx - span, by - flap)
            quadraticTo(bx - span * 0.45f, by - span * 0.35f, bx, by)
            quadraticTo(bx + span * 0.45f, by - span * 0.35f, bx + span, by - flap)
        }
        drawPath(
            path = birdPath,
            color = Color(0xFF281C38).copy(alpha = fade * 0.62f),
            style = Stroke(width = 1.9f, cap = StrokeCap.Round)
        )
    }

    // 5. Deep coastal turquoise-teal ocean base below horizon
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF2B6F7D),
                Color(0xFF175E73),
                Color(0xFF103A52),
                Color(0xFF0E2234)
            ),
            startY = horizonY,
            endY = h
        ),
        topLeft = Offset(0f, horizonY),
        size = Size(w, h - horizonY)
    )

    // Warm golden horizon haze kissing the water surface
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0x44F4976C),
                Color(0xCCF7BC78),
                Color(0xFFFFF3C7),
                Color(0xCCF7BC78),
                Color(0x44F4976C)
            )
        ),
        start = Offset(0f, horizonY),
        end = Offset(w, horizonY),
        strokeWidth = 2.6f
    )

    // 6. Rolling turquoise-teal open-ocean swells catching warm sunset light
    drawOrganicRibbon(
        0.55f - swell * 0.022f,
        0.024f + swell * 0.012f,
        2.0f,
        (t * 0.22).toFloat(),
        Color(0xFF268296).copy(alpha = 0.56f),
        Color(0xFF124259).copy(alpha = 0.88f)
    )
    drawOrganicRibbon(
        0.69f - swell * 0.028f,
        0.032f + swell * 0.015f,
        2.4f,
        (-t * 0.27).toFloat(),
        Color(0xFF1E758A).copy(alpha = 0.64f),
        Color(0xFF0D283C)
    )

    // 7. Molten gold & warm coral sunset path dancing down the ocean swells
    val reflectionRows = 24
    for (r in 0 until reflectionRows) {
        val depthFrac = r.toFloat() / (reflectionRows - 1)
        val ry = horizonY + (h * 0.43f) * depthFrac.pow(1.22f) + 5f
        val shimmerOffset = sin(t * (0.62 + (r % 4) * 0.14) + r * 0.9).toFloat() * (8f + depthFrac * 26f)
        val halfSpan = w * (0.028f + depthFrac * 0.14f) * (0.82f + 0.18f * cos(t * 0.48 + r).toFloat())
        val alpha = ((0.64f - depthFrac * 0.24f) + swell * 0.18f).coerceIn(0.14f, 0.86f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFF4976C).copy(alpha = alpha * 0.72f),
                    Color(0xFFFFE29B).copy(alpha = alpha),
                    Color(0xFFFFFCE6).copy(alpha = alpha * 0.88f),
                    Color(0xFFFFE29B).copy(alpha = alpha),
                    Color(0xFFF4976C).copy(alpha = alpha * 0.72f),
                    Color.Transparent
                ),
                startX = sunX + shimmerOffset - halfSpan,
                endX = sunX + shimmerOffset + halfSpan
            ),
            start = Offset(sunX + shimmerOffset - halfSpan, ry),
            end = Offset(sunX + shimmerOffset + halfSpan, ry),
            strokeWidth = 2.2f + depthFrac * 3.6f,
            cap = StrokeCap.Round
        )
    }

    // 8. Sunlit foaming coastal surf advancing & receding over wet reflective twilight sand
    val tideShift = sin(t * 0.34).toFloat() * 0.022f + swell * 0.028f
    val surfBaseY = 0.85f - tideShift
    val surfAmp = 0.024f + foam * 0.010f
    val surfPhase = (t * 0.34).toFloat()

    // Advancing surf water body
    drawOrganicRibbon(
        surfBaseY,
        surfAmp,
        2.8f,
        surfPhase,
        Color(0xFFFFEBD2).copy(alpha = (0.44f + foam * 0.24f + swell * 0.14f).coerceAtMost(0.82f)),
        Color(0xFF193042)
    )

    // Crisp sunlit white breaking foam crest hugging the top edge of the surf wave
    val foamCrest = Path()
    val crestSteps = 44
    val crestBasePx = h * surfBaseY
    val crestAmpPx = h * surfAmp
    for (i in 0..crestSteps) {
        val frac = i.toFloat() / crestSteps
        val x = w * frac
        val wave = sin(frac * 2.8f * PI.toFloat() + surfPhase) * crestAmpPx +
            cos(frac * (2.8f * 0.63f) * PI.toFloat() - surfPhase * 0.71f) * (crestAmpPx * 0.45f)
        if (i == 0) foamCrest.moveTo(x, crestBasePx + wave) else foamCrest.lineTo(x, crestBasePx + wave)
    }
    drawPath(
        path = foamCrest,
        color = Color(0xFFFFF8EC).copy(alpha = (0.62f + foam * 0.26f).coerceAtMost(0.92f)),
        style = Stroke(width = 3.2f + foam * 2.0f, cap = StrokeCap.Round)
    )

    // Warm sunset-tinted wet shore wash receding along the bottom
    drawOrganicRibbon(
        surfBaseY + 0.062f,
        0.016f,
        3.2f,
        (-t * 0.38).toFloat(),
        Color(0xFFF4976C).copy(alpha = 0.24f + foam * 0.12f),
        Color(0xFF121F30)
    )
}

// 5. THUNDERSTORM: Drifting storm clouds, forked distant lightning bolts, natural steady rain & calm ripples
private fun DrawScope.drawThunderstormVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val splash = d.highTransient
    val mistBreath = d.overallBreath
    val thunderGlow = (d.lowSurge * 1.15f).pow(1.45f).coerceIn(0f, 1f)

    // Natural intermittent distant lightning strike (~every 10.5s) with realistic double-flicker fade
    val strikePeriod = 10.5
    val strikeIndex = (t / strikePeriod).toInt()
    val strikeLocal = (t % strikePeriod).toFloat()
    val boltFlash = when {
        strikeLocal < 0.08f -> (strikeLocal / 0.08f)
        strikeLocal < 0.22f -> 1f - ((strikeLocal - 0.08f) / 0.14f) * 0.72f
        strikeLocal < 0.30f -> 0.28f + ((strikeLocal - 0.22f) / 0.08f) * 0.62f
        strikeLocal < 0.62f -> 0.90f * (1f - (strikeLocal - 0.30f) / 0.32f).pow(1.6f)
        else -> 0f
    }.coerceIn(0f, 1f)
    val skyFlash = maxOf(thunderGlow * 0.85f, boltFlash)

    // Choose varied horizontal sky origin per strike so it feels organic
    val strikeSlots = floatArrayOf(0.66f, 0.28f, 0.50f, 0.76f, 0.36f)
    val boltOriginX = w * strikeSlots[((strikeIndex % strikeSlots.size) + strikeSlots.size) % strikeSlots.size]

    if (skyFlash > 0.05f) {
        drawGlowingOrb(
            center = Offset(
                if (boltFlash > 0.05f) boltOriginX else w * (0.50f + 0.20f * cos(t * 0.10).toFloat()),
                h * 0.18f
            ),
            radius = w.coerceAtLeast(h) * (0.58f + skyFlash * 0.30f),
            color = s.highlightColor,
            alpha = skyFlash * 0.48f
        )
    }

    drawGlowingOrb(
        center = Offset(w * (0.30f + 0.12f * sin(t * 0.09).toFloat()), h * 0.22f),
        radius = w.coerceAtLeast(h) * (0.62f + mistBreath * 0.10f),
        color = s.primaryColor,
        alpha = 0.46f + mistBreath * 0.10f + skyFlash * 0.18f
    )
    drawGlowingOrb(
        center = Offset(w * (0.74f + 0.10f * cos(t * 0.08).toFloat()), h * 0.34f),
        radius = w.coerceAtLeast(h) * (0.52f + d.lowSurge * 0.10f),
        color = s.accentColor,
        alpha = 0.24f + splash * 0.10f + skyFlash * 0.24f
    )

    // Forked lightning bolt descending from storm clouds toward the distant horizon
    if (boltFlash > 0.03f) {
        val dir = if (strikeIndex % 2 == 0) 1f else -1f
        val p0 = Offset(boltOriginX, h * 0.04f)
        val p1 = Offset(boltOriginX - w * 0.025f * dir, h * 0.17f)
        val p2 = Offset(boltOriginX + w * 0.018f * dir, h * 0.27f)
        val p3 = Offset(boltOriginX - w * 0.032f * dir, h * 0.42f)
        val p4 = Offset(boltOriginX + w * 0.008f * dir, h * 0.54f)
        val p5 = Offset(boltOriginX - w * 0.022f * dir, h * 0.69f)

        val mainBolt = Path().apply {
            moveTo(p0.x, p0.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(p3.x, p3.y)
            lineTo(p4.x, p4.y)
            lineTo(p5.x, p5.y)
        }
        val branchA = Path().apply {
            moveTo(p2.x, p2.y)
            lineTo(p2.x + w * 0.045f * dir, h * 0.37f)
            lineTo(p2.x + w * 0.032f * dir, h * 0.48f)
        }
        val branchB = Path().apply {
            moveTo(p3.x, p3.y)
            lineTo(p3.x - w * 0.042f * dir, h * 0.53f)
            lineTo(p3.x - w * 0.028f * dir, h * 0.61f)
        }

        // Soft electric outer glow halo
        drawPath(
            path = mainBolt,
            color = s.accentColor.copy(alpha = boltFlash * 0.36f),
            style = Stroke(width = 12f, cap = StrokeCap.Round)
        )
        drawPath(
            path = mainBolt,
            color = s.highlightColor.copy(alpha = boltFlash * 0.68f),
            style = Stroke(width = 5.2f, cap = StrokeCap.Round)
        )
        drawPath(
            path = mainBolt,
            color = Color.White.copy(alpha = boltFlash * 0.92f),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )

        // Delicate secondary forks
        for (branch in listOf(branchA, branchB)) {
            drawPath(
                path = branch,
                color = s.accentColor.copy(alpha = boltFlash * 0.28f),
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
            drawPath(
                path = branch,
                color = s.highlightColor.copy(alpha = boltFlash * 0.78f),
                style = Stroke(width = 1.8f, cap = StrokeCap.Round)
            )
        }
    }

    // Still dark distant storm horizon & wet reflective lake surface catching lightning flashes
    val lakeHorizonY = h * 0.72f
    val distantBank = Path().apply {
        moveTo(0f, lakeHorizonY)
        cubicTo(w * 0.18f, lakeHorizonY - h * 0.020f, w * 0.36f, lakeHorizonY - h * 0.008f, w * 0.54f, lakeHorizonY - h * 0.018f)
        cubicTo(w * 0.74f, lakeHorizonY - h * 0.026f, w * 0.88f, lakeHorizonY - h * 0.010f, w, lakeHorizonY - h * 0.014f)
        lineTo(w, lakeHorizonY + 4f)
        lineTo(0f, lakeHorizonY + 4f)
        close()
    }
    drawPath(distantBank, Color(0xFF060B14).copy(alpha = 0.86f))

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                s.primaryColor.copy(alpha = (0.28f + skyFlash * 0.24f).coerceAtMost(0.65f)),
                s.secondaryColor.copy(alpha = 0.82f),
                s.deepBackground
            ),
            startY = lakeHorizonY,
            endY = h
        ),
        topLeft = Offset(0f, lakeHorizonY),
        size = Size(w, h - lakeHorizonY)
    )
    // Subtle horizon shimmer line illuminated by lightning
    drawLine(
        color = s.highlightColor.copy(alpha = (0.14f + skyFlash * 0.34f).coerceAtMost(0.55f)),
        start = Offset(0f, lakeHorizonY),
        end = Offset(w, lakeHorizonY),
        strokeWidth = 1.6f
    )

    // Steady, calming diagonal rainfall
    for (seed in seeds.take(76)) {
        val progress = wrap01(seed.y + t * (0.24 + seed.speed * 0.24))
        val yNorm = progress * 1.16f - 0.08f
        val startX = wrap01(seed.x + yNorm * 0.08) * w
        val startY = yNorm * h
        val len = 24f + seed.size * 42f
        val alpha = (0.12f + seed.size * 0.20f + splash * 0.11f + skyFlash * 0.18f) *
            sin(yNorm.coerceIn(0f, 1f) * PI.toFloat())

        drawLine(
            color = s.highlightColor.copy(alpha = alpha.coerceIn(0f, 0.70f)),
            start = Offset(startX, startY),
            end = Offset(startX + len * 0.17f, startY + len),
            strokeWidth = 1.25f + seed.size * 1.1f,
            cap = StrokeCap.Round
        )
    }

    // Calm foreshortened expanding raindrops rippling across the wet lake surface
    for (seed in seeds.take(12)) {
        val ripplePhase = wrap01(seed.x + t * (0.11 + seed.speed * 0.07))
        val cx = w * (0.08f + seed.x * 0.84f)
        val cy = lakeHorizonY + h * (0.04f + seed.y * 0.21f)
        val rx = 10f + ripplePhase * (66f + splash * 22f)
        val ry = rx * 0.34f
        val alpha = (1f - ripplePhase) * (0.24f + splash * 0.30f + skyFlash * 0.14f)
        drawOval(
            color = s.highlightColor.copy(alpha = alpha.coerceAtMost(0.68f)),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.4f + splash * 1.0f)
        )
    }
}

// 6. WATERFALL: Vertical forest cliffside falls plunging into a billowing misty emerald-jade pool
private fun DrawScope.drawWaterfallVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val surge = d.lowSurge
    val spray = d.highTransient
    val poolTopY = h * 0.77f
    val cliffLipY = h * 0.22f

    // Helper: gently curved saddle lip across the waterfall crest
    fun lipYAt(xFrac: Float): Float {
        val norm = ((xFrac - 0.50f) / 0.14f).coerceIn(-1f, 1f)
        // Slight natural dip in the center where flow is deepest
        return cliffLipY + (1f - norm * norm) * h * 0.018f
    }

    // 1. Sunlit misty forest valley clearing above the hills
    drawGlowingOrb(
        center = Offset(w * (0.50f + 0.03f * sin(t * 0.08).toFloat()), h * 0.10f),
        radius = w.coerceAtLeast(h) * 0.58f,
        color = s.accentColor,
        alpha = 0.28f + surge * 0.08f
    )
    drawGlowingOrb(
        center = Offset(w * 0.50f, cliffLipY - h * 0.03f),
        radius = w * 0.30f,
        color = s.highlightColor,
        alpha = 0.22f + surge * 0.08f
    )

    // 2. Continuous recessed wet canyon rock face behind the hills and waterfall (no floating box)
    val backRockFace = Path().apply {
        moveTo(0f, h * 0.14f)
        cubicTo(
            w * 0.20f, h * 0.15f,
            w * 0.34f, cliffLipY - h * 0.01f,
            w * 0.50f, cliffLipY + h * 0.015f
        )
        cubicTo(
            w * 0.66f, cliffLipY - h * 0.01f,
            w * 0.80f, h * 0.14f,
            w, h * 0.12f
        )
        lineTo(w, poolTopY + h * 0.04f)
        lineTo(0f, poolTopY + h * 0.04f)
        close()
    }
    drawPath(
        path = backRockFace,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0A2420),
                s.secondaryColor.copy(alpha = 0.92f),
                Color(0xFF051513)
            ),
            startY = h * 0.12f,
            endY = poolTopY + h * 0.04f
        )
    )

    // 3. Soft feathered full-width waterfall curtain curving smoothly over the saddle crest
    val outerHalfTop = 0.138f + surge * 0.004f
    val outerHalfBot = 0.168f + surge * 0.008f
    val veilPath = Path().apply {
        moveTo(w * (0.50f - outerHalfTop), lipYAt(0.50f - outerHalfTop))
        cubicTo(
            w * 0.43f, cliffLipY + h * 0.016f,
            w * 0.57f, cliffLipY + h * 0.016f,
            w * (0.50f + outerHalfTop), lipYAt(0.50f + outerHalfTop)
        )
        cubicTo(
            w * (0.50f + outerHalfTop + 0.015f), h * 0.44f,
            w * (0.50f + outerHalfBot), h * 0.62f,
            w * (0.50f + outerHalfBot), poolTopY + h * 0.03f
        )
        lineTo(w * (0.50f - outerHalfBot), poolTopY + h * 0.03f)
        cubicTo(
            w * (0.50f - outerHalfBot), h * 0.62f,
            w * (0.50f - outerHalfTop - 0.015f), h * 0.44f,
            w * (0.50f - outerHalfTop), lipYAt(0.50f - outerHalfTop)
        )
        close()
    }
    drawPath(
        path = veilPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                s.accentColor.copy(alpha = 0.34f + surge * 0.08f),
                s.highlightColor.copy(alpha = 0.58f + surge * 0.10f),
                s.accentColor.copy(alpha = 0.34f + surge * 0.08f),
                Color.Transparent
            ),
            startX = w * (0.50f - outerHalfBot),
            endX = w * (0.50f + outerHalfBot)
        )
    )

    // Three organic tapered falling water streams with gentle sway and feathered edges
    val streams = listOf(
        Triple(0.435f, 0.048f, 0.50f),
        Triple(0.500f, 0.070f, 0.72f),
        Triple(0.565f, 0.046f, 0.48f)
    )
    for ((idx, stream) in streams.withIndex()) {
        val (cxFrac, halfWFrac, baseAlpha) = stream
        val sway = sin(t * (0.26 + idx * 0.07) + idx * 1.4).toFloat() * w * 0.005f
        val topHalf = w * halfWFrac * (1f + surge * 0.03f)
        val botHalf = topHalf * 1.24f
        val cx = w * cxFrac + sway
        val topY = lipYAt(cxFrac)

        val ribbonPath = Path().apply {
            moveTo(cx - topHalf, topY)
            cubicTo(
                cx - topHalf * 0.35f, topY + h * 0.008f,
                cx + topHalf * 0.35f, topY + h * 0.008f,
                cx + topHalf, topY
            )
            cubicTo(
                cx + topHalf * 1.08f, h * 0.45f,
                cx + botHalf, h * 0.64f,
                cx + botHalf, poolTopY + h * 0.02f
            )
            lineTo(cx - botHalf, poolTopY + h * 0.02f)
            cubicTo(
                cx - botHalf, h * 0.64f,
                cx - topHalf * 1.08f, h * 0.45f,
                cx - topHalf, topY
            )
            close()
        }
        drawPath(
            path = ribbonPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    s.highlightColor.copy(alpha = baseAlpha * 0.72f),
                    Color.White.copy(alpha = baseAlpha * 0.46f),
                    s.highlightColor.copy(alpha = baseAlpha * 0.72f),
                    Color.Transparent
                ),
                startX = cx - botHalf,
                endX = cx + botHalf
            )
        )
    }

    // Continuous shimmering vertical falling water streaks bounded naturally inside the chute
    for (seed in seeds.take(64)) {
        val progress = wrap01(seed.y + t * (0.20 + seed.speed * 0.22))
        val normX = (seed.x - 0.5f) * 2f // -1..1
        // Taper spread smoothly from lip width to plunge width
        val spreadHalf = 0.118f + progress * 0.032f
        val xFrac = 0.50f + normX * spreadHalf
        val startLipY = lipYAt(xFrac)
        val streakY = startLipY + progress * (poolTopY - startLipY)
        val streakX = w * xFrac + sin(progress * PI.toFloat() * 2f + seed.phase) * w * 0.004f
        val len = (22f + seed.size * 48f) * (1f + surge * 0.14f)
        val verticalFade = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
        val sideFade = (1f - normX * normX * 0.55f).coerceIn(0.25f, 1f)
        val alpha = (0.18f + seed.size * 0.28f + spray * 0.14f) * verticalFade * sideFade

        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = alpha.coerceIn(0f, 0.76f)),
                    s.highlightColor.copy(alpha = (alpha * 0.65f).coerceIn(0f, 0.58f)),
                    Color.Transparent
                ),
                startY = streakY - len * 0.5f,
                endY = streakY + len * 0.5f
            ),
            start = Offset(streakX, (streakY - len * 0.5f).coerceAtLeast(startLipY)),
            end = Offset(streakX, (streakY + len * 0.5f).coerceAtMost(poolTopY + 10f)),
            strokeWidth = 1.9f + seed.size * 2.4f,
            cap = StrokeCap.Round
        )
    }

    // Soft foaming crest highlight curving naturally over the rocky lip
    val crestPath = Path().apply {
        moveTo(w * 0.37f, lipYAt(0.37f))
        cubicTo(
            w * 0.44f, cliffLipY + h * 0.020f,
            w * 0.56f, cliffLipY + h * 0.020f,
            w * 0.63f, lipYAt(0.63f)
        )
    }
    drawPath(
        path = crestPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                s.highlightColor.copy(alpha = 0.55f + surge * 0.16f),
                Color.White.copy(alpha = 0.72f + surge * 0.16f),
                s.highlightColor.copy(alpha = 0.55f + surge * 0.16f),
                Color.Transparent
            ),
            startX = w * 0.36f,
            endX = w * 0.64f
        ),
        style = Stroke(width = 7f + surge * 3f, cap = StrokeCap.Round)
    )

    // 4. Foreground sculpted mossy hills & canyon cliffs drawn IN FRONT of the cascade flanks
    //    so the waterfall stays cleanly nested inside the hillside gorge
    val leftCliff = Path().apply {
        moveTo(0f, h * 0.08f)
        cubicTo(
            w * 0.14f, h * 0.07f,
            w * 0.28f, h * 0.13f,
            w * 0.375f, lipYAt(0.375f) - h * 0.005f
        )
        cubicTo(
            w * 0.355f, h * 0.36f,
            w * 0.365f, h * 0.50f,
            w * 0.335f, h * 0.64f
        )
        cubicTo(
            w * 0.315f, h * 0.72f,
            w * 0.28f, poolTopY + h * 0.02f,
            w * 0.22f, poolTopY + h * 0.06f
        )
        lineTo(0f, poolTopY + h * 0.08f)
        close()
    }
    drawPath(
        path = leftCliff,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF0A241E), Color(0xFF10332A), Color(0xFF061613)),
            start = Offset(0f, h * 0.08f),
            end = Offset(w * 0.38f, poolTopY)
        )
    )

    val rightCliff = Path().apply {
        moveTo(w, h * 0.06f)
        cubicTo(
            w * 0.86f, h * 0.06f,
            w * 0.72f, h * 0.13f,
            w * 0.625f, lipYAt(0.625f) - h * 0.005f
        )
        cubicTo(
            w * 0.645f, h * 0.35f,
            w * 0.635f, h * 0.51f,
            w * 0.665f, h * 0.64f
        )
        cubicTo(
            w * 0.685f, h * 0.72f,
            w * 0.72f, poolTopY + h * 0.02f,
            w * 0.78f, poolTopY + h * 0.06f
        )
        lineTo(w, poolTopY + h * 0.08f)
        close()
    }
    drawPath(
        path = rightCliff,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF10332A), Color(0xFF09211C), Color(0xFF04110F)),
            start = Offset(w * 0.62f, h * 0.06f),
            end = Offset(w, poolTopY)
        )
    )

    // Subtle layered wet rock strata shelves across left & right cliff faces for sculpted depth
    for (strata in 0..3) {
        val ly = h * (0.24f + strata * 0.13f)
        val leftEndX = w * (0.35f - strata * 0.015f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF1F5444).copy(alpha = 0.24f), Color(0xFF56B89A).copy(alpha = 0.14f), Color.Transparent),
                startX = w * 0.02f,
                endX = leftEndX
            ),
            start = Offset(w * 0.02f, ly + h * 0.015f),
            end = Offset(leftEndX, ly),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
        val ry = h * (0.22f + strata * 0.135f)
        val rightStartX = w * (0.65f + strata * 0.015f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color(0xFF56B89A).copy(alpha = 0.14f), Color(0xFF1F5444).copy(alpha = 0.22f)),
                startX = rightStartX,
                endX = w * 0.98f
            ),
            start = Offset(rightStartX, ry),
            end = Offset(w * 0.98f, ry + h * 0.016f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }

    // Lush emerald moss cushions crowning the upper cliff shoulders
    val mossPuffs = listOf(
        Triple(0.06f, 0.09f, 0.09f),
        Triple(0.18f, 0.11f, 0.10f),
        Triple(0.30f, 0.16f, 0.085f),
        Triple(0.70f, 0.16f, 0.085f),
        Triple(0.82f, 0.10f, 0.10f),
        Triple(0.94f, 0.08f, 0.09f)
    )
    for ((idx, puff) in mossPuffs.withIndex()) {
        val (mx, my, mr) = puff
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF2F7D5B).copy(alpha = 0.72f),
                    Color(0xFF164A37).copy(alpha = 0.85f)
                ),
                startY = h * (my - 0.03f),
                endY = h * (my + 0.05f)
            ),
            topLeft = Offset(w * (mx - mr), h * (my - 0.025f)),
            size = Size(w * mr * 2f, h * (0.062f + (idx % 2) * 0.014f))
        )
    }

    // Helper: graceful arching rainforest fern frond with delicate leaflets (unique to Waterfall)
    fun drawFernFrond(
        rootX: Float,
        rootY: Float,
        dirX: Float,
        length: Float,
        archLift: Float,
        swayPx: Float,
        color: Color
    ) {
        val tipX = rootX + dirX * length + swayPx
        val tipY = rootY + length * 0.28f + swayPx * 0.25f
        val ctrlX = rootX + dirX * length * 0.48f + swayPx * 0.45f
        val ctrlY = rootY - archLift
        val stemPath = Path().apply {
            moveTo(rootX, rootY)
            quadraticTo(ctrlX, ctrlY, tipX, tipY)
        }
        drawPath(
            path = stemPath,
            color = color,
            style = Stroke(width = 3.8f, cap = StrokeCap.Round)
        )
        val pairs = 8
        for (p in 1..pairs) {
            val u = p.toFloat() / (pairs + 1f)
            val inv = 1f - u
            val px = inv * inv * rootX + 2f * inv * u * ctrlX + u * u * tipX
            val py = inv * inv * rootY + 2f * inv * u * ctrlY + u * u * tipY
            val leafLen = length * 0.21f * sin(u * PI.toFloat()).coerceIn(0.36f, 1f)
            drawLine(
                color = color.copy(alpha = (color.alpha * 0.96f).coerceAtMost(0.95f)),
                start = Offset(px, py),
                end = Offset(px + dirX * leafLen * 0.56f, py - leafLen * 0.76f),
                strokeWidth = 4.6f * (1f - u * 0.38f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color.copy(alpha = (color.alpha * 0.88f).coerceAtMost(0.90f)),
                start = Offset(px, py),
                end = Offset(px + dirX * leafLen * 0.38f, py + leafLen * 0.84f),
                strokeWidth = 4.6f * (1f - u * 0.38f),
                cap = StrokeCap.Round
            )
        }
    }

    // Helper: painterly wine-crimson rainforest bud silhouette (3 tapered cupped petals anchored by a dark emerald calyx)
    fun drawRainforestBud(
        baseX: Float,
        baseY: Float,
        length: Float,
        dirAngleRad: Float,
        alpha: Float = 0.84f
    ) {
        val dirX = cos(dirAngleRad.toDouble()).toFloat()
        val dirY = sin(dirAngleRad.toDouble()).toFloat()
        val midX = baseX + dirX * length * 0.55f
        val midY = baseY + dirY * length * 0.55f

        // Very subtle shadowed crimson atmospheric wash so the bud melts into the humid canyon mist
        drawGlowingOrb(
            center = Offset(midX, midY),
            radius = length * 1.45f,
            color = Color(0xFF9E182B),
            alpha = 0.10f * alpha
        )

        // 3 overlapping tapered lanceolate petals fanning gently from the stem base
        val petalOffsets = floatArrayOf(-0.34f, 0.34f, 0f)
        val petalScales = floatArrayOf(0.84f, 0.82f, 1.0f)
        val petalAlphas = floatArrayOf(0.76f, 0.78f, 0.90f)
        for (p in 0 until 3) {
            val a = dirAngleRad + petalOffsets[p]
            val pLen = length * petalScales[p]
            val pWidth = pLen * (if (p == 2) 0.30f else 0.25f)
            val ux = cos(a.toDouble()).toFloat()
            val uy = sin(a.toDouble()).toFloat()
            val nx = -uy
            val ny = ux
            val tipX = baseX + ux * pLen
            val tipY = baseY + uy * pLen
            val bellyX = baseX + ux * pLen * 0.44f
            val bellyY = baseY + uy * pLen * 0.44f

            val petalPath = Path().apply {
                moveTo(baseX, baseY)
                quadraticTo(bellyX + nx * pWidth, bellyY + ny * pWidth, tipX, tipY)
                quadraticTo(bellyX - nx * pWidth, bellyY - ny * pWidth, baseX, baseY)
                close()
            }
            val pAlpha = alpha * petalAlphas[p]
            drawPath(
                path = petalPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF470B17).copy(alpha = 0.92f * pAlpha),
                        Color(0xFF9E1A30).copy(alpha = 0.88f * pAlpha),
                        Color(0xFFD64556).copy(alpha = 0.82f * pAlpha)
                    ),
                    start = Offset(baseX, baseY),
                    end = Offset(tipX, tipY)
                )
            )
        }

        // Small shadowed emerald calyx anchoring the bud organically to its vine or fern stem
        val calyxTipX = baseX + dirX * length * 0.24f
        val calyxTipY = baseY + dirY * length * 0.24f
        val cnx = -dirY * length * 0.14f
        val cny = dirX * length * 0.14f
        val calyxPath = Path().apply {
            moveTo(baseX - dirX * length * 0.08f, baseY - dirY * length * 0.08f)
            lineTo(calyxTipX + cnx, calyxTipY + cny)
            lineTo(baseX + dirX * length * 0.15f, baseY + dirY * length * 0.15f)
            lineTo(calyxTipX - cnx, calyxTipY - cny)
            close()
        }
        drawPath(calyxPath, Color(0xFF1A4F3B).copy(alpha = 0.90f * alpha))
    }

    val budBaseLen = w.coerceAtMost(h) * 0.026f

    // Swaying hanging rainforest vines draped down the misty canyon walls
    val vineAnchors = listOf(
        Triple(0.28f, 0.15f, 0.25f),
        Triple(0.34f, 0.19f, 0.20f),
        Triple(0.66f, 0.19f, 0.22f),
        Triple(0.73f, 0.15f, 0.26f)
    )
    for ((idx, vine) in vineAnchors.withIndex()) {
        val (vxFrac, vyFrac, lenFrac) = vine
        val vx = w * vxFrac
        val vy = h * vyFrac
        val vLen = h * lenFrac
        val sway = sin(t * (0.55 + idx * 0.09) + idx * 1.6).toFloat() * (6f + surge * 7f)
        val vinePath = Path().apply {
            moveTo(vx, vy)
            cubicTo(
                vx + sway * 0.4f, vy + vLen * 0.35f,
                vx - sway * 0.3f, vy + vLen * 0.70f,
                vx + sway, vy + vLen
            )
        }
        val vineColor = Color(0xFF287354).copy(alpha = 0.88f)
        drawPath(
            path = vinePath,
            color = vineColor,
            style = Stroke(width = 3.4f, cap = StrokeCap.Round)
        )
        // Fuller lush hanging vine leaves catching soft canyon light
        for (leaf in 1..6) {
            val u = leaf / 7f
            val lx = vx + sway * u * u
            val ly = vy + vLen * u
            val side = if (leaf % 2 == 0) 1f else -1f
            val leafW = 14.5f * (1f - u * 0.22f)
            val leafH = 8.2f * (1f - u * 0.22f)
            drawOval(
                color = Color(0xFF3EA376).copy(alpha = 0.84f),
                topLeft = Offset(lx + (if (side > 0f) -1f else -(leafW - 1f)), ly - leafH * 0.5f),
                size = Size(leafW, leafH)
            )
            // Secondary opposite bud on alternate nodes for lushness
            if (leaf % 2 == 1) {
                drawOval(
                    color = Color(0xFF2D855F).copy(alpha = 0.78f),
                    topLeft = Offset(lx + (if (side > 0f) -(leafW * 0.72f) else 0f), ly - leafH * 0.2f),
                    size = Size(leafW * 0.74f, leafH * 0.76f)
                )
            }
        }
        // Subtle drooping wine-crimson rainforest buds swaying naturally along the outer vines
        if (idx == 0 || idx == 3) {
            val u1 = if (idx == 0) 0.56f else 0.50f
            val u2 = if (idx == 0) 0.80f else 0.74f
            val sideSign = if (idx == 0) -1f else 1f
            drawRainforestBud(
                baseX = vx + sway * u1 * u1,
                baseY = vy + vLen * u1,
                length = budBaseLen * 0.84f,
                dirAngleRad = (PI.toFloat() * 0.5f) + sideSign * 0.34f - sway * 0.012f,
                alpha = 0.80f
            )
            drawRainforestBud(
                baseX = vx + sway * u2 * u2,
                baseY = vy + vLen * u2,
                length = budBaseLen * 0.64f,
                dirAngleRad = (PI.toFloat() * 0.5f) - sideSign * 0.26f - sway * 0.014f,
                alpha = 0.74f
            )
        }
    }

    // Arching cliff-top rainforest ferns framing both upper shoulders
    val fernSwayL = sin(t * 0.42).toFloat() * (4f + surge * 5f)
    val fernSwayR = cos(t * 0.38 + 1.1).toFloat() * (4f + surge * 5f)
    drawFernFrond(w * 0.24f, h * 0.13f, 1f, w * 0.11f, h * 0.045f, fernSwayL, Color(0xFF2E8560).copy(alpha = 0.85f))
    drawFernFrond(w * 0.12f, h * 0.10f, 1f, w * 0.10f, h * 0.040f, fernSwayL * 0.8f, Color(0xFF3E9E72).copy(alpha = 0.78f))
    drawFernFrond(w * 0.76f, h * 0.13f, -1f, w * 0.11f, h * 0.045f, fernSwayR, Color(0xFF2E8560).copy(alpha = 0.85f))
    drawFernFrond(w * 0.88f, h * 0.09f, -1f, w * 0.10f, h * 0.040f, fernSwayR * 0.8f, Color(0xFF3E9E72).copy(alpha = 0.78f))

    // Shadowed wine-crimson buds tucked directly into the upper fern roots
    drawRainforestBud(w * 0.236f, h * 0.134f, budBaseLen * 0.90f, -0.45f + fernSwayL * 0.008f, alpha = 0.78f)
    drawRainforestBud(w * 0.122f, h * 0.102f, budBaseLen * 0.78f, -0.62f + fernSwayL * 0.007f, alpha = 0.74f)
    drawRainforestBud(w * 0.764f, h * 0.134f, budBaseLen * 0.88f, PI.toFloat() + 0.45f + fernSwayR * 0.008f, alpha = 0.78f)
    drawRainforestBud(w * 0.878f, h * 0.094f, budBaseLen * 0.76f, PI.toFloat() + 0.62f + fernSwayR * 0.007f, alpha = 0.74f)

    // Delicate mossy rim highlights hugging the exact inner cliff contours
    val leftRim = Path().apply {
        moveTo(w * 0.375f, lipYAt(0.375f) - h * 0.005f)
        cubicTo(
            w * 0.355f, h * 0.36f,
            w * 0.365f, h * 0.50f,
            w * 0.335f, h * 0.64f
        )
    }
    drawPath(
        path = leftRim,
        color = Color(0xFF479B7D).copy(alpha = 0.32f),
        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
    )
    val rightRim = Path().apply {
        moveTo(w * 0.625f, lipYAt(0.625f) - h * 0.005f)
        cubicTo(
            w * 0.645f, h * 0.35f,
            w * 0.635f, h * 0.51f,
            w * 0.665f, h * 0.64f
        )
    }
    drawPath(
        path = rightRim,
        color = Color(0xFF479B7D).copy(alpha = 0.32f),
        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
    )

    // 5. Calm emerald-jade plunge basin at bottom
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                s.primaryColor.copy(alpha = 0.68f),
                s.secondaryColor.copy(alpha = 0.94f),
                s.deepBackground
            ),
            startY = poolTopY,
            endY = h
        ),
        topLeft = Offset(0f, poolTopY),
        size = Size(w, h - poolTopY)
    )

    // Soft foreground rocky riverbanks anchoring the left & right pool corners
    val leftBank = Path().apply {
        moveTo(0f, poolTopY - h * 0.01f)
        cubicTo(w * 0.14f, poolTopY + h * 0.01f, w * 0.23f, poolTopY + h * 0.05f, w * 0.26f, poolTopY + h * 0.08f)
        cubicTo(w * 0.16f, poolTopY + h * 0.10f, w * 0.06f, poolTopY + h * 0.09f, 0f, poolTopY + h * 0.11f)
        close()
    }
    drawPath(leftBank, Color(0xFF051412).copy(alpha = 0.88f))

    val rightBank = Path().apply {
        moveTo(w, poolTopY - h * 0.01f)
        cubicTo(w * 0.86f, poolTopY + h * 0.01f, w * 0.77f, poolTopY + h * 0.05f, w * 0.74f, poolTopY + h * 0.08f)
        cubicTo(w * 0.84f, poolTopY + h * 0.10f, w * 0.94f, poolTopY + h * 0.09f, w, poolTopY + h * 0.11f)
        close()
    }
    drawPath(rightBank, Color(0xFF051412).copy(alpha = 0.88f))

    // Lower bank ferns framing the left & right plunge-pool corners
    drawFernFrond(w * 0.02f, poolTopY + h * 0.02f, 1f, w * 0.11f, h * 0.048f, fernSwayL * 0.9f, Color(0xFF2A7D59).copy(alpha = 0.86f))
    drawFernFrond(w * 0.98f, poolTopY + h * 0.02f, -1f, w * 0.11f, h * 0.048f, fernSwayR * 0.9f, Color(0xFF2A7D59).copy(alpha = 0.86f))

    // Foreground painterly crimson buds rising subtly from both lower fern banks
    drawRainforestBud(w * 0.042f, poolTopY + h * 0.024f, budBaseLen * 1.15f, -0.52f + fernSwayL * 0.010f, alpha = 0.84f)
    drawRainforestBud(w * 0.082f, poolTopY + h * 0.046f, budBaseLen * 0.82f, -0.24f + fernSwayL * 0.008f, alpha = 0.76f)
    drawRainforestBud(w * 0.958f, poolTopY + h * 0.024f, budBaseLen * 1.12f, PI.toFloat() + 0.52f + fernSwayR * 0.010f, alpha = 0.84f)
    drawRainforestBud(w * 0.918f, poolTopY + h * 0.046f, budBaseLen * 0.80f, PI.toFloat() + 0.24f + fernSwayR * 0.008f, alpha = 0.76f)

    // 6. Expanding elliptical splash ripples radiating outward across the jade basin
    for (ring in 0..4) {
        val phase = wrap01(ring * 0.20 + t * 0.14)
        val rx = w * (0.09f + phase * 0.36f)
        val ry = h * (0.014f + phase * 0.065f)
        val alpha = (1f - phase).pow(1.3f) * (0.34f + spray * 0.22f)
        drawOval(
            color = s.highlightColor.copy(alpha = alpha.coerceIn(0f, 0.65f)),
            topLeft = Offset(w * 0.50f - rx, poolTopY + h * 0.03f + phase * h * 0.06f - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.8f + (1f - phase) * 1.4f)
        )
    }

    // Glistening wet dark boulders partly submerged around the plunge pool with white foam washing their bases
    class PoolBoulder(val cx: Float, val cy: Float, val rx: Float, val ry: Float)
    val boulders = listOf(
        PoolBoulder(0.22f, 0.815f, 0.052f, 0.030f),
        PoolBoulder(0.30f, 0.805f, 0.036f, 0.022f),
        PoolBoulder(0.71f, 0.810f, 0.044f, 0.025f),
        PoolBoulder(0.79f, 0.825f, 0.056f, 0.032f),
        PoolBoulder(0.14f, 0.865f, 0.048f, 0.026f)
    )
    for ((idx, b) in boulders.withIndex()) {
        val bx = w * b.cx
        val by = h * b.cy
        val brx = w * b.rx
        val bry = h * b.ry
        // Soft water foam ring hugging the wet boulder waterline
        val foamAlpha = (0.30f + 0.12f * sin(t * 0.9 + idx * 1.7).toFloat() + spray * 0.14f).coerceIn(0.16f, 0.56f)
        drawArc(
            color = s.highlightColor.copy(alpha = foamAlpha),
            startAngle = 8f,
            sweepAngle = 164f,
            useCenter = false,
            topLeft = Offset(bx - brx * 1.12f, by - bry * 0.45f),
            size = Size(brx * 2.24f, bry * 1.45f),
            style = Stroke(width = 2.6f, cap = StrokeCap.Round)
        )
        // Sculpted wet basalt boulder body
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1D443C), Color(0xFF0B211E), Color(0xFF04100E)),
                startY = by - bry,
                endY = by + bry
            ),
            topLeft = Offset(bx - brx, by - bry),
            size = Size(brx * 2f, bry * 2f)
        )
        // Glistening wet mist sheen along top crest of boulder
        drawArc(
            color = s.highlightColor.copy(alpha = 0.34f + spray * 0.12f),
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(bx - brx * 0.82f, by - bry * 0.86f),
            size = Size(brx * 1.64f, bry * 1.25f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
    }

    // 7. Billowing luminous mist clouds swirling & rising gently from the plunge pool
    for (m in 0..4) {
        val driftX = sin(t * (0.16 + m * 0.035) + m * 1.4).toFloat() * w * 0.09f
        val liftY = cos(t * (0.20 + m * 0.03) + m).toFloat() * h * 0.025f
        val mx = w * (0.32f + m * 0.09f) + driftX
        val my = poolTopY - h * 0.02f + liftY
        val mr = w.coerceAtMost(h) * (0.20f + (m % 2) * 0.07f + surge * 0.05f)
        drawGlowingOrb(
            center = Offset(mx, my),
            radius = mr,
            color = s.highlightColor,
            alpha = 0.20f + surge * 0.14f + spray * 0.08f
        )
    }

    // 8. Soft diagonal warm daylight shaft filtering down into the misty gorge
    val shaftShift = sin(t * 0.10).toFloat() * w * 0.018f
    val shaftAlpha = (0.11f + 0.03f * sin(t * 0.16).toFloat() + surge * 0.04f).coerceIn(0.06f, 0.20f)
    val sunShaft = Path().apply {
        moveTo(w * 0.24f + shaftShift, 0f)
        lineTo(w * 0.44f + shaftShift, 0f)
        lineTo(w * 0.72f + shaftShift, poolTopY + h * 0.05f)
        lineTo(w * 0.42f + shaftShift, poolTopY + h * 0.05f)
        close()
    }
    drawPath(
        path = sunShaft,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFF8DC).copy(alpha = shaftAlpha),
                Color(0xFFD9FFF0).copy(alpha = shaftAlpha * 0.65f),
                Color.Transparent
            ),
            startY = 0f,
            endY = poolTopY + h * 0.05f
        )
    )

    // 9. Fine rising mist droplets drifting softly upward around the plunge basin
    for (seed in seeds.drop(64).take(20)) {
        val rise = wrap01(seed.y + t * (0.045 + seed.speed * 0.040))
        val mx = w * (0.26f + seed.x * 0.48f) + sin(t * 0.4 + seed.phase).toFloat() * w * 0.03f
        val my = poolTopY + h * 0.02f - rise * h * 0.28f
        val fade = sin(rise * PI.toFloat()).coerceIn(0f, 1f)
        drawCircle(
            color = s.highlightColor.copy(alpha = fade * (0.32f + spray * 0.26f)),
            radius = 1.8f + seed.size * 2.8f,
            center = Offset(mx, my)
        )
    }
}

// 7. SOFT NOISE: Sculptural diagonal champagne silk-mesh veil, frosted pearlescent sphere & warm bokeh
private fun DrawScope.drawSoftNoiseVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val minDim = w.coerceAtMost(h)
    val breath = d.overallBreath * 0.12f + d.lowSurge * 0.08f

    // Warm luminous sand-velvet & rose-champagne ambient light field
    drawGlowingOrb(
        center = Offset(w * (0.28f + 0.08f * sin(t * 0.08).toFloat()), h * (0.30f + 0.06f * cos(t * 0.07).toFloat())),
        radius = w.coerceAtLeast(h) * (0.64f + breath),
        color = s.primaryColor,
        alpha = 0.62f + d.lowEnergy * 0.12f
    )
    drawGlowingOrb(
        center = Offset(w * (0.74f + 0.08f * cos(t * 0.09).toFloat()), h * (0.70f + 0.06f * sin(t * 0.08).toFloat())),
        radius = w.coerceAtLeast(h) * (0.58f + breath * 0.8f),
        color = s.accentColor,
        alpha = 0.36f + d.highTransient * 0.10f
    )

    // Back 7 flowing diagonal silk-mesh filaments drifting behind the frosted pearl orb
    val strandCount = 14
    val steps = 40
    fun drawSilkBand(startIdx: Int, endIdx: Int) {
        for (i in startIdx until endIdx) {
            val norm = (i.toFloat() / (strandCount - 1)) * 2f - 1f // -1..1 across ribbon width
            val strandPath = Path()
            val twistPhase = (t * 0.22 + i * 0.19).toFloat()
            for (k in 0..steps) {
                val u = k.toFloat() / steps // 0..1 from lower-left to upper-right
                val x = w * (-0.06f + u * 1.12f)
                // Graceful sweeping S-curve rising diagonally across the canvas
                val spineY = h * (0.78f - u * 0.56f) +
                    sin(u * PI.toFloat() * 1.6f + t.toFloat() * 0.18f) * h * 0.085f
                // Silk ribbon fans out and twists gently along its length
                val ribbonSpread = h * (0.14f + 0.07f * sin(u * PI.toFloat() * 1.3f + twistPhase * 0.55f) + breath * 0.08f)
                val braid = sin(u * PI.toFloat() * 2.2f + twistPhase) * norm * ribbonSpread * 0.45f
                val y = spineY + norm * ribbonSpread + braid
                if (k == 0) strandPath.moveTo(x, y) else strandPath.lineTo(x, y)
            }
            val centerFocus = (1f - kotlin.math.abs(norm) * 0.55f).coerceIn(0.35f, 1f)
            val strokeAlpha = ((0.16f + centerFocus * 0.22f + d.overallBreath * 0.10f)).coerceIn(0.08f, 0.52f)
            val strandColor = if (i % 3 == 0) Color.White else if (i % 2 == 0) s.highlightColor else s.accentColor
            drawPath(
                path = strandPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        strandColor.copy(alpha = strokeAlpha * 0.65f),
                        strandColor.copy(alpha = strokeAlpha),
                        strandColor.copy(alpha = strokeAlpha * 0.65f),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = w
                ),
                style = Stroke(width = 1.4f + centerFocus * 2.2f, cap = StrokeCap.Round)
            )
        }
    }

    drawSilkBand(0, 7)

    // Tactile 3D frosted pearlescent orb suspended gently within the silk veil
    val orbScale = 1f + 0.045f * sin(t * 0.18).toFloat() + breath * 0.55f
    val orbCenter = Offset(
        w * (0.50f + 0.024f * sin(t * 0.08).toFloat()),
        h * (0.47f + 0.020f * cos(t * 0.07).toFloat())
    )
    val orbR = minDim * 0.19f * orbScale

    // Outer warm champagne aura
    drawGlowingOrb(
        center = orbCenter,
        radius = orbR * 2.15f,
        color = s.highlightColor,
        alpha = 0.34f + d.overallBreath * 0.14f
    )
    // Frosted 3D pearl body
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFBF6).copy(alpha = 0.88f),
                s.highlightColor.copy(alpha = 0.68f),
                s.accentColor.copy(alpha = 0.42f),
                s.primaryColor.copy(alpha = 0.24f)
            ),
            center = Offset(orbCenter.x - orbR * 0.28f, orbCenter.y - orbR * 0.28f),
            radius = orbR * 1.25f
        ),
        radius = orbR,
        center = orbCenter
    )
    // Delicate specular frosted-glass rim highlight
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.65f),
                s.highlightColor.copy(alpha = 0.22f),
                Color.Transparent
            ),
            start = Offset(orbCenter.x - orbR, orbCenter.y - orbR),
            end = Offset(orbCenter.x + orbR, orbCenter.y + orbR)
        ),
        radius = orbR,
        center = orbCenter,
        style = Stroke(width = 2.4f)
    )

    // Front 7 gossamer silk filaments gliding softly in front of the frosted pearl
    drawSilkBand(7, strandCount)

    // Warm floating champagne bokeh pearls drifting along the diagonal breeze
    for (seed in seeds.take(30)) {
        val u = wrap01(seed.x + t * (0.008 + seed.speed * 0.009))
        val bx = u * w
        val by = h * (0.14f + seed.y * 0.72f) + sin(t * 0.22 + seed.phase).toFloat() * h * 0.022f
        val glow = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * 0.34 + seed.phase).toFloat())
        val r = 2.2f + seed.size * 4.2f
        drawGlowingOrb(
            center = Offset(bx, by),
            radius = r * 2.8f,
            color = s.highlightColor,
            alpha = glow * 0.22f
        )
        drawCircle(
            color = Color.White.copy(alpha = glow * 0.46f),
            radius = r * 0.7f,
            center = Offset(bx, by)
        )
    }
}

// 8. CITY NIGHT (Subtle Cyberpunk): Moody neon skyline, serene bokeh & smoothly gliding avenue trails
private fun DrawScope.drawCityNightVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val trafficSwell = d.lowSurge
    val glassShimmer = d.highTransient
    val cyanMist = s.accentColor
    val roseBokeh = s.highlightColor

    drawGlowingOrb(
        center = Offset(w * (0.28f + 0.08f * sin(t * 0.09).toFloat()), h * 0.56f),
        radius = w.coerceAtLeast(h) * (0.56f + d.lowEnergy * 0.12f),
        color = cyanMist,
        alpha = 0.24f + trafficSwell * 0.14f
    )
    drawGlowingOrb(
        center = Offset(w * (0.76f + 0.07f * cos(t * 0.11).toFloat()), h * 0.46f),
        radius = w.coerceAtLeast(h) * (0.50f + d.overallBreath * 0.10f),
        color = roseBokeh,
        alpha = 0.19f + glassShimmer * 0.12f
    )
    drawGlowingOrb(
        center = Offset(w * 0.50f, h * 0.78f),
        radius = w.coerceAtLeast(h) * (0.48f + trafficSwell * 0.10f),
        color = s.primaryColor,
        alpha = 0.36f + d.lowEnergy * 0.10f
    )

    val skylineBaseY = h * 0.92f
    val warmWindow = Color(0xFFFFD8A8)
    val crimsonBeacon = Color(0xFFFF2A3C)
    val crimsonNeon = Color(0xFFE5243B)

    // Distant hazy background skyline layer for metropolitan depth
    val bgTowers = listOf(
        Triple(0.06f, 0.08f, 0.44f),
        Triple(0.19f, 0.09f, 0.56f),
        Triple(0.32f, 0.08f, 0.49f),
        Triple(0.47f, 0.10f, 0.60f),
        Triple(0.60f, 0.08f, 0.47f),
        Triple(0.73f, 0.09f, 0.58f),
        Triple(0.86f, 0.09f, 0.43f)
    )
    for ((bgIdx, spec) in bgTowers.withIndex()) {
        val (xFrac, wFrac, hFrac) = spec
        val bx = w * xFrac
        val bw = w * wFrac
        val bh = h * hFrac
        val bTop = skylineBaseY - bh

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    s.primaryColor.copy(alpha = 0.28f),
                    s.deepBackground.copy(alpha = 0.55f)
                ),
                startY = bTop,
                endY = h
            ),
            topLeft = Offset(bx, bTop),
            size = Size(bw, h - bTop)
        )
        // Stepped upper crown on alternate distant supertalls
        if (bgIdx % 2 == 1) {
            val crownW = bw * 0.56f
            val crownH = bh * 0.10f
            drawRect(
                color = s.primaryColor.copy(alpha = 0.24f),
                topLeft = Offset(bx + (bw - crownW) * 0.5f, bTop - crownH),
                size = Size(crownW, crownH)
            )
            // Slender distant spire & slow blinking crimson aviation beacon
            val spireX = bx + bw * 0.5f
            val spireTop = bTop - crownH - bh * 0.11f
            drawLine(
                color = cyanMist.copy(alpha = 0.22f),
                start = Offset(spireX, bTop - crownH),
                end = Offset(spireX, spireTop),
                strokeWidth = 1.4f
            )
            val beaconPulse = 0.22f + 0.78f * (0.5f + 0.5f * sin(t * 0.95 + bgIdx * 2.1).toFloat())
            drawGlowingOrb(
                center = Offset(spireX, spireTop),
                radius = 9f,
                color = crimsonBeacon,
                alpha = 0.34f * beaconPulse
            )
            drawCircle(
                color = crimsonBeacon.copy(alpha = 0.88f * beaconPulse),
                radius = 2.6f,
                center = Offset(spireX, spireTop)
            )
        }
        // Subtle distant lit floor bands
        for (r in 1..4) {
            val wy = bTop + bh * (0.14f * r)
            if ((bgIdx * 7 + r * 3) % 3 != 0) {
                drawLine(
                    color = cyanMist.copy(alpha = 0.10f + glassShimmer * 0.05f),
                    start = Offset(bx + bw * 0.18f, wy),
                    end = Offset(bx + bw * 0.82f, wy),
                    strokeWidth = 1.4f
                )
            }
        }
    }

    // Main detailed architectural foreground skyline
    // Fields: xFrac, wFrac, hFrac, roofStyle (0=stepped, 1=angled, 2=spire, 3=penthouse)
    class TowerSpec(val x: Float, val w: Float, val h: Float, val style: Int)
    val towerSpecs = listOf(
        TowerSpec(0.02f, 0.082f, 0.35f, 3),
        TowerSpec(0.105f, 0.068f, 0.48f, 2),
        TowerSpec(0.175f, 0.095f, 0.31f, 0),
        TowerSpec(0.275f, 0.062f, 0.54f, 1),
        TowerSpec(0.345f, 0.088f, 0.40f, 0),
        TowerSpec(0.440f, 0.072f, 0.50f, 2),
        TowerSpec(0.520f, 0.092f, 0.34f, 3),
        TowerSpec(0.620f, 0.066f, 0.57f, 1),
        TowerSpec(0.695f, 0.082f, 0.42f, 0),
        TowerSpec(0.785f, 0.092f, 0.46f, 2),
        TowerSpec(0.885f, 0.095f, 0.33f, 3)
    )

    for ((idx, spec) in towerSpecs.withIndex()) {
        val tx = w * spec.x
        val tw = w * spec.w
        val th = h * spec.h
        val topY = skylineBaseY - th
        val edgeColor = if (idx % 2 == 0) cyanMist else roseBokeh
        val secondaryTint = if (idx % 2 == 0) roseBokeh else cyanMist
        val edgeAlpha = (0.18f + 0.08f * sin(t * 0.22 + idx).toFloat() + trafficSwell * 0.14f).coerceIn(0.10f, 0.48f)
        val sideW = tw * 0.22f

        // Main tower silhouette (chamfered/angled roof vs flat/stepped)
        if (spec.style == 1) {
            val slant = th * 0.09f
            val angledPath = Path().apply {
                moveTo(tx, topY + slant)
                lineTo(tx + tw, topY)
                lineTo(tx + tw, h)
                lineTo(tx, h)
                close()
            }
            drawPath(
                path = angledPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        s.secondaryColor.copy(alpha = 0.72f),
                        s.deepBackground.copy(alpha = 0.96f)
                    ),
                    startY = topY,
                    endY = h
                )
            )
            // Subtle darker 3D side facet following the exact slanted roofline
            val angledSidePath = Path().apply {
                moveTo(tx + tw - sideW, topY + slant * 0.22f)
                lineTo(tx + tw, topY)
                lineTo(tx + tw, h)
                lineTo(tx + tw - sideW, h)
                close()
            }
            drawPath(angledSidePath, Color(0xFF040610).copy(alpha = 0.42f))
            // Illuminated angled roofline trim
            drawLine(
                color = edgeColor.copy(alpha = (edgeAlpha * 1.25f).coerceAtMost(0.60f)),
                start = Offset(tx + 1f, topY + slant),
                end = Offset(tx + tw - 1f, topY),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        s.secondaryColor.copy(alpha = 0.72f),
                        s.deepBackground.copy(alpha = 0.96f)
                    ),
                    startY = topY,
                    endY = h
                ),
                topLeft = Offset(tx, topY),
                size = Size(tw, h - topY)
            )
            // Subtle darker 3D side facet on right 22% of building for architectural depth
            drawRect(
                color = Color(0xFF040610).copy(alpha = 0.42f),
                topLeft = Offset(tx + tw - sideW, topY),
                size = Size(sideW, h - topY)
            )
            // Crisp horizontal crown rim highlight
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(edgeColor.copy(alpha = edgeAlpha * 1.1f), Color.Transparent),
                    startX = tx,
                    endX = tx + tw
                ),
                start = Offset(tx, topY + 1f),
                end = Offset(tx + tw, topY + 1f),
                strokeWidth = 1.8f
            )
        }

        // Rooftop architectural details per style
        when (spec.style) {
            0 -> {
                // Stepped setback crown with horizontal neon cornice (crimson accent on center mid-rise)
                val tierW = tw * 0.64f
                val tierH = th * 0.085f
                val tierX = tx + (tw - tierW) * 0.42f
                val tierTop = topY - tierH
                drawRect(
                    color = s.secondaryColor.copy(alpha = 0.76f),
                    topLeft = Offset(tierX, tierTop),
                    size = Size(tierW, tierH)
                )
                val corniceColor = if (idx == 4) crimsonNeon else edgeColor
                val corniceAlpha = if (idx == 4) {
                    (0.62f + 0.16f * sin(t * 0.45).toFloat() + trafficSwell * 0.14f).coerceIn(0.45f, 0.90f)
                } else {
                    (edgeAlpha * 1.15f).coerceAtMost(0.55f)
                }
                if (idx == 4) {
                    drawGlowingOrb(
                        center = Offset(tierX + tierW * 0.5f, tierTop + 1f),
                        radius = tierW * 0.62f,
                        color = crimsonNeon,
                        alpha = 0.18f * corniceAlpha
                    )
                }
                drawLine(
                    color = corniceColor.copy(alpha = corniceAlpha),
                    start = Offset(tierX, tierTop + 1f),
                    end = Offset(tierX + tierW, tierTop + 1f),
                    strokeWidth = if (idx == 4) 2.6f else 2.0f,
                    cap = StrokeCap.Round
                )
            }
            2 -> {
                // Two-tier spire crown with tall antenna mast & blinking crimson aviation beacon
                val crownW = tw * 0.54f
                val crownH = th * 0.075f
                val crownX = tx + (tw - crownW) * 0.5f
                val crownTop = topY - crownH
                drawRect(
                    color = s.secondaryColor.copy(alpha = 0.78f),
                    topLeft = Offset(crownX, crownTop),
                    size = Size(crownW, crownH)
                )
                val spireX = tx + tw * 0.5f
                val spireTop = crownTop - th * 0.14f
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(edgeColor.copy(alpha = 0.52f), s.secondaryColor.copy(alpha = 0.85f)),
                        startY = spireTop,
                        endY = crownTop
                    ),
                    start = Offset(spireX, crownTop),
                    end = Offset(spireX, spireTop),
                    strokeWidth = 1.8f,
                    cap = StrokeCap.Round
                )
                val beacon = 0.22f + 0.78f * (0.5f + 0.5f * sin(t * 1.25 + idx * 1.9).toFloat())
                drawGlowingOrb(
                    center = Offset(spireX, spireTop),
                    radius = 12f,
                    color = crimsonBeacon,
                    alpha = 0.48f * beacon
                )
                drawCircle(
                    color = crimsonBeacon.copy(alpha = 0.94f * beacon),
                    radius = 3.0f,
                    center = Offset(spireX, spireTop)
                )
                drawCircle(
                    color = Color(0xFFFFD6DA).copy(alpha = 0.85f * beacon),
                    radius = 1.3f,
                    center = Offset(spireX, spireTop)
                )
            }
            3 -> {
                // Rooftop mechanical penthouse & antenna fin with subtle crimson warning beacon
                val boxW = tw * 0.42f
                val boxH = th * 0.055f
                drawRect(
                    color = s.deepBackground.copy(alpha = 0.88f),
                    topLeft = Offset(tx + tw * 0.18f, topY - boxH),
                    size = Size(boxW, boxH)
                )
                val antX = tx + tw * 0.74f
                val antTop = topY - th * 0.09f
                drawLine(
                    color = edgeColor.copy(alpha = 0.30f),
                    start = Offset(antX, topY),
                    end = Offset(antX, antTop),
                    strokeWidth = 1.3f
                )
                val antBeacon = 0.28f + 0.72f * (0.5f + 0.5f * sin(t * 1.05 + idx * 2.4).toFloat())
                drawGlowingOrb(
                    center = Offset(antX, antTop),
                    radius = 7.5f,
                    color = crimsonBeacon,
                    alpha = 0.36f * antBeacon
                )
                drawCircle(
                    color = crimsonBeacon.copy(alpha = 0.86f * antBeacon),
                    radius = 2.0f,
                    center = Offset(antX, antTop)
                )
            }
        }

        // Subtle vertical glass curtain-wall mullions on the lit front face
        val frontW = tw - sideW
        for (m in 1..2) {
            val mx = tx + frontW * (m / 3f)
            drawLine(
                color = Color.White.copy(alpha = 0.045f),
                start = Offset(mx, topY + th * 0.08f),
                end = Offset(mx, skylineBaseY),
                strokeWidth = 1f
            )
        }

        // Luminous edge catch-light running down the left corner
        val leftRimStart = if (spec.style == 1) topY + th * 0.09f else topY
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(edgeColor.copy(alpha = edgeAlpha), Color.Transparent),
                startY = leftRimStart,
                endY = topY + th * 0.74f
            ),
            start = Offset(tx + 1.4f, leftRimStart),
            end = Offset(tx + 1.4f, topY + th * 0.74f),
            strokeWidth = 2.0f
        )

        // Occasional sleek vertical Cyberpunk neon accent strip on select mid-rise facades
        // Tower 6 carries a subtle crimson neon accent alongside cyan/rose strips on 2 & 9
        if (idx == 2 || idx == 6 || idx == 9) {
            val stripX = tx + frontW - 3.5f
            val stripTop = topY + th * 0.14f
            val stripBot = topY + th * 0.46f
            val stripColor = if (idx == 6) crimsonNeon else secondaryTint
            val stripAlpha = if (idx == 6) {
                (0.54f + 0.16f * sin(t * 0.35 + idx).toFloat() + trafficSwell * 0.16f).coerceIn(0.36f, 0.84f)
            } else {
                (0.34f + 0.14f * sin(t * 0.35 + idx).toFloat() + trafficSwell * 0.16f).coerceIn(0.20f, 0.65f)
            }
            if (idx == 6) {
                drawLine(
                    color = crimsonNeon.copy(alpha = stripAlpha * 0.28f),
                    start = Offset(stripX, stripTop),
                    end = Offset(stripX, stripBot),
                    strokeWidth = 8.5f,
                    cap = StrokeCap.Round
                )
            }
            drawLine(
                color = stripColor.copy(alpha = stripAlpha),
                start = Offset(stripX, stripTop),
                end = Offset(stripX, stripBot),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        }

        // Deterministic sparse architectural window grid (cool cyan, warm amber, subtle rose, rare crimson neon)
        val windowStartY = if (spec.style == 1) topY + th * 0.13f else topY + th * 0.07f
        val usableH = (skylineBaseY - h * 0.04f) - windowStartY
        val rows = (th / (h * 0.036f)).toInt().coerceIn(5, 13)
        val cols = if (spec.w > 0.08f) 4 else 3
        val padX = frontW * 0.12f
        val cellW = (frontW - padX * 2f) / cols
        val winW = (cellW * 0.64f).coerceAtLeast(2.5f)
        val winH = 2.6f

        for (r in 0 until rows) {
            val wy = windowStartY + (r.toFloat() / rows) * usableH
            // Occasional full-floor glowing observation deck / mechanical sky-lobby band
            val isSkyLobby = (r == rows / 3 && idx % 3 == 1)
            if (isSkyLobby) {
                val lobbyAlpha = (0.28f + glassShimmer * 0.14f).coerceAtMost(0.50f)
                drawLine(
                    color = edgeColor.copy(alpha = lobbyAlpha),
                    start = Offset(tx + padX, wy),
                    end = Offset(tx + frontW - padX, wy),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round
                )
                continue
            }

            for (c in 0 until cols) {
                val hash = (idx * 37 + r * 19 + c * 11) and 0x7FFFFFFF
                // Leave ~55% of offices dark so the skyline feels genuinely nocturnal & calm
                if (hash % 10 > 4) continue

                val wx = tx + padX + c * cellW + (cellW - winW) * 0.5f
                val winColor = when {
                    hash % 13 == 0 -> crimsonNeon
                    hash % 7 == 0 || hash % 7 == 1 -> warmWindow
                    hash % 7 == 2 -> secondaryTint
                    else -> edgeColor
                }
                val gentleBreath = 0.55f + 0.45f * (0.5f + 0.5f * sin(t * 0.24 + (hash % 17)).toFloat())
                val alpha = ((0.16f + (hash % 5) * 0.055f) * gentleBreath + glassShimmer * 0.08f).coerceIn(0.08f, 0.58f)

                drawRect(
                    color = winColor.copy(alpha = alpha),
                    topLeft = Offset(wx, wy),
                    size = Size(winW, winH)
                )
            }
        }
    }

    // Soft floating neon cyan & dusty-rose bokeh
    for ((idx, seed) in seeds.take(24).withIndex()) {
        val bx = w * (0.06f + seed.x * 0.88f) + sin(t * (0.12 + seed.speed * 0.07) + seed.phase).toFloat() * w * 0.02f
        val by = h * (0.20f + seed.y * 0.60f) + cos(t * (0.10 + seed.speed * 0.06) + seed.phase).toFloat() * h * 0.016f
        val pulse = 0.40f + 0.60f * (0.5f + 0.5f * sin(t * (0.26 + seed.speed * 0.14) + seed.phase).toFloat())
        val bokehColor = if (idx % 3 == 0) roseBokeh else cyanMist
        val radius = (11f + seed.size * 24f) * (1f + d.overallBreath * 0.14f)
        drawGlowingOrb(
            center = Offset(bx, by),
            radius = radius,
            color = bokehColor,
            alpha = (0.12f + pulse * 0.18f + glassShimmer * 0.12f).coerceAtMost(0.45f)
        )
    }

    // Unhurried gliding distant avenue traffic light trails (~9-16s transit)
    for ((idx, seed) in seeds.drop(24).take(14).withIndex()) {
        val goingRight = idx % 2 == 0
        val speed = 0.052 + seed.speed * 0.052
        val raw = if (goingRight) {
            wrap01(seed.x + t * speed) * 1.32f - 0.16f
        } else {
            wrap01(seed.x - t * speed) * 1.32f - 0.16f
        }
        val x = raw * w
        val y = h * (0.71f + seed.y * 0.21f)
        val trailLen = (52f + seed.size * 114f) * (1f + trafficSwell * 0.32f)
        val fade = sin(raw.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
        val trailColor = if (goingRight) cyanMist else roseBokeh
        val intensity = (0.58f + trafficSwell * 0.42f).coerceAtMost(1f)

        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    trailColor.copy(alpha = fade * 0.54f * intensity),
                    Color.White.copy(alpha = fade * 0.34f * intensity),
                    Color.Transparent
                ),
                startX = x,
                endX = x + trailLen
            ),
            start = Offset(x, y),
            end = Offset(x + trailLen, y),
            strokeWidth = 2.4f + seed.size * 2.2f + trafficSwell * 1.4f,
            cap = StrokeCap.Round
        )
    }
}

// 9. DARK NOISE: Velvety obsidian-plum cosmic eclipse, rotating corona & tilted nebula orbital filaments
private fun DrawScope.drawDarkNoiseVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val minDim = w.coerceAtMost(h)
    val deepBreath = d.lowEnergy * 0.14f + d.lowSurge * 0.10f
    val center = Offset(
        w * (0.50f + 0.025f * sin(t * 0.06).toFloat()),
        h * (0.49f + 0.020f * cos(t * 0.05).toFloat())
    )

    // Deep brooding plum-amethyst ambient nebula backdrops
    drawGlowingOrb(
        center = Offset(w * (0.32f + 0.09f * sin(t * 0.07).toFloat()), h * (0.38f + 0.06f * cos(t * 0.06).toFloat())),
        radius = w.coerceAtLeast(h) * (0.58f + deepBreath),
        color = s.primaryColor,
        alpha = 0.56f + d.lowEnergy * 0.14f
    )
    drawGlowingOrb(
        center = Offset(w * (0.70f + 0.08f * cos(t * 0.08).toFloat()), h * (0.64f + 0.05f * sin(t * 0.07).toFloat())),
        radius = w.coerceAtLeast(h) * (0.50f + d.lowSurge * 0.12f),
        color = s.accentColor,
        alpha = 0.28f + d.lowSurge * 0.14f
    )

    // Back half of tilted elliptical nebula light filaments sweeping around the obsidian eclipse
    val coreR = minDim * (0.19f + deepBreath * 0.08f)
    val arcCount = 10
    for (i in 0 until arcCount) {
        val frac = i.toFloat() / (arcCount - 1)
        val rx = minDim * (0.28f + frac * 0.44f) * (1f + deepBreath * 0.14f)
        val ry = rx * (0.28f + 0.10f * sin(t * 0.09 + i * 0.7).toFloat())
        val tiltRad = -0.34f + (i - 4.5f) * 0.055f + sin(t * 0.07 + i * 0.5).toFloat() * 0.04f
        val cosT = cos(tiltRad)
        val sinT = sin(tiltRad)
        val spin = (t * (0.085 - frac * 0.030) * (if (i % 2 == 0) 1.0 else -1.0) + i * 1.15).toFloat()
        val span = PI.toFloat() * (1.15f + (i % 3) * 0.18f)

        val arcPath = Path()
        val steps = 36
        for (k in 0..steps) {
            val a = spin + (k.toFloat() / steps) * span
            val lx = cos(a) * rx
            val ly = sin(a) * ry
            val px = center.x + lx * cosT - ly * sinT
            val py = center.y + lx * sinT + ly * cosT
            if (k == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
        }
        val filamentColor = if (i % 3 == 0) s.highlightColor else s.accentColor
        val alpha = ((0.30f - frac * 0.15f) + d.lowSurge * 0.14f).coerceIn(0.08f, 0.52f)
        drawPath(
            path = arcPath,
            color = filamentColor.copy(alpha = alpha),
            style = Stroke(width = 1.6f + (1f - frac) * 2.2f, cap = StrokeCap.Round)
        )
    }

    // Luminous amethyst-orchid eclipse corona halo radiating from behind the dark obsidian sphere
    drawGlowingOrb(
        center = center,
        radius = coreR * 2.35f,
        color = s.accentColor,
        alpha = 0.44f + d.lowSurge * 0.18f
    )
    drawGlowingOrb(
        center = Offset(
            center.x + cos(t * 0.16).toFloat() * coreR * 0.22f,
            center.y + sin(t * 0.16).toFloat() * coreR * 0.22f
        ),
        radius = coreR * 1.48f,
        color = s.highlightColor,
        alpha = 0.42f + d.overallBreath * 0.16f
    )

    // Velvety matte obsidian central eclipse sphere
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF07040B),
                Color(0xFF0E0716),
                Color(0xFF1D0E29)
            ),
            center = Offset(center.x - coreR * 0.18f, center.y - coreR * 0.18f),
            radius = coreR * 1.15f
        ),
        radius = coreR,
        center = center
    )

    // Crisp slowly rotating eclipse corona rim highlights
    val coronaAngleDeg = ((t * 14.0) % 360.0).toFloat()
    drawArc(
        color = s.highlightColor.copy(alpha = (0.72f + d.lowSurge * 0.22f).coerceAtMost(0.95f)),
        startAngle = coronaAngleDeg,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(center.x - coreR, center.y - coreR),
        size = Size(coreR * 2f, coreR * 2f),
        style = Stroke(width = 3.2f + d.lowSurge * 1.4f, cap = StrokeCap.Round)
    )
    drawArc(
        color = s.accentColor.copy(alpha = 0.46f + d.overallBreath * 0.14f),
        startAngle = coronaAngleDeg + 170f,
        sweepAngle = 82f,
        useCenter = false,
        topLeft = Offset(center.x - coreR * 1.03f, center.y - coreR * 1.03f),
        size = Size(coreR * 2.06f, coreR * 2.06f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
    )

    // 44 slowly orbiting lavender-pearl cosmic dust motes drifting around the eclipse
    for (seed in seeds.take(44)) {
        val orbitR = minDim * (0.24f + seed.y * 0.48f)
        val angle = (seed.phase + t * (0.045 + seed.speed * 0.045) * (if (seed.x > 0.5f) 1.0 else -1.0)).toFloat()
        val tilt = -0.32f
        val lx = cos(angle) * orbitR * 1.35f
        val ly = sin(angle) * orbitR * 0.58f
        val px = center.x + lx * cos(tilt) - ly * sin(tilt)
        val py = center.y + lx * sin(tilt) + ly * cos(tilt)
        val twinkle = 0.30f + 0.70f * (0.5f + 0.5f * sin(t * 0.42 + seed.phase).toFloat())
        drawCircle(
            color = s.highlightColor.copy(alpha = twinkle * (0.36f + d.lowSurge * 0.16f)),
            radius = 1.5f + seed.size * 2.2f,
            center = Offset(px, py)
        )
    }
}

// 10. WINTER WIND: Crisp sunlit alpine winter day, snow-bright mountain ranges, spindrift & drifting snow
private fun DrawScope.drawWinterWindVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val gust = d.lowSurge
    val frostGlint = d.highTransient

    // Crisp bright daytime alpine winter sky gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF3E7EC2),
                Color(0xFF79B7E4),
                Color(0xFFC4E4F8),
                Color(0xFFE7F5FF)
            ),
            startY = 0f,
            endY = h * 0.68f
        ),
        topLeft = Offset.Zero,
        size = Size(w, h)
    )

    // Soft pale winter sun & frosty daylight halo
    val sunCenter = Offset(
        w * (0.26f + 0.03f * sin(t * 0.06).toFloat()),
        h * 0.19f
    )
    drawGlowingOrb(
        center = sunCenter,
        radius = w.coerceAtLeast(h) * (0.40f + gust * 0.08f),
        color = Color(0xFFFFFDF7),
        alpha = 0.42f + frostGlint * 0.10f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.94f),
                Color(0xFFFFF8E8).copy(alpha = 0.62f),
                Color.Transparent
            ),
            center = sunCenter,
            radius = w.coerceAtMost(h) * 0.095f
        ),
        radius = w.coerceAtMost(h) * 0.095f,
        center = sunCenter
    )

    // Slow high-altitude winter cirrus cloud wisps
    for (c in 0..3) {
        val cx = wrap01(c * 0.28 + t * (0.008 + c * 0.002)) * w * 1.26f - w * 0.13f
        val cy = h * (0.14f + (c % 2) * 0.11f)
        val rx = w * (0.13f + (c % 2) * 0.05f)
        val ry = h * 0.028f
        drawOval(
            color = Color.White.copy(alpha = 0.24f + frostGlint * 0.06f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f)
        )
    }

    // Layer 1: Distant sunlit glacier mountain range bathed in crisp winter haze
    val farRange = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.56f)
        lineTo(w * 0.14f, h * 0.40f)
        lineTo(w * 0.27f, h * 0.50f)
        lineTo(w * 0.43f, h * 0.33f)
        lineTo(w * 0.58f, h * 0.47f)
        lineTo(w * 0.74f, h * 0.36f)
        lineTo(w * 0.89f, h * 0.48f)
        lineTo(w, h * 0.42f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = farRange,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFAED4EE),
                Color(0xFF7CAED4),
                Color(0xFF5A8BB6)
            ),
            startY = h * 0.33f,
            endY = h
        )
    )

    // Drifting sunlit high-altitude glacial mist wisps gliding slowly across the distant valley
    for (m in 0..3) {
        val mx = wrap01(m * 0.27 + t * (0.016 + m * 0.004)) * w * 1.24f - w * 0.12f
        val my = h * (0.50f + (m % 2) * 0.05f) + sin(t * 0.18 + m).toFloat() * h * 0.014f
        drawGlowingOrb(
            center = Offset(mx, my),
            radius = w * (0.20f + gust * 0.04f),
            color = Color.White,
            alpha = 0.24f + gust * 0.10f
        )
    }

    // Layer 2: Mid-ground bold sunlit snow-covered alpine peaks
    val midPeaks = listOf(
        Triple(0.18f, 0.43f, 0.29f),
        Triple(0.54f, 0.38f, 0.35f),
        Triple(0.84f, 0.45f, 0.31f)
    )
    for ((peakXFrac, peakYFrac, halfWidthFrac) in midPeaks) {
        val px = w * peakXFrac
        val py = h * peakYFrac
        val hw = w * halfWidthFrac
        val baseY = h * 0.94f

        // Shaded alpine blue-slate leeward mountain mass
        val mountainPath = Path().apply {
            moveTo(px, py)
            lineTo(px + hw, baseY)
            lineTo(px - hw, baseY)
            close()
        }
        drawPath(
            path = mountainPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF6B9CC4),
                    Color(0xFF426F99),
                    Color(0xFF284D72)
                ),
                startY = py,
                endY = baseY
            )
        )

        // Bright sunlit snowface gleaming on the sun-facing left flank
        val sunlitSnow = Path().apply {
            moveTo(px, py)
            lineTo(px - hw * 0.92f, baseY * 0.92f)
            lineTo(px - hw * 0.22f, py + (baseY - py) * 0.62f)
            lineTo(px + hw * 0.05f, py + (baseY - py) * 0.50f)
            lineTo(px + hw * 0.14f, py + (baseY - py) * 0.30f)
            close()
        }
        drawPath(
            path = sunlitSnow,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.90f + frostGlint * 0.08f).coerceAtMost(0.98f)),
                    Color(0xFFE3F3FF).copy(alpha = 0.72f),
                    Color(0xFFB5D8F2).copy(alpha = 0.22f)
                ),
                startY = py,
                endY = baseY * 0.92f
            )
        )
    }

    // Layer 3: Grounded cool blue-slate foreground snowy ridge for rich daylight depth & HUD legibility
    val nearRidge = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.72f)
        lineTo(w * 0.24f, h * 0.64f)
        lineTo(w * 0.48f, h * 0.76f)
        lineTo(w * 0.72f, h * 0.66f)
        lineTo(w, h * 0.75f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = nearRidge,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF3E6C96),
                Color(0xFF25486B),
                Color(0xFF173350)
            ),
            startY = h * 0.64f,
            endY = h
        )
    )
    // Crisp sunlit snow rim catching daylight along the near ridge crest
    val ridgeRim = Path().apply {
        moveTo(0f, h * 0.72f)
        lineTo(w * 0.24f, h * 0.64f)
        lineTo(w * 0.48f, h * 0.76f)
        lineTo(w * 0.72f, h * 0.66f)
        lineTo(w, h * 0.75f)
    }
    drawPath(
        path = ridgeRim,
        color = Color.White.copy(alpha = 0.48f + frostGlint * 0.14f),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
    )

    // Wind-blown spindrift & alpine snowdrift streaks sweeping smoothly across the foreground ridge
    for (seed in seeds.drop(62).take(14)) {
        val raw = wrap01(seed.x + t * (0.075 + seed.speed * 0.065)) * 1.30f - 0.15f
        val sx = raw * w
        val sy = h * (0.62f + seed.y * 0.30f) + sin(t * 0.55 + seed.phase).toFloat() * h * 0.014f
        val streakLen = w * (0.10f + seed.size * 0.14f) * (1f + gust * 0.25f)
        val fade = sin(raw.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
        val alpha = (fade * (0.28f + gust * 0.18f + frostGlint * 0.10f)).coerceIn(0f, 0.58f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = alpha),
                    s.accentColor.copy(alpha = alpha * 0.70f),
                    Color.Transparent
                ),
                startX = sx,
                endX = sx + streakLen
            ),
            start = Offset(sx, sy),
            end = Offset(sx + streakLen, sy - h * 0.012f),
            strokeWidth = 2.6f + seed.size * 3.0f,
            cap = StrokeCap.Round
        )
    }

    // Unhurried drifting daytime alpine snowfall
    for (seed in seeds.take(62)) {
        val xNorm = wrap01(seed.x + t * (0.040 + seed.speed * 0.052))
        val yNorm = wrap01(seed.y + t * (0.020 + seed.speed * 0.024))
        val x = (xNorm * 1.12f - 0.06f) * w
        val y = (yNorm * 1.08f - 0.04f) * h + sin(t * (0.45 + seed.speed * 0.25) + seed.phase).toFloat() * h * 0.024f
        val r = (1.8f + seed.size * 3.1f) * (1f + frostGlint * 0.24f)
        val alpha = (0.40f + 0.44f * (0.5f + 0.5f * sin(t * 0.38 + seed.phase).toFloat()) + frostGlint * 0.18f).coerceAtMost(0.95f)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r,
            center = Offset(x, y)
        )
    }
}

// 11. RESONANCE: Deep meditative breathing harmonic rings & serenely orbiting overtone nodes
private fun DrawScope.drawResonanceVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.5f, h * 0.48f)
    val maxR = w.coerceAtLeast(h) * 0.56f
    val padBreath = d.overallBreath * 0.12f + d.lowSurge * 0.10f

    drawGlowingOrb(
        center = Offset(w * (0.5f + 0.08f * sin(t * 0.09).toFloat()), h * 0.48f),
        radius = maxR * (1.06f + padBreath),
        color = s.primaryColor,
        alpha = 0.40f + d.overallBreath * 0.16f
    )
    drawGlowingOrb(
        center = center,
        radius = maxR * (0.48f + padBreath) * (0.94f + 0.07f * sin(t * 0.20).toFloat()),
        color = s.accentColor,
        alpha = 0.32f + d.lowEnergy * 0.18f
    )

    for (ring in 1..6) {
        val frac = ring / 6f
        val ringResponse = if (ring % 2 == 0) d.lowSurge * 0.09f else d.overallBreath * 0.08f
        val breath = 1f + 0.045f * sin(t * (0.18 + ring * 0.045) + ring).toFloat() + ringResponse
        val radius = maxR * (0.16f + frac * 0.84f) * breath
        val alpha = ((0.34f - frac * 0.22f) + d.overallBreath * 0.14f + d.highTransient * 0.08f).coerceIn(0.07f, 0.68f)
        drawCircle(
            color = if (ring % 2 == 0) s.highlightColor.copy(alpha = alpha) else s.accentColor.copy(alpha = alpha),
            radius = radius,
            center = center,
            style = Stroke(width = 2.4f + (6 - ring) * 0.6f + d.lowSurge * 1.4f)
        )

        val angle = (t * (0.11 - ring * 0.010) * (if (ring % 2 == 0) 1.0 else -1.0) + ring * 1.1).toFloat()
        val nx = center.x + cos(angle) * radius
        val ny = center.y + sin(angle) * radius
        drawGlowingOrb(
            center = Offset(nx, ny),
            radius = 12f + (6 - ring) * 3f,
            color = s.highlightColor,
            alpha = alpha * 0.85f
        )
    }

    for (seed in seeds.take(18)) {
        val x = w * (0.10f + seed.x * 0.80f) + sin(t * 0.14 + seed.phase).toFloat() * 16f
        val y = h * (0.12f + seed.y * 0.76f) + cos(t * 0.12 + seed.phase).toFloat() * 12f
        val glow = 0.3f + 0.7f * (0.5f + 0.5f * sin(t * 0.34 + seed.phase).toFloat())
        drawCircle(
            color = s.highlightColor.copy(alpha = glow * 0.30f),
            radius = 1.8f + seed.size * 2.4f,
            center = Offset(x, y)
        )
    }
}

// 12. NIGHT TRAIN: Smooth sleeper-train horizon glide & steady passing tungsten lantern streaks
private fun DrawScope.drawNightTrainVisual(
    s: Soundscape,
    t: Double,
    seeds: List<ParticleSeed>,
    d: AudioDynamics
) {
    val w = size.width
    val h = size.height
    val railPulse = d.lowSurge

    drawGlowingOrb(
        center = Offset(w * 0.5f, h * 0.86f),
        radius = w.coerceAtLeast(h) * (0.60f + railPulse * 0.14f),
        color = s.accentColor,
        alpha = 0.24f + railPulse * 0.22f
    )
    drawGlowingOrb(
        center = Offset(w * (0.32f + 0.07f * sin(t * 0.10).toFloat()), h * 0.28f),
        radius = w.coerceAtLeast(h) * 0.54f,
        color = s.primaryColor,
        alpha = 0.48f
    )

    // Subtle sleeper-car horizon carriage bounce synced softly to track joints
    val carriageBob = sin(t * 2.2).toFloat() * 1.6f + railPulse * 2.5f

    // Distant twilight countryside horizon silhouette
    val farCountryside = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.64f + carriageBob * 0.4f)
        cubicTo(w * 0.25f, h * 0.59f + carriageBob * 0.4f, w * 0.52f, h * 0.66f + carriageBob * 0.4f, w * 0.78f, h * 0.61f + carriageBob * 0.4f)
        cubicTo(w * 0.90f, h * 0.59f + carriageBob * 0.4f, w * 0.96f, h * 0.62f + carriageBob * 0.4f, w, h * 0.63f + carriageBob * 0.4f)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = farCountryside,
        brush = Brush.verticalGradient(
            colors = listOf(s.secondaryColor.copy(alpha = 0.84f), s.deepBackground),
            startY = h * 0.59f,
            endY = h
        )
    )

    // Passing rural countryside silhouettes unique to Night Train:
    // low rounded hedgerows, occasional distant gabled cottages with warm lit windows & silos
    val midGroundY = h * 0.785f + carriageBob * 0.85f
    val silhouetteDark = Color(0xFF0A0D18).copy(alpha = 0.90f)
    val warmWindowGlow = Color(0xFFFFD996)

    // Soft rounded countryside hedgerow mounds & broad deciduous clumps gliding past
    for ((idx, seed) in seeds.drop(46).take(10).withIndex()) {
        val rawX = wrap01(seed.x - t * 0.056) * 1.28f - 0.14f
        val hx = rawX * w
        val clumpW = w * (0.042f + seed.size * 0.028f)
        val clumpH = h * (0.045f + seed.size * 0.030f)
        drawOval(
            color = silhouetteDark,
            topLeft = Offset(hx - clumpW, midGroundY - clumpH * 0.85f),
            size = Size(clumpW * 2f, clumpH * 1.4f)
        )
        drawOval(
            color = silhouetteDark,
            topLeft = Offset(hx - clumpW * 0.55f, midGroundY - clumpH * 1.18f),
            size = Size(clumpW * 1.25f, clumpH * 1.15f)
        )
        if (idx % 2 == 0) {
            drawOval(
                color = silhouetteDark,
                topLeft = Offset(hx + clumpW * 0.15f, midGroundY - clumpH * 0.98f),
                size = Size(clumpW * 1.10f, clumpH * 1.05f)
            )
        }
    }

    // Occasional distant sleeping rural cottages & grain silos gliding past the window
    for (v in 0..3) {
        val rawX = wrap01(v * 0.27 + 0.11 - t * 0.048) * 1.32f - 0.16f
        val vx = rawX * w
        val baseY = midGroundY + 2f
        val houseW = w * (0.042f + (v % 2) * 0.014f)
        val houseH = h * (0.055f + (v % 2) * 0.014f)

        // Gabled cottage silhouette
        val cottage = Path().apply {
            moveTo(vx, baseY)
            lineTo(vx, baseY - houseH * 0.65f)
            lineTo(vx + houseW * 0.5f, baseY - houseH)
            lineTo(vx + houseW, baseY - houseH * 0.65f)
            lineTo(vx + houseW, baseY)
            close()
        }
        drawPath(cottage, silhouetteDark)

        // Tiny warm glowing cottage window(s)
        val winSize = (houseW * 0.14f).coerceIn(3f, 7f)
        drawRect(
            color = warmWindowGlow.copy(alpha = 0.74f),
            topLeft = Offset(vx + houseW * 0.28f, baseY - houseH * 0.44f),
            size = Size(winSize, winSize * 1.15f)
        )
        if (v % 2 == 0) {
            drawRect(
                color = warmWindowGlow.copy(alpha = 0.55f),
                topLeft = Offset(vx + houseW * 0.58f, baseY - houseH * 0.44f),
                size = Size(winSize, winSize * 1.15f)
            )
        } else {
            // Adjacent domed rural grain silo silhouette
            val siloW = houseW * 0.34f
            val siloH = houseH * 1.28f
            val siloX = vx + houseW + siloW * 0.25f
            drawRect(
                color = silhouetteDark,
                topLeft = Offset(siloX, baseY - siloH * 0.84f),
                size = Size(siloW, siloH * 0.84f)
            )
            drawArc(
                color = silhouetteDark,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(siloX, baseY - siloH),
                size = Size(siloW, siloH * 0.32f)
            )
        }
    }

    // Dark trackside embankment along the lower window edge
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0B0D18).copy(alpha = 0.92f), s.deepBackground),
            startY = h * 0.78f + carriageBob,
            endY = h
        ),
        topLeft = Offset(0f, h * 0.78f + carriageBob),
        size = Size(w, h * 0.25f)
    )

    // Faint overhead railway catenary wire gently dipping between passing poles
    val wireY = h * 0.36f + carriageBob * 0.7f
    val wirePath = Path().apply {
        moveTo(0f, wireY)
        cubicTo(w * 0.33f, wireY + h * 0.025f, w * 0.66f, wireY + h * 0.025f, w, wireY)
    }
    drawPath(
        path = wirePath,
        color = s.highlightColor.copy(alpha = 0.14f),
        style = Stroke(width = 1.3f)
    )

    // Occasional dark trackside railway telegraph poles sweeping rhythmically past
    for (p in 0..2) {
        val raw = wrap01(p / 3.0 - t * 0.145) * 1.30f - 0.15f
        val px = raw * w
        val poleTop = h * 0.31f + carriageBob
        val edgeFade = sin(raw.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
        val poleColor = Color(0xFF06070F).copy(alpha = (0.78f * edgeFade).coerceIn(0f, 0.82f))
        drawLine(
            color = poleColor,
            start = Offset(px, poleTop),
            end = Offset(px, h),
            strokeWidth = 5.5f
        )
        // Twin utility crossbars
        drawLine(
            color = poleColor,
            start = Offset(px - 18f, poleTop + 18f),
            end = Offset(px + 18f, poleTop + 18f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = poleColor,
            start = Offset(px - 13f, poleTop + 34f),
            end = Offset(px + 13f, poleTop + 34f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
    }

    for (seed in seeds.take(30)) {
        val x = seed.x * w
        val y = seed.y * h * 0.44f
        val twinkle = 0.25f + 0.55f * (0.5f + 0.5f * sin(t * (0.35 + seed.speed * 0.4) + seed.phase).toFloat())
        drawCircle(
            color = Color.White.copy(alpha = twinkle * 0.68f),
            radius = 1.2f + seed.size * 1.4f,
            center = Offset(x, y)
        )
    }

    for (seed in seeds.drop(30).take(16)) {
        val raw = wrap01(seed.x - t * (0.105 + seed.speed * 0.115)) * 1.32f - 0.16f
        val x = raw * w
        val y = h * (0.50f + seed.y * 0.36f)
        val streakLen = (44f + seed.size * 100f) * (1f + railPulse * 0.25f)
        val glow = sin(raw.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
        val brightness = (0.70f + railPulse * 0.30f).coerceAtMost(1f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    s.accentColor.copy(alpha = glow * 0.50f * brightness),
                    s.highlightColor.copy(alpha = glow * 0.78f * brightness),
                    Color.Transparent
                ),
                startX = x,
                endX = x + streakLen
            ),
            start = Offset(x, y),
            end = Offset(x + streakLen, y),
            strokeWidth = 3.2f + seed.size * 3.0f + railPulse * 1.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun touchHash01(seed: Long, index: Int): Float {
    var x = seed xor (index.toLong() * -7046029254386353131L)
    x = (x xor (x ushr 30)) * -4658895280553007687L
    x = (x xor (x ushr 27)) * -7723592293110705685L
    x = x xor (x ushr 31)
    return ((x ushr 40).toFloat() / 16_777_216f).coerceIn(0f, 0.9999f)
}

/**
 * Renders subtle, bespoke tactile responses directly inside the active scene whenever the user
 * presses and holds or drags across the live canvas.
 */
private fun DrawScope.drawSceneTouchOverlay(
    s: Soundscape,
    t: Double,
    touchState: SceneTouchState,
    nowNanos: Long
) {
    val w = size.width
    val h = size.height
    val minDim = w.coerceAtMost(h)

    // Soft fingertip presence aura while actively pressed
    touchState.activePointer?.let { ptr ->
        val cx = ptr.x.coerceIn(0f, 1f) * w
        val cy = ptr.y.coerceIn(0f, 1f) * h
        val pulse = 0.88f + 0.12f * sin(t * 5.2).toFloat()
        val auraColor = when (s) {
            Soundscape.FIREPLACE -> Color(0xFFFFB24D)
            Soundscape.FOREST -> Color(0xFFEFF4C8)
            Soundscape.NIGHT -> Color(0xFF5CF0C8)
            Soundscape.OCEAN -> if (ptr.y < 0.45f) Color(0xFFFFD896) else Color(0xFF7BE5E0)
            Soundscape.THUNDERSTORM -> Color(0xFF9EC4FF)
            Soundscape.WATERFALL -> Color(0xFFFFDE7A)
            Soundscape.WINTER_WIND -> Color(0xFFD9F1FF)
            Soundscape.CITY_NIGHT -> Color(0xFF53EAFF)
            Soundscape.NIGHT_TRAIN -> Color(0xFFFFC56D)
            Soundscape.SOFT_NOISE -> Color(0xFFFFE9D6)
            Soundscape.DARK_NOISE -> Color(0xFFB58CFF)
            Soundscape.RESONANCE -> Color(0xFFF6D68E)
        }
        drawGlowingOrb(
            center = Offset(cx, cy),
            radius = minDim * 0.15f * pulse,
            color = auraColor,
            alpha = 0.24f
        )
        if (s != Soundscape.THUNDERSTORM) {
            drawCircle(
                color = auraColor.copy(alpha = 0.34f * pulse),
                radius = minDim * 0.026f * pulse,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6f)
            )
        }
    }

    val maxAge = 2.35f

    // Connected flowing bioluminescent tide ribbon across consecutive Ocean sea-zone drag points
    if (s == Soundscape.OCEAN && touchState.trail.size >= 2) {
        val trail = touchState.trail
        for (i in 1 until trail.size) {
            val a = trail[i - 1]
            val b = trail[i]
            if (a.normY < 0.45f || b.normY < 0.45f) continue
            val dtNanos = b.createdAtNanos - a.createdAtNanos
            if (dtNanos !in 1L..280_000_000L) continue

            val ageA = ((nowNanos - a.createdAtNanos) / 1_000_000_000f).coerceAtLeast(0f)
            val ageB = ((nowNanos - b.createdAtNanos) / 1_000_000_000f).coerceAtLeast(0f)
            if (ageA > maxAge || ageB > maxAge) continue

            val ax = a.normX.coerceIn(0f, 1f) * w
            val ay = a.normY.coerceIn(0f, 1f) * h
            val bx = b.normX.coerceIn(0f, 1f) * w
            val by = b.normY.coerceIn(0f, 1f) * h
            val segDist = Offset(bx - ax, by - ay).getDistance()
            if (segDist > minDim * 0.34f || segDist < 2f) continue

            val avgNorm = (((ageA + ageB) * 0.5f) / maxAge).coerceIn(0f, 1f)
            val segFade = (1f - avgNorm).pow(1.45f)
            val sway = sin(t * 2.9 + i * 1.15).toFloat() * (6f + avgNorm * 14f)
            val midX = (ax + bx) * 0.5f
            val midY = (ay + by) * 0.5f + sway

            val ribbonPath = Path().apply {
                moveTo(ax, ay + sway * 0.35f)
                quadraticTo(midX, midY, bx, by - sway * 0.35f)
            }
            // Wide soft bioluminescent aqua bloom
            drawPath(
                path = ribbonPath,
                color = Color(0xFF1EE8DA).copy(alpha = (0.26f * segFade).coerceIn(0f, 0.34f)),
                style = Stroke(width = (26f - avgNorm * 12f).coerceAtLeast(8f), cap = StrokeCap.Round)
            )
            // Luminous turquoise tide core
            drawPath(
                path = ribbonPath,
                color = Color(0xFF7DFFF6).copy(alpha = (0.58f * segFade).coerceIn(0f, 0.65f)),
                style = Stroke(width = (9.5f - avgNorm * 5.0f).coerceAtLeast(2.4f), cap = StrokeCap.Round)
            )
            // Delicate sunset-gold reflection thread along the wave crest
            drawPath(
                path = ribbonPath,
                color = Color(0xFFFFE4A8).copy(alpha = (0.46f * segFade).coerceIn(0f, 0.54f)),
                style = Stroke(width = (2.6f - avgNorm * 1.4f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
            )
        }
    }

    for (pt in touchState.trail) {
        val ageSec = ((nowNanos - pt.createdAtNanos) / 1_000_000_000f).coerceAtLeast(0f)
        if (ageSec > maxAge) continue
        val normAge = (ageSec / maxAge).coerceIn(0f, 1f)
        val fade = (1f - normAge).pow(1.45f)
        val easeOut = 1f - (1f - normAge).pow(2.1f)
        val px = pt.normX.coerceIn(0f, 1f) * w
        val py = pt.normY.coerceIn(0f, 1f) * h
        val strength = pt.strength.coerceIn(0.35f, 1f)

        when (s) {
            Soundscape.FIREPLACE -> {
                // Rising shower of swirling golden-amber hearth embers & warm bloom
                drawGlowingOrb(
                    center = Offset(px, py - easeOut * h * 0.05f),
                    radius = minDim * (0.07f + easeOut * 0.08f) * strength,
                    color = Color(0xFFFF8833),
                    alpha = 0.28f * fade * strength
                )
                for (i in 0 until 6) {
                    val h1 = touchHash01(pt.createdAtNanos, i * 3)
                    val h2 = touchHash01(pt.createdAtNanos, i * 3 + 1)
                    val h3 = touchHash01(pt.createdAtNanos, i * 3 + 2)
                    val rise = ageSec * h * (0.14f + h1 * 0.16f) * (0.75f + strength * 0.4f)
                    val swirl = sin(ageSec * (3.2f + h2 * 2.8f) + h3 * 6.28f) * minDim * (0.022f + h2 * 0.032f)
                    val driftX = (h1 - 0.5f) * minDim * 0.09f * easeOut + swirl
                    val ex = px + driftX
                    val ey = py - rise
                    val emberColor = if (normAge < 0.35f) Color(0xFFFFF0B8) else if (h3 > 0.45f) Color(0xFFFFA73B) else Color(0xFFFF5C28)
                    val r = (2.0f + h2 * 3.0f) * (1f - normAge * 0.55f)
                    drawGlowingOrb(
                        center = Offset(ex, ey),
                        radius = r * 3.8f,
                        color = Color(0xFFFF7A29),
                        alpha = 0.38f * fade
                    )
                    drawCircle(
                        color = emberColor.copy(alpha = (0.92f * fade).coerceIn(0f, 1f)),
                        radius = r,
                        center = Offset(ex, ey)
                    )
                }
            }

            Soundscape.FOREST -> {
                // Swirling emerald-gold forest leaves drifting on the breeze + warm pollen motes
                drawGlowingOrb(
                    center = Offset(px, py),
                    radius = minDim * (0.09f + easeOut * 0.08f),
                    color = Color(0xFFF6ECC0),
                    alpha = 0.18f * fade
                )
                for (i in 0 until 5) {
                    val h1 = touchHash01(pt.createdAtNanos, i * 4)
                    val h2 = touchHash01(pt.createdAtNanos, i * 4 + 1)
                    val h3 = touchHash01(pt.createdAtNanos, i * 4 + 2)
                    val h4 = touchHash01(pt.createdAtNanos, i * 4 + 3)
                    val lx = px + ageSec * w * (0.045f + h1 * 0.075f) + sin(ageSec * 2.6f + h2 * 6.28f) * 18f
                    val ly = py + (h2 - 0.42f) * minDim * 0.12f * easeOut + ageSec * h * (0.02f + h3 * 0.035f) + cos(ageSec * 3.1f + h1 * 6.28f) * 12f
                    val leafColor = when {
                        h4 < 0.45f -> Color(0xFF69B56B)
                        h4 < 0.80f -> Color(0xFF9BD178)
                        else -> Color(0xFFE7C96F)
                    }
                    val angleDeg = (h3 * 360f) + ageSec * (65f + h1 * 80f)
                    val leafW = 10f + h2 * 7f
                    val leafH = 4.5f + h3 * 2.8f
                    rotate(degrees = angleDeg, pivot = Offset(lx, ly)) {
                        drawOval(
                            color = leafColor.copy(alpha = (0.82f * fade).coerceIn(0f, 0.85f)),
                            topLeft = Offset(lx - leafW * 0.5f, ly - leafH * 0.5f),
                            size = Size(leafW, leafH)
                        )
                    }
                }
                for (i in 0 until 3) {
                    val h1 = touchHash01(pt.createdAtNanos, 40 + i * 2)
                    val h2 = touchHash01(pt.createdAtNanos, 41 + i * 2)
                    val mx = px + (h1 - 0.35f) * minDim * 0.14f * easeOut
                    val my = py - ageSec * h * (0.05f + h2 * 0.06f)
                    drawCircle(
                        color = Color(0xFFFFF5C8).copy(alpha = (0.72f * fade).coerceIn(0f, 0.8f)),
                        radius = 2.0f + h1 * 2.0f,
                        center = Offset(mx, my)
                    )
                }
            }

            Soundscape.NIGHT -> {
                // Shimmering vertical Aurora Lullaby light pillar & starlight motes
                val pillarHeight = h * (0.28f + 0.16f * strength) * (0.65f + 0.45f * easeOut)
                val pillarWidth = minDim * (0.06f + 0.05f * easeOut)
                val sway = sin(t * 1.8 + pt.normX * 8.0).toFloat() * minDim * 0.025f
                val topY = (py - pillarHeight * 0.78f).coerceAtLeast(0f)
                val bottomY = (py + pillarHeight * 0.22f).coerceAtMost(h)
                val hueMix = touchHash01(pt.createdAtNanos, 1)
                val coreColor = if (hueMix > 0.5f) Color(0xFF4CF4C4) else Color(0xFF66D9FF)
                val upperColor = if (hueMix > 0.5f) Color(0xFFA778FF) else Color(0xFF54F0B6)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            upperColor.copy(alpha = 0.28f * fade * strength),
                            coreColor.copy(alpha = 0.42f * fade * strength),
                            Color.Transparent
                        ),
                        startY = topY,
                        endY = bottomY
                    ),
                    topLeft = Offset(px + sway - pillarWidth * 0.5f, topY),
                    size = Size(pillarWidth, (bottomY - topY).coerceAtLeast(1f))
                )
                for (i in 0 until 4) {
                    val h1 = touchHash01(pt.createdAtNanos, 10 + i * 2)
                    val h2 = touchHash01(pt.createdAtNanos, 11 + i * 2)
                    val sx = px + sway + (h1 - 0.5f) * minDim * 0.14f * easeOut
                    val sy = py - ageSec * h * (0.08f + h2 * 0.12f)
                    val twinkle = 0.55f + 0.45f * sin(t * 7.5 + i * 2.1).toFloat()
                    drawCircle(
                        color = Color(0xFFE4FFF8).copy(alpha = (0.85f * fade * twinkle).coerceIn(0f, 0.9f)),
                        radius = 1.8f + h2 * 2.2f,
                        center = Offset(sx, sy)
                    )
                }
            }

            Soundscape.OCEAN -> {
                if (pt.normY < 0.45f) {
                    // SKY ZONE: Graceful gliding sunset seabird(s) sweeping across the golden horizon
                    drawGlowingOrb(
                        center = Offset(px, py),
                        radius = minDim * (0.07f + easeOut * 0.06f),
                        color = Color(0xFFFFDF9B),
                        alpha = 0.24f * fade
                    )
                    val h1 = touchHash01(pt.createdAtNanos, 20)
                    val h2 = touchHash01(pt.createdAtNanos, 21)
                    val spawnBird = strength >= 0.70f || touchHash01(pt.createdAtNanos, 22) > 0.64f
                    if (spawnBird) {
                        val birdCount = if (strength >= 0.85f) 2 else 1
                        val baseDir = if (pt.normX > 0.62f) -1f else if (pt.normX < 0.38f) 1f else if (h1 > 0.5f) 1f else -1f
                        for (b in 0 until birdCount) {
                            val bOffsetAge = (ageSec - b * 0.14f).coerceAtLeast(0f)
                            val bNorm = (bOffsetAge / maxAge).coerceIn(0f, 1f)
                            val bFade = (1f - bNorm).pow(1.25f) * (bOffsetAge / 0.16f).coerceIn(0f, 1f)
                            if (bFade <= 0.01f) continue

                            val scale = if (b == 0) 1.0f else 0.72f
                            val startX = px - baseDir * b * minDim * 0.032f
                            val startY = py + b * minDim * 0.022f
                            val bx = startX + baseDir * bOffsetAge * w * (0.115f + h2 * 0.055f) * scale
                            val by = startY - bOffsetAge * h * (0.042f + h1 * 0.025f) +
                                sin(bOffsetAge * 2.6f + b * 1.9f) * minDim * 0.014f

                            val wingSpan = minDim * (0.032f + h2 * 0.012f) * scale * (0.85f + 0.2f * (1f - bNorm))
                            val flap = sin(bOffsetAge * (6.2f + b * 0.8f) + h1 * 6.28f)
                            val wingLift = wingSpan * (0.30f + 0.36f * flap)
                            val tipDrop = wingSpan * (0.12f - 0.34f * flap)

                            val wingPath = Path().apply {
                                moveTo(bx - wingSpan, by - tipDrop)
                                quadraticTo(
                                    bx - wingSpan * 0.46f,
                                    by - wingLift,
                                    bx,
                                    by + wingSpan * 0.06f
                                )
                                quadraticTo(
                                    bx + wingSpan * 0.46f,
                                    by - wingLift,
                                    bx + wingSpan,
                                    by - tipDrop
                                )
                            }
                            // Warm sunset golden rim glow behind wings
                            drawPath(
                                path = wingPath,
                                color = Color(0xFFFFD691).copy(alpha = (0.48f * bFade).coerceIn(0f, 0.55f)),
                                style = Stroke(width = 5.2f * scale, cap = StrokeCap.Round)
                            )
                            // Crisp twilight seabird silhouette
                            drawPath(
                                path = wingPath,
                                color = Color(0xFF281C2E).copy(alpha = (0.88f * bFade).coerceIn(0f, 0.92f)),
                                style = Stroke(width = 2.8f * scale, cap = StrokeCap.Round)
                            )
                            // Delicate golden sun-kissed upper edge
                            drawPath(
                                path = wingPath,
                                color = Color(0xFFFFEAB8).copy(alpha = (0.62f * bFade).coerceIn(0f, 0.7f)),
                                style = Stroke(width = 1.2f * scale, cap = StrokeCap.Round)
                            )
                        }
                    }
                    // Soft sunlit sky sparkles drifting from touch
                    for (i in 0 until 3) {
                        val s1 = touchHash01(pt.createdAtNanos, 24 + i * 2)
                        val s2 = touchHash01(pt.createdAtNanos, 25 + i * 2)
                        val sx = px + (s1 - 0.5f) * minDim * 0.14f * easeOut
                        val sy = py - ageSec * h * (0.03f + s2 * 0.04f)
                        drawCircle(
                            color = Color(0xFFFFF0C8).copy(alpha = (0.68f * fade).coerceIn(0f, 0.75f)),
                            radius = 1.6f + s1 * 1.8f,
                            center = Offset(sx, sy)
                        )
                    }
                } else {
                    // SEA ZONE: Glowing bioluminescent turquoise & sunset-gold tide ribbons + plankton sparkles
                    val h1 = touchHash01(pt.createdAtNanos, 20)
                    val h2 = touchHash01(pt.createdAtNanos, 21)
                    val h3 = touchHash01(pt.createdAtNanos, 22)

                    // Luminous underwater bioluminescent bloom catching sunset gold
                    drawGlowingOrb(
                        center = Offset(px, py),
                        radius = minDim * (0.075f + easeOut * 0.095f) * (0.85f + strength * 0.28f),
                        color = Color(0xFF22EBD9),
                        alpha = 0.25f * fade
                    )
                    drawGlowingOrb(
                        center = Offset(px, py - minDim * 0.01f),
                        radius = minDim * (0.045f + easeOut * 0.055f),
                        color = Color(0xFFFFDE9A),
                        alpha = 0.16f * fade
                    )

                    // Two graceful curling bioluminescent wave ribbons unfurling along the water plane
                    for (ribbon in 0..1) {
                        val rAge = (normAge - ribbon * 0.09f).coerceIn(0f, 1f)
                        if (rAge <= 0f) continue
                        val rFade = (1f - rAge).pow(1.42f)
                        val rEase = 1f - (1f - rAge).pow(2.0f)
                        val span = minDim * (0.055f + rEase * (0.17f + ribbon * 0.05f)) * (0.80f + strength * 0.35f)
                        val yShift = (if (ribbon == 0) -1f else 1f) * minDim * (0.010f + rEase * 0.022f)
                        val curlAmp = minDim * (0.014f + h2 * 0.014f) * (1f - rAge * 0.35f) * (if (ribbon == 0) 1f else -1f)
                        val phaseWave = sin(t * 2.8 + h1 * 6.28f + ribbon * 2.1f).toFloat()

                        val wavePath = Path().apply {
                            val leftX = px - span
                            val rightX = px + span
                            val baseY = py + yShift
                            moveTo(leftX, baseY + curlAmp * 0.45f * phaseWave)
                            cubicTo(
                                px - span * 0.42f,
                                baseY - curlAmp * (1.15f + 0.3f * phaseWave),
                                px + span * 0.42f,
                                baseY + curlAmp * (1.15f - 0.3f * phaseWave),
                                rightX,
                                baseY - curlAmp * 0.45f * phaseWave
                            )
                        }

                        // Soft glowing cyan-aqua tide halo
                        drawPath(
                            path = wavePath,
                            color = Color(0xFF1BEAD9).copy(alpha = (0.30f * rFade).coerceIn(0f, 0.36f)),
                            style = Stroke(width = (14f - rAge * 7f).coerceAtLeast(4f), cap = StrokeCap.Round)
                        )
                        // Bright bioluminescent seafoam ribbon core
                        drawPath(
                            path = wavePath,
                            color = if (ribbon == 0) Color(0xFF7BFFF4).copy(alpha = (0.68f * rFade).coerceIn(0f, 0.74f))
                            else Color(0xFF56E4F0).copy(alpha = (0.54f * rFade).coerceIn(0f, 0.60f)),
                            style = Stroke(width = (4.2f - rAge * 2.4f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                        )
                        // Subtle sunset-gold specular highlight kissing the upper crest
                        if (ribbon == 0) {
                            drawPath(
                                path = wavePath,
                                color = Color(0xFFFFE5A6).copy(alpha = (0.58f * rFade).coerceIn(0f, 0.65f)),
                                style = Stroke(width = (1.7f - rAge * 0.9f).coerceAtLeast(0.7f), cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Drifting bioluminescent plankton sparkles swirling along the tide curl
                    for (i in 0 until 7) {
                        val sh1 = touchHash01(pt.createdAtNanos, 24 + i * 3)
                        val sh2 = touchHash01(pt.createdAtNanos, 25 + i * 3)
                        val sh3 = touchHash01(pt.createdAtNanos, 26 + i * 3)
                        val dir = if (sh1 > 0.5f) 1f else -1f
                        val driftX = dir * minDim * (0.03f + easeOut * (0.11f + sh2 * 0.09f))
                        val driftY = (sh3 - 0.5f) * minDim * 0.065f * easeOut +
                            sin(ageSec * (3.2f + sh2 * 2.0f) + sh1 * 6.28f) * 7f
                        val twinkle = 0.45f + 0.55f * sin(t * 11.5 + i * 2.2 + h3 * 6.28f).toFloat()
                        val sparkAlpha = (0.88f * fade * twinkle).coerceIn(0f, 0.92f)
                        val sparkColor = when {
                            i % 3 == 0 -> Color(0xFFFFE8AA)
                            i % 2 == 0 -> Color(0xFF8CFFF6)
                            else -> Color(0xFF39F4E8)
                        }
                        val r = (1.6f + sh2 * 2.0f) * (1f - normAge * 0.35f)
                        drawGlowingOrb(
                            center = Offset(px + driftX, py + driftY),
                            radius = r * 3.6f,
                            color = sparkColor,
                            alpha = 0.28f * sparkAlpha
                        )
                        drawCircle(
                            color = sparkColor.copy(alpha = sparkAlpha),
                            radius = r,
                            center = Offset(px + driftX, py + driftY)
                        )
                    }
                }
            }

            Soundscape.THUNDERSTORM -> {
                // Pure lightning-only touch effect: forked lightning bolts + atmospheric sky flash
                val strike = strength >= 0.68f || touchHash01(pt.createdAtNanos, 90) > 0.62f
                if (strike && ageSec < 0.48f) {
                    val boltEnv = ((1f - ageSec / 0.48f).pow(1.6f) * (0.68f + 0.32f * sin(ageSec * 52f))).coerceIn(0f, 1f)
                    drawGlowingOrb(
                        center = Offset(px, (py * 0.42f).coerceAtLeast(h * 0.12f)),
                        radius = minDim * 0.42f,
                        color = Color(0xFFC8DFFF),
                        alpha = 0.30f * boltEnv
                    )
                    val boltPath = Path()
                    var bx = px + (touchHash01(pt.createdAtNanos, 91) - 0.5f) * w * 0.06f
                    var by = 0f
                    val targetY = (py + h * 0.18f).coerceAtMost(h * 0.92f)
                    val steps = 8
                    boltPath.moveTo(bx, by)
                    var branchStartA: Offset? = null
                    var branchStartB: Offset? = null
                    for (step in 1..steps) {
                        val frac = step.toFloat() / steps
                        val jitter = (touchHash01(pt.createdAtNanos, 100 + step) - 0.5f) * minDim * 0.095f
                        bx = px * frac + bx * (1f - frac) + jitter * (1f - frac * 0.38f)
                        by = targetY * frac
                        boltPath.lineTo(bx, by)
                        if (step == 3) branchStartA = Offset(bx, by)
                        if (step == 5) branchStartB = Offset(bx, by)
                    }
                    drawPath(
                        path = boltPath,
                        color = Color(0xFF9AC2FF).copy(alpha = 0.58f * boltEnv),
                        style = Stroke(width = 8.0f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = boltPath,
                        color = Color(0xFFF5FAFF).copy(alpha = 0.96f * boltEnv),
                        style = Stroke(width = 2.8f, cap = StrokeCap.Round)
                    )
                    val dirA = if (touchHash01(pt.createdAtNanos, 120) > 0.5f) 1f else -1f
                    branchStartA?.let { bStart ->
                        val fork = Path().apply {
                            moveTo(bStart.x, bStart.y)
                            val midX = bStart.x + dirA * minDim * 0.055f
                            val midY = bStart.y + minDim * 0.075f
                            lineTo(midX, midY)
                            lineTo(midX + dirA * minDim * 0.048f, midY + minDim * 0.085f)
                        }
                        drawPath(
                            path = fork,
                            color = Color(0xFFE6F1FF).copy(alpha = 0.76f * boltEnv),
                            style = Stroke(width = 1.9f, cap = StrokeCap.Round)
                        )
                    }
                    branchStartB?.let { bStart ->
                        val fork = Path().apply {
                            moveTo(bStart.x, bStart.y)
                            val midX = bStart.x - dirA * minDim * 0.045f
                            val midY = bStart.y + minDim * 0.06f
                            lineTo(midX, midY)
                            lineTo(midX - dirA * minDim * 0.038f, midY + minDim * 0.07f)
                        }
                        drawPath(
                            path = fork,
                            color = Color(0xFFDCEBFF).copy(alpha = 0.62f * boltEnv),
                            style = Stroke(width = 1.5f, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Soundscape.WATERFALL -> {
                // Darting gold dragonflies with shimmering glitter mist trails through the rainforest gorge
                drawGlowingOrb(
                    center = Offset(px, py),
                    radius = minDim * (0.065f + easeOut * 0.06f),
                    color = Color(0xFFFFDE7A),
                    alpha = 0.22f * fade
                )

                val spawnDragonfly = strength >= 0.70f || touchHash01(pt.createdAtNanos, 30) > 0.62f
                if (spawnDragonfly) {
                    val count = if (strength >= 0.86f) 2 else 1
                    for (d in 0 until count) {
                        val dfAge = (ageSec - d * 0.12f).coerceAtLeast(0f)
                        val dfNorm = (dfAge / maxAge).coerceIn(0f, 1f)
                        val dfFade = (1f - dfNorm).pow(1.28f) * (dfAge / 0.14f).coerceIn(0f, 1f)
                        if (dfFade <= 0.01f) continue

                        val h1 = touchHash01(pt.createdAtNanos, 31 + d * 4)
                        val h2 = touchHash01(pt.createdAtNanos, 32 + d * 4)
                        val h3 = touchHash01(pt.createdAtNanos, 33 + d * 4)
                        val dir = if (d == 0) {
                            if (pt.normX > 0.65f) -1f else if (pt.normX < 0.35f) 1f else if (h1 > 0.5f) 1f else -1f
                        } else {
                            if (pt.normX > 0.65f) -1f else if (pt.normX < 0.35f) 1f else if (h1 > 0.5f) -1f else 1f
                        }

                        val speedX = minDim * (0.15f + h2 * 0.10f)
                        val liftY = minDim * (0.055f + h3 * 0.065f)
                        val weaveFreqX = 2.9f + h3 * 1.5f
                        val weaveFreqY = 2.4f + h2 * 1.7f
                        val phaseA = h1 * 6.283f
                        val phaseB = h2 * 6.283f

                        fun posAt(a: Float): Offset {
                            val x = px + dir * speedX * a +
                                sin(a * weaveFreqX + phaseA) * minDim * 0.044f * a.coerceAtMost(1.35f)
                            val y = py - liftY * a +
                                cos(a * weaveFreqY + phaseB) * minDim * 0.036f * a.coerceAtMost(1.35f)
                            return Offset(x, y)
                        }

                        val cur = posAt(dfAge)
                        val prev = posAt((dfAge - 0.025f).coerceAtLeast(0f))
                        val vx = cur.x - prev.x
                        val vy = cur.y - prev.y
                        val angleDeg = (atan2(vy.toDouble(), vx.toDouble()) * (180.0 / PI)).toFloat()

                        // Shimmering gold glitter mist trail behind each dragonfly
                        for (k in 1..11) {
                            val tBack = dfAge - k * 0.082f
                            if (tBack < 0f) continue
                            val trailFrac = 1f - k / 12f
                            val tp = posAt(tBack)
                            val jitterH = touchHash01(pt.createdAtNanos, 160 + d * 20 + k)
                            val mx = tp.x + (jitterH - 0.5f) * 14f * (1f - trailFrac)
                            val my = tp.y + k * 2.4f + (touchHash01(pt.createdAtNanos, 180 + k) - 0.5f) * 10f
                            val twinkle = 0.48f + 0.52f * sin(t * 14.5 + k * 2.1 + phaseA).toFloat()
                            val moteAlpha = (dfFade * trailFrac * twinkle * 0.92f).coerceIn(0f, 0.95f)
                            val moteR = (1.5f + trailFrac * 2.1f) * (0.75f + 0.35f * twinkle)

                            // Soft warm golden mist haze around trail motes
                            if (k % 2 == 1) {
                                drawGlowingOrb(
                                    center = Offset(mx, my),
                                    radius = moteR * 4.4f,
                                    color = Color(0xFFFFD86B),
                                    alpha = 0.24f * moteAlpha
                                )
                            }
                            drawCircle(
                                color = if (k % 3 == 0) Color(0xFFFFFBF0).copy(alpha = moteAlpha)
                                else Color(0xFFFFE588).copy(alpha = moteAlpha),
                                radius = moteR,
                                center = Offset(mx, my)
                            )
                            // Crisp 4-point star glitter glint on brightest mist motes
                            if (k % 2 == 0 && twinkle > 0.65f) {
                                val arm = moteR * 2.5f
                                drawLine(
                                    color = Color(0xFFFFF8D6).copy(alpha = moteAlpha * 0.85f),
                                    start = Offset(mx - arm, my),
                                    end = Offset(mx + arm, my),
                                    strokeWidth = 1.15f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFFFFF8D6).copy(alpha = moteAlpha * 0.85f),
                                    start = Offset(mx, my - arm),
                                    end = Offset(mx, my + arm),
                                    strokeWidth = 1.15f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Sculpted iridescent gold dragonfly oriented along flight vector
                        val dfSize = minDim * (0.025f + h2 * 0.008f) * (if (d == 0) 1.0f else 0.82f)
                        val wingFlutter = 0.64f + 0.36f * sin(dfAge * 44f + phaseB)
                        withTransform({
                            translate(left = cur.x, top = cur.y)
                            rotate(degrees = angleDeg, pivot = Offset.Zero)
                        }) {
                            // Sunlit golden mist halo around dragonfly
                            drawGlowingOrb(
                                center = Offset.Zero,
                                radius = dfSize * 2.2f,
                                color = Color(0xFFFFD866),
                                alpha = 0.34f * dfFade
                            )

                            // Two pairs of shimmering translucent pale-gold wings
                            val foreLen = dfSize * 1.28f * wingFlutter
                            val foreW = dfSize * 0.32f
                            val hindLen = dfSize * 1.05f * (1.12f - wingFlutter * 0.30f)
                            val hindW = dfSize * 0.28f

                            for (side in listOf(-1f, 1f)) {
                                // Forewing (swept slightly forward)
                                rotate(degrees = side * 66f, pivot = Offset(dfSize * 0.16f, 0f)) {
                                    drawOval(
                                        color = Color(0xFFFFF4C8).copy(alpha = (0.48f * dfFade).coerceIn(0f, 0.56f)),
                                        topLeft = Offset(dfSize * 0.16f, -foreW * 0.5f),
                                        size = Size(foreLen, foreW)
                                    )
                                    drawOval(
                                        color = Color(0xFFFFE080).copy(alpha = (0.72f * dfFade).coerceIn(0f, 0.80f)),
                                        topLeft = Offset(dfSize * 0.16f, -foreW * 0.5f),
                                        size = Size(foreLen, foreW),
                                        style = Stroke(width = 1.1f)
                                    )
                                }
                                // Hindwing (swept slightly back)
                                rotate(degrees = side * 104f, pivot = Offset(dfSize * 0.02f, 0f)) {
                                    drawOval(
                                        color = Color(0xFFFFEEB0).copy(alpha = (0.42f * dfFade).coerceIn(0f, 0.50f)),
                                        topLeft = Offset(dfSize * 0.02f, -hindW * 0.5f),
                                        size = Size(hindLen, hindW)
                                    )
                                    drawOval(
                                        color = Color(0xFFFFD66B).copy(alpha = (0.65f * dfFade).coerceIn(0f, 0.72f)),
                                        topLeft = Offset(dfSize * 0.02f, -hindW * 0.5f),
                                        size = Size(hindLen, hindW),
                                        style = Stroke(width = 1.0f)
                                    )
                                }
                            }

                            // Slender burnished-gold segmented abdomen/tail
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFC9851E).copy(alpha = 0.86f * dfFade),
                                        Color(0xFFF6BE44).copy(alpha = 0.94f * dfFade),
                                        Color(0xFFFFF0A8).copy(alpha = 0.98f * dfFade)
                                    ),
                                    startX = -dfSize * 1.35f,
                                    endX = dfSize * 0.36f
                                ),
                                start = Offset(-dfSize * 1.35f, 0f),
                                end = Offset(dfSize * 0.25f, 0f),
                                strokeWidth = (dfSize * 0.16f).coerceAtLeast(2.2f),
                                cap = StrokeCap.Round
                            )
                            // Gleaming golden thorax & head highlight
                            drawOval(
                                color = Color(0xFFFFCE54).copy(alpha = (0.95f * dfFade).coerceIn(0f, 1f)),
                                topLeft = Offset(-dfSize * 0.04f, -dfSize * 0.16f),
                                size = Size(dfSize * 0.44f, dfSize * 0.32f)
                            )
                            drawCircle(
                                color = Color(0xFFFFFBE2).copy(alpha = (0.96f * dfFade).coerceIn(0f, 1f)),
                                radius = (dfSize * 0.14f).coerceAtLeast(2.0f),
                                center = Offset(dfSize * 0.44f, 0f)
                            )
                        }
                    }
                } else {
                    // Subtle trailing golden glitter-mist sparkles on continuous finger drags
                    for (i in 0 until 5) {
                        val h1 = touchHash01(pt.createdAtNanos, 34 + i * 2)
                        val h2 = touchHash01(pt.createdAtNanos, 35 + i * 2)
                        val gx = px + (h1 - 0.5f) * minDim * 0.11f * easeOut
                        val gy = py + (h2 - 0.45f) * minDim * 0.08f * easeOut + ageSec * 14f
                        val tw = 0.5f + 0.5f * sin(t * 12.0 + i * 2.4 + h1 * 8.0).toFloat()
                        drawCircle(
                            color = Color(0xFFFFEB9C).copy(alpha = (0.82f * fade * tw).coerceIn(0f, 0.88f)),
                            radius = 1.6f + h2 * 1.8f,
                            center = Offset(gx, gy)
                        )
                    }
                }
            }

            Soundscape.WINTER_WIND -> {
                // Swirling crystalline snowflakes & frosty spindrift glint streaks
                for (i in 0 until 6) {
                    val h1 = touchHash01(pt.createdAtNanos, 50 + i * 3)
                    val h2 = touchHash01(pt.createdAtNanos, 51 + i * 3)
                    val h3 = touchHash01(pt.createdAtNanos, 52 + i * 3)
                    val swirlAngle = h1 * 6.283f + ageSec * (2.6f + h2 * 2.2f)
                    val swirlR = minDim * (0.02f + easeOut * (0.06f + h3 * 0.06f))
                    val sx = px + ageSec * w * (0.07f + h2 * 0.08f) + cos(swirlAngle) * swirlR
                    val sy = py + sin(swirlAngle) * swirlR * 0.65f - ageSec * h * 0.02f
                    val r = 2.0f + h3 * 2.6f
                    val alpha = (0.85f * fade).coerceIn(0f, 0.9f)
                    drawCircle(
                        color = Color(0xFFF0FAFF).copy(alpha = alpha),
                        radius = r,
                        center = Offset(sx, sy)
                    )
                    // Crisp ice-crystal cross glint on larger flakes
                    if (i % 2 == 0) {
                        val arm = r * 2.1f
                        drawLine(
                            color = Color(0xFFD3EEFF).copy(alpha = alpha * 0.72f),
                            start = Offset(sx - arm, sy),
                            end = Offset(sx + arm, sy),
                            strokeWidth = 1.2f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFD3EEFF).copy(alpha = alpha * 0.72f),
                            start = Offset(sx, sy - arm),
                            end = Offset(sx, sy + arm),
                            strokeWidth = 1.2f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Soundscape.CITY_NIGHT -> {
                // Blooming translucent cyberpunk cyan & dusty-rose neon bokeh orbs
                for (i in 0 until 3) {
                    val h1 = touchHash01(pt.createdAtNanos, 60 + i * 3)
                    val h2 = touchHash01(pt.createdAtNanos, 61 + i * 3)
                    val h3 = touchHash01(pt.createdAtNanos, 62 + i * 3)
                    val angle = h1 * 6.283f
                    val drift = minDim * (0.03f + easeOut * (0.07f + h2 * 0.07f))
                    val bx = px + cos(angle) * drift
                    val by = py + sin(angle) * drift - ageSec * h * 0.03f
                    val orbR = minDim * (0.018f + h3 * 0.026f) * (0.7f + 0.45f * easeOut)
                    val bokehColor = when (i) {
                        0 -> Color(0xFF4CF2FF)
                        1 -> Color(0xFFFF5E9C)
                        else -> Color(0xFFFFC068)
                    }
                    drawCircle(
                        color = bokehColor.copy(alpha = (0.20f * fade).coerceIn(0f, 0.28f)),
                        radius = orbR,
                        center = Offset(bx, by)
                    )
                    drawCircle(
                        color = bokehColor.copy(alpha = (0.58f * fade).coerceIn(0f, 0.65f)),
                        radius = orbR,
                        center = Offset(bx, by),
                        style = Stroke(width = 1.5f)
                    )
                }
            }

            Soundscape.NIGHT_TRAIN -> {
                // Warm tungsten sleeper-lantern motion streaks & amber sparks sweeping leftward
                for (i in 0 until 4) {
                    val h1 = touchHash01(pt.createdAtNanos, 70 + i * 3)
                    val h2 = touchHash01(pt.createdAtNanos, 71 + i * 3)
                    val h3 = touchHash01(pt.createdAtNanos, 72 + i * 3)
                    val travelLeft = ageSec * w * (0.22f + h1 * 0.16f)
                    val sy = py + (h2 - 0.5f) * minDim * 0.09f
                    val headX = px - travelLeft
                    val streakLen = minDim * (0.08f + h3 * 0.12f) * (1f - normAge * 0.4f)
                    val tint = if (i % 2 == 0) Color(0xFFFFCA73) else Color(0xFFFF9B4A)
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                tint.copy(alpha = 0.85f * fade),
                                tint.copy(alpha = 0.35f * fade),
                                Color.Transparent
                            ),
                            startX = headX,
                            endX = headX + streakLen
                        ),
                        start = Offset(headX, sy),
                        end = Offset(headX + streakLen, sy),
                        strokeWidth = (2.2f + h3 * 2.4f) * (1f - normAge * 0.4f),
                        cap = StrokeCap.Round
                    )
                }
            }

            Soundscape.SOFT_NOISE -> {
                // Silky expanding champagne-pearl halo rings & warm frosted veil bloom
                drawGlowingOrb(
                    center = Offset(px, py),
                    radius = minDim * (0.09f + easeOut * 0.14f),
                    color = Color(0xFFFFE7D4),
                    alpha = 0.24f * fade
                )
                for (ring in 0..1) {
                    val ringAge = (normAge - ring * 0.16f).coerceIn(0f, 1f)
                    if (ringAge <= 0f) continue
                    val ringFade = (1f - ringAge).pow(1.4f)
                    val r = minDim * (0.03f + (1f - (1f - ringAge).pow(2f)) * (0.17f + ring * 0.06f))
                    drawCircle(
                        color = Color(0xFFFFEFE2).copy(alpha = (0.46f * ringFade).coerceIn(0f, 0.52f)),
                        radius = r,
                        center = Offset(px, py),
                        style = Stroke(width = (2.4f - ringAge * 1.4f).coerceAtLeast(0.8f))
                    )
                }
            }

            Soundscape.DARK_NOISE -> {
                // Luminous orchid-violet cosmic eclipse flare & orbiting stardust motes
                val ringR = minDim * (0.03f + easeOut * 0.15f)
                drawGlowingOrb(
                    center = Offset(px, py),
                    radius = ringR * 1.25f,
                    color = Color(0xFF9C72FF),
                    alpha = 0.22f * fade
                )
                drawCircle(
                    color = Color(0xFFC9A8FF).copy(alpha = (0.46f * fade).coerceIn(0f, 0.52f)),
                    radius = ringR,
                    center = Offset(px, py),
                    style = Stroke(width = (2.0f - normAge * 1.2f).coerceAtLeast(0.7f))
                )
                for (i in 0 until 4) {
                    val h1 = touchHash01(pt.createdAtNanos, 80 + i * 2)
                    val h2 = touchHash01(pt.createdAtNanos, 81 + i * 2)
                    val orbitAngle = h1 * 6.283f + ageSec * (1.2f + h2 * 1.4f)
                    val orbitR = minDim * (0.03f + easeOut * (0.09f + h2 * 0.08f))
                    val mx = px + cos(orbitAngle) * orbitR
                    val my = py + sin(orbitAngle) * orbitR
                    drawCircle(
                        color = Color(0xFFEBD9FF).copy(alpha = (0.76f * fade).coerceIn(0f, 0.82f)),
                        radius = 1.6f + h1 * 1.8f,
                        center = Offset(mx, my)
                    )
                }
            }

            Soundscape.RESONANCE -> {
                // Concentric golden singing-bowl harmonic standing-wave rings
                for (ring in 0..2) {
                    val ringAge = (normAge - ring * 0.13f).coerceIn(0f, 1f)
                    if (ringAge <= 0f) continue
                    val ringFade = (1f - ringAge).pow(1.35f)
                    val r = minDim * (0.025f + (1f - (1f - ringAge).pow(2f)) * (0.16f + ring * 0.055f)) * (0.85f + strength * 0.28f)
                    val ringColor = if (ring % 2 == 0) Color(0xFFF7D794) else Color(0xFFE5A97C)
                    drawCircle(
                        color = ringColor.copy(alpha = (0.58f * ringFade).coerceIn(0f, 0.65f)),
                        radius = r,
                        center = Offset(px, py),
                        style = Stroke(width = (2.6f - ringAge * 1.6f).coerceAtLeast(0.8f))
                    )
                }
                drawGlowingOrb(
                    center = Offset(px, py),
                    radius = minDim * (0.06f + easeOut * 0.07f),
                    color = Color(0xFFF8DF9F),
                    alpha = 0.22f * fade
                )
            }
        }
    }
}

