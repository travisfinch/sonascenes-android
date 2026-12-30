package com.soundscapes.app.ui.visuals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soundscapes.app.model.Soundscape
import kotlin.math.PI
import kotlin.math.sin

/**
 * Original SonaScenes brand emblem matching the app launcher icon:
 * midnight-to-twilight Liquid Glass portal framing a moonlit mountain horizon
 * with radiating cyan & warm-pearl acoustic sound arcs.
 */
@Composable
fun SoundscapesOrbEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val portalR = w.coerceAtMost(h) * 0.38f

        // Rounded squircle midnight-to-twilight backdrop
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF080F24),
                    Color(0xFF122447),
                    Color(0xFF173854)
                )
            ),
            cornerRadius = CornerRadius(w * 0.26f, h * 0.26f)
        )

        // Soft interior sky glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x66FFE2B0),
                    Color(0x2E7CE6FA),
                    Color.Transparent
                ),
                center = Offset(cx, cy * 0.96f),
                radius = portalR * 1.15f
            ),
            radius = portalR,
            center = Offset(cx, cy)
        )

        // Clipped scenic horizon & radiating acoustic arcs inside the circular portal
        val clipCircle = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    center = Offset(cx, cy),
                    radius = portalR
                )
            )
        }
        clipPath(clipCircle) {
            // Three concentric acoustic arcs rising above the mountain pass
            val arcCenter = Offset(cx, h * 0.48f)
            val arcs = listOf(
                Triple(portalR * 0.78f, Color(0xFF7AE2F5).copy(alpha = 0.50f), w * 0.026f),
                Triple(portalR * 0.58f, Color(0xFFA7ECFA).copy(alpha = 0.74f), w * 0.028f),
                Triple(portalR * 0.39f, Color(0xFFFFE6BE).copy(alpha = 0.90f), w * 0.030f)
            )
            for ((r, col, sw) in arcs) {
                drawArc(
                    color = col,
                    startAngle = -148f,
                    sweepAngle = 116f,
                    useCenter = false,
                    topLeft = Offset(arcCenter.x - r, arcCenter.y - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )
            }

            // Warm pearl moon
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFFFE4B5), Color(0xCCF2B872)),
                    center = Offset(cx - portalR * 0.04f, h * 0.47f),
                    radius = portalR * 0.24f
                ),
                radius = portalR * 0.20f,
                center = Offset(cx, h * 0.48f)
            )

            // Far twilight mountain ridge
            val farRidge = Path().apply {
                moveTo(cx - portalR, cy + portalR * 0.6f)
                lineTo(cx - portalR * 0.56f, cy + portalR * 0.04f)
                lineTo(cx - portalR * 0.24f, cy + portalR * 0.26f)
                lineTo(cx + portalR * 0.16f, cy - portalR * 0.04f)
                lineTo(cx + portalR * 0.54f, cy + portalR * 0.24f)
                lineTo(cx + portalR, cy + portalR * 0.08f)
                lineTo(cx + portalR, cy + portalR)
                lineTo(cx - portalR, cy + portalR)
                close()
            }
            drawPath(
                path = farRidge,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2E6482), Color(0xFF14314A)),
                    startY = cy,
                    endY = cy + portalR
                )
            )

            // Near dark scenic ridge
            val nearRidge = Path().apply {
                moveTo(cx - portalR, cy + portalR)
                lineTo(cx - portalR, cy + portalR * 0.46f)
                lineTo(cx - portalR * 0.46f, cy + portalR * 0.18f)
                lineTo(cx, cy + portalR * 0.46f)
                lineTo(cx + portalR * 0.48f, cy + portalR * 0.14f)
                lineTo(cx + portalR, cy + portalR * 0.50f)
                lineTo(cx + portalR, cy + portalR)
                close()
            }
            drawPath(
                path = nearRidge,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF10253E), Color(0xFF071120)),
                    startY = cy + portalR * 0.14f,
                    endY = cy + portalR
                )
            )

            // Calm horizon reflection glints
            drawLine(
                color = Color(0xFFA7ECFA).copy(alpha = 0.65f),
                start = Offset(cx - portalR * 0.28f, cy + portalR * 0.66f),
                end = Offset(cx + portalR * 0.28f, cy + portalR * 0.66f),
                strokeWidth = w * 0.022f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFFFE6BE).copy(alpha = 0.50f),
                start = Offset(cx - portalR * 0.16f, cy + portalR * 0.78f),
                end = Offset(cx + portalR * 0.16f, cy + portalR * 0.78f),
                strokeWidth = w * 0.018f,
                cap = StrokeCap.Round
            )
        }

        // Translucent Liquid Glass outer aperture ring
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xE6E4FAFF),
                    Color(0x7784D8F2),
                    Color(0x40FFFFFF)
                ),
                start = Offset(cx - portalR, cy - portalR),
                end = Offset(cx + portalR, cy + portalR)
            ),
            radius = portalR,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.032f)
        )
    }
}

/**
 * Rich, atmospheric miniature artwork rendered natively on Canvas
 * for all twelve soundscape cards in the 4x3 tablet gallery.
 */
@Composable
fun SoundscapeCardArtwork(
    soundscape: Soundscape,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    soundscape.deepBackground,
                    soundscape.secondaryColor,
                    soundscape.primaryColor.copy(alpha = 0.85f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    soundscape.accentColor.copy(alpha = 0.68f),
                    soundscape.primaryColor.copy(alpha = 0.35f),
                    Color.Transparent
                ),
                center = Offset(w * 0.70f, h * 0.32f),
                radius = w.coerceAtLeast(h) * 0.75f
            ),
            radius = w.coerceAtLeast(h) * 0.75f,
            center = Offset(w * 0.70f, h * 0.32f)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    soundscape.highlightColor.copy(alpha = 0.35f),
                    Color.Transparent
                ),
                center = Offset(w * 0.25f, h * 0.72f),
                radius = w.coerceAtLeast(h) * 0.55f
            ),
            radius = w.coerceAtLeast(h) * 0.55f,
            center = Offset(w * 0.25f, h * 0.72f)
        )

        when (soundscape) {
            Soundscape.FIREPLACE -> {
                // Layered curling flames rising above a dark hearth base
                val outerFlame = Path().apply {
                    moveTo(w * 0.24f, h * 0.94f)
                    cubicTo(w * 0.20f, h * 0.62f, w * 0.36f, h * 0.46f, w * 0.48f, h * 0.28f)
                    cubicTo(w * 0.60f, h * 0.48f, w * 0.78f, h * 0.62f, w * 0.74f, h * 0.94f)
                    close()
                }
                drawPath(
                    path = outerFlame,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            soundscape.accentColor.copy(alpha = 0.25f),
                            soundscape.primaryColor.copy(alpha = 0.75f),
                            Color(0xFF6B180B).copy(alpha = 0.90f)
                        ),
                        startY = h * 0.28f,
                        endY = h * 0.94f
                    )
                )
                val innerFlame = Path().apply {
                    moveTo(w * 0.35f, h * 0.94f)
                    cubicTo(w * 0.34f, h * 0.70f, w * 0.44f, h * 0.56f, w * 0.51f, h * 0.44f)
                    cubicTo(w * 0.58f, h * 0.58f, w * 0.67f, h * 0.70f, w * 0.64f, h * 0.94f)
                    close()
                }
                drawPath(
                    path = innerFlame,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            soundscape.highlightColor.copy(alpha = 0.40f),
                            soundscape.accentColor.copy(alpha = 0.82f),
                            Color(0xFFFFF1CE).copy(alpha = 0.85f)
                        ),
                        startY = h * 0.44f,
                        endY = h * 0.94f
                    )
                )
                // Floating golden embers above the flames
                for (i in 0..11) {
                    val fx = w * (0.24f + (i * 0.17f % 0.54f))
                    val fy = h * (0.14f + (i * 0.19f % 0.52f))
                    drawCircle(
                        color = soundscape.highlightColor.copy(alpha = 0.75f),
                        radius = 2.0f + (i % 3) * 1.4f,
                        center = Offset(fx, fy)
                    )
                }
            }
            Soundscape.FOREST -> {
                // Bright sunlit morning sky
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4F9ED6),
                            Color(0xFF96D4D6),
                            Color(0xFFF3EBC4)
                        ),
                        startY = 0f,
                        endY = h * 0.72f
                    )
                )
                // Warm morning sun glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFFDF0), Color(0x88FFEBA8), Color.Transparent),
                        center = Offset(w * 0.26f, h * 0.22f),
                        radius = w * 0.22f
                    ),
                    radius = w * 0.22f,
                    center = Offset(w * 0.26f, h * 0.22f)
                )

                val canopy = Path().apply {
                    moveTo(0f, h)
                    cubicTo(w * 0.28f, h * 0.58f, w * 0.62f, h * 0.68f, w, h * 0.54f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = canopy,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF4F9A7C), Color(0xFF246549)),
                        startY = h * 0.54f,
                        endY = h
                    )
                )

                // Layered sunlit evergreen pine tree silhouettes for the Forest card
                val cardTrees = listOf(
                    Triple(0.18f, 0.42f, Color(0xFF397E61)),
                    Triple(0.38f, 0.54f, Color(0xFF236448)),
                    Triple(0.62f, 0.46f, Color(0xFF2D7254)),
                    Triple(0.82f, 0.58f, Color(0xFF174B37))
                )
                for ((xf, hf, treeColor) in cardTrees) {
                    val bx = w * xf
                    val treeH = h * hf
                    val baseY = h * 0.96f
                    val halfW = treeH * 0.26f
                    val treePath = Path().apply {
                        moveTo(bx, baseY - treeH)
                        lineTo(bx + halfW * 0.65f, baseY - treeH * 0.52f)
                        lineTo(bx + halfW * 0.35f, baseY - treeH * 0.52f)
                        lineTo(bx + halfW, baseY)
                        lineTo(bx - halfW, baseY)
                        lineTo(bx - halfW * 0.35f, baseY - treeH * 0.52f)
                        lineTo(bx - halfW * 0.65f, baseY - treeH * 0.52f)
                        close()
                    }
                    drawPath(treePath, treeColor)
                }
            }
            Soundscape.NIGHT -> {
                // Starry midnight sky, luminous moon & sweeping Northern Lights curtain over dark hills
                val auroraMint = Color(0xFF4CF2B2)
                val auroraCyan = Color(0xFF39D2E8)
                val auroraViolet = Color(0xFF9C6BFF)

                // Soft stars
                for (i in 0..18) {
                    val sx = w * ((i * 0.37f + 0.08f) % 0.90f)
                    val sy = h * ((i * 0.29f + 0.06f) % 0.62f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.48f + (i % 4) * 0.12f),
                        radius = 1.2f + (i % 2) * 1.0f,
                        center = Offset(sx, sy)
                    )
                }

                // Glowing moon tucked in upper right
                val moonCenter = Offset(w * 0.78f, h * 0.23f)
                val moonR = w.coerceAtMost(h) * 0.075f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(soundscape.highlightColor.copy(alpha = 0.45f), Color.Transparent),
                        center = moonCenter,
                        radius = moonR * 2.6f
                    ),
                    radius = moonR * 2.6f,
                    center = moonCenter
                )
                drawCircle(
                    color = soundscape.highlightColor.copy(alpha = 0.92f),
                    radius = moonR,
                    center = moonCenter
                )

                // Sweeping vertical aurora curtains curving across the card sky
                val cols = 28
                val colW = (w * 0.94f) / cols.toFloat()
                for (i in 0..cols) {
                    val u = i.toFloat() / cols.toFloat()
                    val x = w * 0.03f + u * w * 0.94f
                    val env = kotlin.math.sin(u * kotlin.math.PI.toFloat()).coerceIn(0f, 1f)
                    val wave = kotlin.math.sin(u * 5.8 + 0.6).toFloat() * h * 0.06f
                    val bottomY = h * 0.56f - env * h * 0.08f + wave
                    val topY = (bottomY - h * (0.28f + 0.12f * kotlin.math.cos(u * 9.0).toFloat())).coerceAtLeast(h * 0.05f)
                    val alpha = env * 0.58f
                    drawLine(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.28f to auroraViolet.copy(alpha = alpha * 0.55f),
                            0.62f to auroraCyan.copy(alpha = alpha * 0.85f),
                            0.90f to auroraMint.copy(alpha = alpha),
                            1.0f to Color.Transparent,
                            startY = topY,
                            endY = bottomY
                        ),
                        start = Offset(x + (u - 0.5f) * w * 0.06f, topY),
                        end = Offset(x, bottomY),
                        strokeWidth = colW * 1.9f,
                        cap = StrokeCap.Round
                    )
                }

                // Dark arctic hill silhouette at bottom of card
                val hill = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.78f)
                    cubicTo(w * 0.30f, h * 0.68f, w * 0.64f, h * 0.84f, w, h * 0.72f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = hill,
                    color = soundscape.deepBackground.copy(alpha = 0.88f)
                )
            }
            Soundscape.OCEAN -> {
                // Golden-hour coastal sunset sky + turquoise sea + molten gold reflection path
                val horizonY = h * 0.48f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1A2A4B),
                            Color(0xFF623F64),
                            Color(0xFFD6735E),
                            Color(0xFFF9C882)
                        ),
                        startY = 0f,
                        endY = horizonY
                    ),
                    topLeft = Offset.Zero,
                    size = androidx.compose.ui.geometry.Size(w, horizonY + 1f)
                )
                val sunR = w.coerceAtMost(h) * 0.11f
                val sunCenter = Offset(w * 0.50f, horizonY - sunR * 0.65f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xAAFFE29B), Color(0x44F4976C), Color.Transparent),
                        center = sunCenter,
                        radius = sunR * 3.0f
                    ),
                    radius = sunR * 3.0f,
                    center = sunCenter
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFFCEB), Color(0xFFFFDF8E), Color(0xFFF6995C)),
                        center = sunCenter,
                        radius = sunR * 1.1f
                    ),
                    radius = sunR,
                    center = sunCenter
                )
                // Turquoise-teal sea below horizon
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF226F80), Color(0xFF113950), Color(0xFF0E2133)),
                        startY = horizonY,
                        endY = h
                    ),
                    topLeft = Offset(0f, horizonY),
                    size = androidx.compose.ui.geometry.Size(w, h - horizonY)
                )
                drawLine(
                    color = Color(0xFFFFE9B3).copy(alpha = 0.72f),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = 1.8f
                )
                // Molten gold reflection path
                for (r in 0..6) {
                    val frac = r / 6f
                    val ry = horizonY + (h * 0.40f) * frac + 6f
                    val halfSpan = w * (0.045f + frac * 0.17f)
                    drawLine(
                        color = Color(0xFFFFDF96).copy(alpha = 0.72f - frac * 0.28f),
                        start = Offset(w * 0.50f - halfSpan, ry),
                        end = Offset(w * 0.50f + halfSpan, ry),
                        strokeWidth = 2.2f + frac * 1.4f,
                        cap = StrokeCap.Round
                    )
                }
            }
            Soundscape.THUNDERSTORM -> {
                val bolt = Path().apply {
                    moveTo(w * 0.68f, h * 0.14f)
                    lineTo(w * 0.59f, h * 0.38f)
                    lineTo(w * 0.66f, h * 0.40f)
                    lineTo(w * 0.55f, h * 0.62f)
                }
                drawPath(
                    path = bolt,
                    color = soundscape.highlightColor.copy(alpha = 0.54f),
                    style = Stroke(width = 3.0f, cap = StrokeCap.Round)
                )
                for (i in 0..20) {
                    val rx = w * ((i * 0.17f + 0.05f) % 0.94f)
                    val ry = h * ((i * 0.27f + 0.04f) % 0.78f)
                    val len = 18f + (i % 4) * 10f
                    drawLine(
                        color = soundscape.highlightColor.copy(alpha = 0.44f),
                        start = Offset(rx, ry),
                        end = Offset(rx + len * 0.16f, ry + len),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                }
            }
            Soundscape.WATERFALL -> {
                val lipY = h * 0.24f
                val poolY = h * 0.75f

                // Feathered tapered waterfall cascade pouring over the central saddle
                val cascade = Path().apply {
                    moveTo(w * 0.37f, lipY)
                    cubicTo(w * 0.44f, lipY + h * 0.03f, w * 0.56f, lipY + h * 0.03f, w * 0.63f, lipY)
                    lineTo(w * 0.67f, poolY)
                    lineTo(w * 0.33f, poolY)
                    close()
                }
                drawPath(
                    path = cascade,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            soundscape.accentColor.copy(alpha = 0.48f),
                            soundscape.highlightColor.copy(alpha = 0.72f),
                            soundscape.accentColor.copy(alpha = 0.48f),
                            Color.Transparent
                        ),
                        startX = w * 0.33f,
                        endX = w * 0.67f
                    )
                )
                for (i in 0..3) {
                    val fx = w * (0.42f + i * 0.055f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.48f),
                        start = Offset(fx, lipY + h * 0.02f),
                        end = Offset(fx, poolY - h * 0.02f),
                        strokeWidth = 2.0f,
                        cap = StrokeCap.Round
                    )
                }

                // Foreground curved mossy canyon hills cleanly framing the waterfall flanks
                val leftCliff = Path().apply {
                    moveTo(0f, h * 0.12f)
                    cubicTo(w * 0.16f, h * 0.12f, w * 0.28f, h * 0.18f, w * 0.375f, lipY)
                    cubicTo(w * 0.35f, h * 0.48f, w * 0.33f, h * 0.64f, w * 0.26f, poolY + h * 0.03f)
                    lineTo(0f, poolY + h * 0.05f)
                    close()
                }
                val rightCliff = Path().apply {
                    moveTo(w, h * 0.10f)
                    cubicTo(w * 0.84f, h * 0.11f, w * 0.72f, h * 0.18f, w * 0.625f, lipY)
                    cubicTo(w * 0.65f, h * 0.48f, w * 0.67f, h * 0.64f, w * 0.74f, poolY + h * 0.03f)
                    lineTo(w, poolY + h * 0.05f)
                    close()
                }
                drawPath(leftCliff, soundscape.deepBackground.copy(alpha = 0.84f))
                drawPath(rightCliff, soundscape.deepBackground.copy(alpha = 0.84f))

                // Moss crowns & hanging cliff vines
                drawOval(
                    color = Color(0xFF2E8560).copy(alpha = 0.72f),
                    topLeft = Offset(w * 0.04f, h * 0.09f),
                    size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.08f)
                )
                drawOval(
                    color = Color(0xFF2E8560).copy(alpha = 0.72f),
                    topLeft = Offset(w * 0.72f, h * 0.08f),
                    size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.08f)
                )
                drawLine(
                    color = Color(0xFF3FA074).copy(alpha = 0.82f),
                    start = Offset(w * 0.30f, h * 0.19f),
                    end = Offset(w * 0.31f, h * 0.44f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF3FA074).copy(alpha = 0.82f),
                    start = Offset(w * 0.70f, h * 0.19f),
                    end = Offset(w * 0.69f, h * 0.43f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )

                // Plunge-pool mist glow & wet shoreline boulders
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(soundscape.highlightColor.copy(alpha = 0.56f), Color.Transparent),
                        center = Offset(w * 0.50f, poolY),
                        radius = w * 0.28f
                    ),
                    radius = w * 0.28f,
                    center = Offset(w * 0.50f, poolY)
                )
                drawOval(
                    color = Color(0xFF0A241E).copy(alpha = 0.90f),
                    topLeft = Offset(w * 0.16f, poolY + h * 0.03f),
                    size = androidx.compose.ui.geometry.Size(w * 0.13f, h * 0.07f)
                )
                drawOval(
                    color = Color(0xFF0A241E).copy(alpha = 0.90f),
                    topLeft = Offset(w * 0.71f, poolY + h * 0.02f),
                    size = androidx.compose.ui.geometry.Size(w * 0.14f, h * 0.075f)
                )
                drawOval(
                    color = soundscape.highlightColor.copy(alpha = 0.40f),
                    topLeft = Offset(w * 0.24f, poolY),
                    size = androidx.compose.ui.geometry.Size(w * 0.52f, h * 0.12f),
                    style = Stroke(width = 1.8f)
                )
            }
            Soundscape.SOFT_NOISE -> {
                // Flowing diagonal champagne silk-mesh strands + frosted 3D pearl orb
                val orbCenter = Offset(w * 0.50f, h * 0.46f)
                val orbR = w.coerceAtMost(h) * 0.20f

                for (i in 0..6) {
                    val norm = (i / 6f) * 2f - 1f
                    val silk = Path().apply {
                        moveTo(-w * 0.06f, h * (0.76f + norm * 0.14f))
                        cubicTo(
                            w * 0.32f, h * (0.58f + norm * 0.22f),
                            w * 0.68f, h * (0.42f - norm * 0.16f),
                            w * 1.06f, h * (0.24f + norm * 0.12f)
                        )
                    }
                    drawPath(
                        path = silk,
                        color = if (i % 2 == 0) Color.White.copy(alpha = 0.36f) else soundscape.highlightColor.copy(alpha = 0.44f),
                        style = Stroke(width = 1.6f + (1f - kotlin.math.abs(norm)) * 1.2f, cap = StrokeCap.Round)
                    )
                }

                // 3D frosted pearl sphere with crisp glass rim
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFFBF6).copy(alpha = 0.90f),
                            soundscape.highlightColor.copy(alpha = 0.64f),
                            soundscape.accentColor.copy(alpha = 0.28f)
                        ),
                        center = Offset(orbCenter.x - orbR * 0.26f, orbCenter.y - orbR * 0.26f),
                        radius = orbR * 1.25f
                    ),
                    radius = orbR,
                    center = orbCenter
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.52f),
                    radius = orbR,
                    center = orbCenter,
                    style = Stroke(width = 1.8f)
                )
            }
            Soundscape.CITY_NIGHT -> {
                // Subtle Cyberpunk architectural skyline with varied crowns, spire & lit window grids
                val warmWindow = Color(0xFFFFD8A8)
                val towers = listOf(
                    Triple(0.07f, 0.13f, 0.36f),
                    Triple(0.23f, 0.12f, 0.50f),
                    Triple(0.39f, 0.14f, 0.43f),
                    Triple(0.57f, 0.12f, 0.55f),
                    Triple(0.73f, 0.15f, 0.39f)
                )
                for ((idx, t) in towers.withIndex()) {
                    val (xf, wf, hf) = t
                    val tx = w * xf
                    val tw = w * wf
                    val th = h * hf
                    val topY = h * (0.94f - hf)
                    val tint = if (idx % 2 == 0) soundscape.accentColor else soundscape.highlightColor

                    drawRect(
                        color = soundscape.deepBackground.copy(alpha = 0.78f),
                        topLeft = Offset(tx, topY),
                        size = androidx.compose.ui.geometry.Size(tw, h - topY)
                    )
                    // Subtle darker right side facet
                    drawRect(
                        color = Color(0xFF040610).copy(alpha = 0.38f),
                        topLeft = Offset(tx + tw * 0.76f, topY),
                        size = androidx.compose.ui.geometry.Size(tw * 0.24f, h - topY)
                    )
                    // Stepped crown or rooftop spire
                    if (idx == 1 || idx == 3) {
                        val cw = tw * 0.56f
                        val ch = th * 0.11f
                        drawRect(
                            color = soundscape.deepBackground.copy(alpha = 0.82f),
                            topLeft = Offset(tx + (tw - cw) * 0.5f, topY - ch),
                            size = androidx.compose.ui.geometry.Size(cw, ch)
                        )
                        val sx = tx + tw * 0.5f
                        val sy = topY - ch - th * 0.16f
                        drawLine(
                            color = tint.copy(alpha = 0.55f),
                            start = Offset(sx, topY - ch),
                            end = Offset(sx, sy),
                            strokeWidth = 1.6f
                        )
                        // Crimson rooftop aviation beacon
                        drawCircle(
                            color = Color(0xFFFF2A3C).copy(alpha = 0.34f),
                            radius = 5.4f,
                            center = Offset(sx, sy)
                        )
                        drawCircle(
                            color = Color(0xFFFF4052).copy(alpha = 0.95f),
                            radius = 2.2f,
                            center = Offset(sx, sy)
                        )
                    } else if (idx == 2) {
                        val cw = tw * 0.65f
                        val ch = th * 0.09f
                        drawRect(
                            color = soundscape.deepBackground.copy(alpha = 0.80f),
                            topLeft = Offset(tx + (tw - cw) * 0.4f, topY - ch),
                            size = androidx.compose.ui.geometry.Size(cw, ch)
                        )
                        // Subtle crimson neon crown bar & vertical facade accent
                        drawLine(
                            color = Color(0xFFE5243B).copy(alpha = 0.82f),
                            start = Offset(tx + (tw - cw) * 0.4f, topY - ch + 1f),
                            end = Offset(tx + (tw - cw) * 0.4f + cw, topY - ch + 1f),
                            strokeWidth = 2.0f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFE5243B).copy(alpha = 0.72f),
                            start = Offset(tx + tw * 0.70f, topY + th * 0.14f),
                            end = Offset(tx + tw * 0.70f, topY + th * 0.48f),
                            strokeWidth = 2.0f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Left corner rim highlight
                    drawLine(
                        color = tint.copy(alpha = 0.50f),
                        start = Offset(tx + 1.4f, topY),
                        end = Offset(tx + 1.4f, h * 0.86f),
                        strokeWidth = 1.8f
                    )
                    // Sparse lit window panes
                    for (r in 0..4) {
                        val wy = topY + th * (0.14f + r * 0.15f)
                        for (c in 0..2) {
                            val hash = idx * 17 + r * 7 + c * 5
                            if (hash % 3 == 0) continue
                            val wx = tx + tw * (0.14f + c * 0.20f)
                            val wColor = if (hash % 5 == 0) warmWindow else tint
                            drawRect(
                                color = wColor.copy(alpha = 0.45f),
                                topLeft = Offset(wx, wy),
                                size = androidx.compose.ui.geometry.Size(tw * 0.12f, 2.2f)
                            )
                        }
                    }
                }
                // Soft blurred cyan & rose bokeh orbs
                drawCircle(
                    color = soundscape.accentColor.copy(alpha = 0.30f),
                    radius = w * 0.09f,
                    center = Offset(w * 0.24f, h * 0.28f)
                )
                drawCircle(
                    color = soundscape.highlightColor.copy(alpha = 0.28f),
                    radius = w * 0.11f,
                    center = Offset(w * 0.76f, h * 0.32f)
                )
            }
            Soundscape.DARK_NOISE -> {
                // Obsidian-plum cosmic eclipse with glowing corona & tilted orbital nebula arcs
                val center = Offset(w * 0.52f, h * 0.46f)
                val coreR = w.coerceAtMost(h) * 0.21f
                // Corona halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            soundscape.highlightColor.copy(alpha = 0.58f),
                            soundscape.accentColor.copy(alpha = 0.32f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = coreR * 2.2f
                    ),
                    radius = coreR * 2.2f,
                    center = center
                )
                // Tilted elliptical orbital arcs
                for (i in 0..2) {
                    val rx = coreR * (1.55f + i * 0.48f)
                    val ry = rx * 0.36f
                    val arcPath = Path()
                    val tilt = -0.34f + i * 0.08f
                    for (k in 0..28) {
                        val a = -0.5f + (k / 28f) * 4.2f
                        val lx = kotlin.math.cos(a) * rx
                        val ly = kotlin.math.sin(a) * ry
                        val px = center.x + lx * kotlin.math.cos(tilt) - ly * kotlin.math.sin(tilt)
                        val py = center.y + lx * kotlin.math.sin(tilt) + ly * kotlin.math.cos(tilt)
                        if (k == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                    }
                    drawPath(
                        path = arcPath,
                        color = soundscape.accentColor.copy(alpha = 0.50f - i * 0.11f),
                        style = Stroke(width = 2.0f - i * 0.3f, cap = StrokeCap.Round)
                    )
                }
                // Matte obsidian eclipse core
                drawCircle(
                    color = Color(0xFF0A0510),
                    radius = coreR,
                    center = center
                )
                // Luminous rim crescent
                drawArc(
                    color = soundscape.highlightColor.copy(alpha = 0.85f),
                    startAngle = -140f,
                    sweepAngle = 125f,
                    useCenter = false,
                    topLeft = Offset(center.x - coreR, center.y - coreR),
                    size = androidx.compose.ui.geometry.Size(coreR * 2f, coreR * 2f),
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }
            Soundscape.WINTER_WIND -> {
                // Crisp sunlit daytime winter alpine sky
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF3E7EC2),
                            Color(0xFF83BFE8),
                            Color(0xFFD8EFFD)
                        ),
                        startY = 0f,
                        endY = h * 0.72f
                    )
                )
                // Pale winter sun
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.92f), Color(0x66FFF8E6), Color.Transparent),
                        center = Offset(w * 0.24f, h * 0.22f),
                        radius = w * 0.18f
                    ),
                    radius = w * 0.18f,
                    center = Offset(w * 0.24f, h * 0.22f)
                )

                // Layered daytime snow-capped alpine peaks
                val backPeak = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.16f, h * 0.44f)
                    lineTo(w * 0.38f, h * 0.58f)
                    lineTo(w * 0.64f, h * 0.33f)
                    lineTo(w * 0.90f, h * 0.55f)
                    lineTo(w, h * 0.46f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = backPeak,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF5D92BD), Color(0xFF284D72)),
                        startY = h * 0.33f,
                        endY = h
                    )
                )

                val snowCap = Path().apply {
                    moveTo(w * 0.64f, h * 0.33f)
                    lineTo(w * 0.45f, h * 0.57f)
                    lineTo(w * 0.60f, h * 0.49f)
                    lineTo(w * 0.73f, h * 0.50f)
                    close()
                }
                drawPath(snowCap, Color.White.copy(alpha = 0.86f))

                val leftSnow = Path().apply {
                    moveTo(w * 0.16f, h * 0.44f)
                    lineTo(w * 0.02f, h * 0.68f)
                    lineTo(w * 0.19f, h * 0.56f)
                    close()
                }
                drawPath(leftSnow, Color.White.copy(alpha = 0.78f))

                for (i in 0..1) {
                    val y = h * (0.42f + i * 0.18f)
                    val wind = Path().apply {
                        moveTo(w * 0.08f, y)
                        cubicTo(w * 0.38f, y - 10f, w * 0.64f, y + 8f, w * 0.92f, y - 6f)
                    }
                    drawPath(
                        path = wind,
                        color = Color.White.copy(alpha = 0.44f),
                        style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                    )
                }
                for (i in 0..14) {
                    val sx = w * ((i * 0.29f + 0.07f) % 0.88f)
                    val sy = h * ((i * 0.31f + 0.08f) % 0.72f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.82f),
                        radius = 1.6f + (i % 3) * 0.9f,
                        center = Offset(sx, sy)
                    )
                }
            }
            Soundscape.RESONANCE -> {
                val c = Offset(w * 0.56f, h * 0.44f)
                for (ring in 1..4) {
                    drawCircle(
                        color = soundscape.highlightColor.copy(alpha = 0.55f - ring * 0.10f),
                        radius = w.coerceAtMost(h) * (0.11f * ring),
                        center = c,
                        style = Stroke(width = 2.2f)
                    )
                }
            }
            Soundscape.NIGHT_TRAIN -> {
                // Starry twilight sky & soft moonlit halo
                for (i in 0..16) {
                    val sx = w * ((i * 0.31f + 0.06f) % 0.90f)
                    val sy = h * ((i * 0.23f + 0.06f) % 0.44f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.42f + (i % 4) * 0.12f),
                        radius = 1.1f + (i % 2) * 0.85f,
                        center = Offset(sx, sy)
                    )
                }
                val moonCenter = Offset(w * 0.80f, h * 0.21f)
                val moonR = w.coerceAtMost(h) * 0.068f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(soundscape.highlightColor.copy(alpha = 0.42f), Color.Transparent),
                        center = moonCenter,
                        radius = moonR * 2.8f
                    ),
                    radius = moonR * 2.8f,
                    center = moonCenter
                )
                drawCircle(
                    color = soundscape.highlightColor.copy(alpha = 0.90f),
                    radius = moonR,
                    center = moonCenter
                )

                // Distant twilight countryside hills with gabled cottage & grain silo
                val hills = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.62f)
                    cubicTo(w * 0.24f, h * 0.54f, w * 0.52f, h * 0.65f, w * 0.78f, h * 0.57f)
                    cubicTo(w * 0.88f, h * 0.54f, w * 0.95f, h * 0.58f, w, h * 0.60f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = hills,
                    brush = Brush.verticalGradient(
                        colors = listOf(soundscape.secondaryColor.copy(alpha = 0.86f), soundscape.deepBackground),
                        startY = h * 0.54f,
                        endY = h
                    )
                )

                // Small rural cottage & grain silo silhouette on the left hillside
                val villageDark = Color(0xFF0A0E1B).copy(alpha = 0.88f)
                val cx = w * 0.14f
                val cy = h * 0.61f
                val cw = w * 0.085f
                val ch = h * 0.095f
                val cottage = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx, cy - ch * 0.62f)
                    lineTo(cx + cw * 0.5f, cy - ch)
                    lineTo(cx + cw, cy - ch * 0.62f)
                    lineTo(cx + cw, cy)
                    close()
                }
                drawPath(cottage, villageDark)
                drawRect(
                    color = soundscape.highlightColor.copy(alpha = 0.82f),
                    topLeft = Offset(cx + cw * 0.30f, cy - ch * 0.46f),
                    size = androidx.compose.ui.geometry.Size(cw * 0.18f, ch * 0.24f)
                )
                drawRect(
                    color = soundscape.highlightColor.copy(alpha = 0.65f),
                    topLeft = Offset(cx + cw * 0.56f, cy - ch * 0.46f),
                    size = androidx.compose.ui.geometry.Size(cw * 0.18f, ch * 0.24f)
                )
                // Adjacent domed silo
                val sx = cx + cw + w * 0.012f
                val sw = cw * 0.36f
                val sh = ch * 1.25f
                drawRect(
                    color = villageDark,
                    topLeft = Offset(sx, cy - sh * 0.82f),
                    size = androidx.compose.ui.geometry.Size(sw, sh * 0.82f)
                )
                drawArc(
                    color = villageDark,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(sx, cy - sh),
                    size = androidx.compose.ui.geometry.Size(sw, sh * 0.36f)
                )

                // Overhead railway catenary wire & trackside telegraph poles
                val wireY = h * 0.39f
                val wirePath = Path().apply {
                    moveTo(0f, wireY)
                    cubicTo(w * 0.33f, wireY + h * 0.032f, w * 0.66f, wireY + h * 0.032f, w, wireY)
                }
                drawPath(
                    path = wirePath,
                    color = soundscape.highlightColor.copy(alpha = 0.24f),
                    style = Stroke(width = 1.2f)
                )
                val poleColor = Color(0xFF070A14).copy(alpha = 0.86f)
                for (pxFrac in listOf(0.28f, 0.70f)) {
                    val px = w * pxFrac
                    val pTop = h * 0.34f
                    drawLine(poleColor, Offset(px, pTop), Offset(px, h * 0.72f), strokeWidth = 2.8f)
                    drawLine(poleColor, Offset(px - 8f, pTop + 8f), Offset(px + 8f, pTop + 8f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                    drawLine(poleColor, Offset(px - 6f, pTop + 15f), Offset(px + 6f, pTop + 15f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                }

                // Sweeping golden locomotive headlight beam ahead of the train
                val trackY = h * 0.70f
                val trainFrontX = w * 0.76f
                val beamPath = Path().apply {
                    moveTo(trainFrontX, trackY - h * 0.055f)
                    lineTo(w * 1.02f, trackY - h * 0.14f)
                    lineTo(w * 1.02f, trackY + h * 0.02f)
                    close()
                }
                drawPath(
                    path = beamPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            soundscape.highlightColor.copy(alpha = 0.44f),
                            soundscape.accentColor.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        startX = trainFrontX,
                        endX = w
                    )
                )

                // Sleek silhouetted passenger sleeper train gliding along the embankment
                val trainTop = trackY - h * 0.115f
                val trainH = h * 0.115f
                val trainBody = Path().apply {
                    moveTo(0f, trackY)
                    lineTo(0f, trainTop)
                    lineTo(trainFrontX - w * 0.04f, trainTop)
                    cubicTo(trainFrontX + w * 0.01f, trainTop, trainFrontX + w * 0.015f, trackY - trainH * 0.35f, trainFrontX, trackY)
                    close()
                }
                drawPath(trainBody, Color(0xFF0A1022).copy(alpha = 0.96f))

                // Warm lit sleeper carriage windows & soft amber glow along the train
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(soundscape.accentColor.copy(alpha = 0.24f), Color.Transparent),
                        startY = trackY,
                        endY = trackY + h * 0.07f
                    ),
                    topLeft = Offset(0f, trackY),
                    size = androidx.compose.ui.geometry.Size(trainFrontX, h * 0.07f)
                )
                val winY = trainTop + trainH * 0.28f
                val winH = trainH * 0.36f
                val winW = w * 0.048f
                for (car in 0..2) {
                    val carStart = w * (0.03f + car * 0.24f)
                    val winCount = if (car == 2) 2 else 3
                    for (k in 0 until winCount) {
                        val wx = carStart + k * (winW + w * 0.018f)
                        if (wx + winW > trainFrontX - w * 0.05f) break
                        drawRect(
                            color = soundscape.highlightColor.copy(alpha = if ((car + k) % 3 == 0) 0.92f else 0.72f),
                            topLeft = Offset(wx, winY),
                            size = androidx.compose.ui.geometry.Size(winW, winH)
                        )
                    }
                }
                // Bright locomotive headlight lamp
                drawCircle(
                    color = Color.White.copy(alpha = 0.94f),
                    radius = 2.6f,
                    center = Offset(trainFrontX - 1.5f, trackY - trainH * 0.45f)
                )

                // Subtle ruby-red rear marker lantern on the trailing sleeper car
                val tailLamp = Offset(w * 0.018f, trackY - trainH * 0.44f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFF2A3B).copy(alpha = 0.52f), Color.Transparent),
                        center = tailLamp,
                        radius = 9f
                    ),
                    radius = 9f,
                    center = tailLamp
                )
                drawCircle(
                    color = Color(0xFFFF3848).copy(alpha = 0.95f),
                    radius = 2.1f,
                    center = tailLamp
                )

                // Distant trackside railway signal mast ahead of the locomotive with crimson lamp
                val sigX = w * 0.89f
                val sigTopY = trackY - h * 0.16f
                drawLine(
                    color = Color(0xFF070A14).copy(alpha = 0.90f),
                    start = Offset(sigX, sigTopY),
                    end = Offset(sigX, trackY),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
                val sigLamp = Offset(sigX, sigTopY + 3f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFF2A3B).copy(alpha = 0.48f), Color.Transparent),
                        center = sigLamp,
                        radius = 8.5f
                    ),
                    radius = 8.5f,
                    center = sigLamp
                )
                drawCircle(
                    color = Color(0xFFFF3848).copy(alpha = 0.95f),
                    radius = 2.2f,
                    center = sigLamp
                )

                // Dark railway embankment & twin subtle steel rail highlights
                drawRect(
                    color = soundscape.deepBackground.copy(alpha = 0.94f),
                    topLeft = Offset(0f, trackY),
                    size = androidx.compose.ui.geometry.Size(w, h - trackY)
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            soundscape.accentColor.copy(alpha = 0.20f),
                            soundscape.highlightColor.copy(alpha = 0.56f),
                            soundscape.accentColor.copy(alpha = 0.24f)
                        )
                    ),
                    start = Offset(0f, trackY + 1.5f),
                    end = Offset(w, trackY + 1.5f),
                    strokeWidth = 1.8f
                )

                // Subtle passing tungsten lantern motion streaks along the lower track
                for (i in 0..1) {
                    val ly = trackY + h * (0.06f + i * 0.06f)
                    val sx2 = w * (0.12f + i * 0.36f)
                    val len = w * 0.28f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, soundscape.accentColor.copy(alpha = 0.52f), Color.Transparent),
                            startX = sx2,
                            endX = sx2 + len
                        ),
                        start = Offset(sx2, ly),
                        end = Offset(sx2 + len, ly),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Bottom readability scrim
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.12f),
                    Color.Black.copy(alpha = 0.62f)
                ),
                startY = h * 0.35f,
                endY = h
            )
        )
    }
}
