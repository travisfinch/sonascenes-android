package com.soundscapes.app.audio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import com.soundscapes.app.model.Soundscape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders lightweight 256x256 per-scene album artwork bitmaps for Android's media pill,
 * lock-screen player, and automatic Material You palette tinting.
 */
object SoundscapeMediaArtwork {

    private const val SIZE = 256

    @Volatile
    private var cachedKey: Pair<Soundscape, Soundscape?>? = null

    @Volatile
    private var cachedBitmap: Bitmap? = null

    fun getOrCreate(primary: Soundscape, secondary: Soundscape?): Bitmap {
        val key = primary to secondary?.takeIf { it != primary }
        val existing = cachedBitmap
        if (cachedKey == key && existing != null && !existing.isRecycled) {
            return existing
        }
        val rendered = renderBitmap(primary, key.second)
        cachedKey = key
        cachedBitmap = rendered
        return rendered
    }

    private fun renderBitmap(s: Soundscape, secondary: Soundscape?): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = SIZE.toFloat()
        val h = SIZE.toFloat()

        val primary = s.primaryColor.toArgb()
        val sec = s.secondaryColor.toArgb()
        val accent = s.accentColor.toArgb()
        val deep = s.deepBackground.toArgb()
        val highlight = s.highlightColor.toArgb()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Base atmospheric gradient matching each scene's palette
        paint.shader = LinearGradient(
            0f, 0f, w * 0.25f, h,
            intArrayOf(primary, sec, deep),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Signature motif per scene
        when (s) {
            Soundscape.FIREPLACE -> drawFireplaceArt(canvas, w, h, primary, accent, highlight, paint)
            Soundscape.FOREST -> drawForestArt(canvas, w, h, paint)
            Soundscape.NIGHT -> drawAuroraArt(canvas, w, h, deep, highlight, paint)
            Soundscape.OCEAN -> drawOceanArt(canvas, w, h, paint)
            Soundscape.THUNDERSTORM -> drawThunderstormArt(canvas, w, h, accent, highlight, deep, paint)
            Soundscape.WATERFALL -> drawWaterfallArt(canvas, w, h, accent, highlight, deep, paint)
            Soundscape.WINTER_WIND -> drawWinterWindArt(canvas, w, h, paint)
            Soundscape.CITY_NIGHT -> drawCityNightArt(canvas, w, h, accent, highlight, deep, paint)
            Soundscape.NIGHT_TRAIN -> drawNightTrainArt(canvas, w, h, accent, highlight, deep, paint)
            Soundscape.SOFT_NOISE -> drawSoftNoiseArt(canvas, w, h, primary, accent, highlight, paint)
            Soundscape.DARK_NOISE -> drawDarkNoiseArt(canvas, w, h, accent, highlight, deep, paint)
            Soundscape.RESONANCE -> drawResonanceArt(canvas, w, h, accent, highlight, paint)
        }

        // Subtle secondary blend corner glow when two sounds are layered
        if (secondary != null) {
            val blendAccent = secondary.accentColor.toArgb()
            paint.shader = RadialGradient(
                w * 0.86f, h * 0.16f, w * 0.48f,
                intArrayOf(withAlpha(blendAccent, 175), withAlpha(blendAccent, 55), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        }

        return bitmap
    }

    private fun drawFireplaceArt(
        canvas: Canvas, w: Float, h: Float,
        primary: Int, accent: Int, highlight: Int, paint: Paint
    ) {
        drawGlow(canvas, w * 0.50f, h * 0.72f, w * 0.58f, primary, 185, paint)
        drawGlow(canvas, w * 0.50f, h * 0.68f, w * 0.36f, accent, 155, paint)

        fun flame(cx: Float, halfW: Float, height: Float, topColor: Int, botColor: Int) {
            val baseY = h * 0.94f
            val tipY = baseY - height
            val p = Path().apply {
                moveTo(cx - halfW, baseY)
                cubicTo(cx - halfW * 1.15f, baseY - height * 0.32f, cx - halfW * 0.38f, baseY - height * 0.70f, cx, tipY)
                cubicTo(cx + halfW * 0.38f, baseY - height * 0.68f, cx + halfW * 1.15f, baseY - height * 0.30f, cx + halfW, baseY)
                close()
            }
            paint.shader = LinearGradient(cx, tipY, cx, baseY, topColor, botColor, Shader.TileMode.CLAMP)
            canvas.drawPath(p, paint)
            paint.shader = null
        }

        flame(w * 0.35f, w * 0.16f, h * 0.52f, withAlpha(primary, 35), withAlpha(0xFF9C2511.toInt(), 230))
        flame(w * 0.65f, w * 0.16f, h * 0.50f, withAlpha(primary, 35), withAlpha(0xFF9C2511.toInt(), 230))
        flame(w * 0.50f, w * 0.22f, h * 0.68f, withAlpha(accent, 45), withAlpha(primary, 240))
        flame(w * 0.50f, w * 0.13f, h * 0.44f, withAlpha(highlight, 80), withAlpha(0xFFFFF4D6.toInt(), 235))

        paint.color = withAlpha(highlight, 220)
        val embers = listOf(0.32f to 0.28f, 0.47f to 0.18f, 0.63f to 0.26f, 0.54f to 0.34f, 0.38f to 0.40f)
        for ((ex, ey) in embers) {
            canvas.drawCircle(w * ex, h * ey, 3.2f, paint)
        }
    }

    private fun drawForestArt(canvas: Canvas, w: Float, h: Float, paint: Paint) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.72f,
            intArrayOf(0xFF4F9ED6.toInt(), 0xFF8FD0D8.toInt(), 0xFFF6ECC8.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        drawGlow(canvas, w * 0.28f, h * 0.22f, w * 0.32f, 0xFFFFF7D6.toInt(), 215, paint)
        paint.color = 0xFFFFFDF0.toInt()
        canvas.drawCircle(w * 0.28f, h * 0.22f, w * 0.085f, paint)

        fun pine(cx: Float, baseY: Float, treeH: Float, color: Int) {
            paint.color = color
            val bw = treeH * 0.44f
            for (tier in 0..2) {
                val frac = tier / 3f
                val ty = baseY - treeH * (1f - frac * 0.44f)
                val by = baseY - treeH * (0.48f - frac * 0.24f)
                val tw = bw * (0.46f + frac * 0.32f)
                val path = Path().apply {
                    moveTo(cx, ty)
                    lineTo(cx + tw, by)
                    lineTo(cx - tw, by)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            canvas.drawRect(cx - bw * 0.08f, baseY - treeH * 0.22f, cx + bw * 0.08f, baseY, paint)
        }

        pine(w * 0.18f, h * 0.96f, h * 0.52f, 0xFF287354.toInt())
        pine(w * 0.44f, h * 0.96f, h * 0.46f, 0xFF338764.toInt())
        pine(w * 0.68f, h * 0.98f, h * 0.56f, 0xFF1F6145.toInt())
        pine(w * 0.88f, h * 1.00f, h * 0.60f, 0xFF144634.toInt())
    }

    private fun drawAuroraArt(canvas: Canvas, w: Float, h: Float, deep: Int, highlight: Int, paint: Paint) {
        paint.color = withAlpha(highlight, 200)
        for (i in 0..14) {
            val sx = w * ((i * 0.37f + 0.08f) % 0.88f)
            val sy = h * ((i * 0.29f + 0.07f) % 0.55f)
            canvas.drawCircle(sx, sy, if (i % 3 == 0) 2.3f else 1.5f, paint)
        }

        // Glowing moon
        drawGlow(canvas, w * 0.78f, h * 0.24f, w * 0.20f, highlight, 120, paint)
        paint.color = withAlpha(highlight, 235)
        canvas.drawCircle(w * 0.78f, h * 0.24f, w * 0.068f, paint)

        // Sweeping emerald -> cyan -> violet Northern Lights curtain
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val cols = 28
        val step = (w * 0.94f) / cols
        paint.strokeWidth = step * 1.9f
        for (i in 0..cols) {
            val u = i.toFloat() / cols
            val x = w * 0.03f + u * w * 0.94f
            val env = sin(u * PI).toFloat().coerceIn(0f, 1f)
            val wave = sin(u * 5.8 + 0.6).toFloat() * h * 0.07f
            val botY = h * 0.58f - env * h * 0.09f + wave
            val topY = (botY - h * (0.30f + 0.12f * cos(u * 8.5).toFloat())).coerceAtLeast(h * 0.06f)
            val a = (env * 165f).toInt().coerceIn(0, 175)
            paint.shader = LinearGradient(
                x, topY, x, botY,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(0xFF9C6BFF.toInt(), (a * 0.58f).toInt()),
                    withAlpha(0xFF39D2E8.toInt(), (a * 0.85f).toInt()),
                    withAlpha(0xFF4CF2B2.toInt(), a),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.26f, 0.62f, 0.90f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawLine(x + (u - 0.5f) * w * 0.06f, topY, x, botY, paint)
        }
        paint.shader = null
        paint.style = Paint.Style.FILL

        val hill = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.78f)
            cubicTo(w * 0.30f, h * 0.67f, w * 0.66f, h * 0.84f, w, h * 0.72f)
            lineTo(w, h)
            close()
        }
        paint.color = withAlpha(deep, 235)
        canvas.drawPath(hill, paint)
    }

    private fun drawOceanArt(canvas: Canvas, w: Float, h: Float, paint: Paint) {
        val horizonY = h * 0.50f
        paint.shader = LinearGradient(
            0f, 0f, 0f, horizonY,
            intArrayOf(0xFF1A2A4B.toInt(), 0xFF623F64.toInt(), 0xFFD6735E.toInt(), 0xFFF9C882.toInt()),
            floatArrayOf(0f, 0.36f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, horizonY + 1f, paint)
        paint.shader = null

        val sunR = w * 0.13f
        val sunY = horizonY - sunR * 0.55f
        drawGlow(canvas, w * 0.50f, sunY, sunR * 2.8f, 0xFFFFDF8E.toInt(), 170, paint)
        paint.color = 0xFFFFF4C7.toInt()
        canvas.drawCircle(w * 0.50f, sunY, sunR, paint)

        paint.shader = LinearGradient(
            0f, horizonY, 0f, h,
            intArrayOf(0xFF226F80.toInt(), 0xFF113950.toInt(), 0xFF0E2133.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY, w, h, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (r in 0..5) {
            val f = r / 5f
            val ry = horizonY + h * (0.06f + f * 0.36f)
            val half = w * (0.08f + f * 0.22f)
            paint.strokeWidth = 3.5f + f * 2.0f
            paint.color = withAlpha(0xFFFFDF96.toInt(), (200 - f * 75).toInt())
            canvas.drawLine(w * 0.50f - half, ry, w * 0.50f + half, ry, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawThunderstormArt(
        canvas: Canvas, w: Float, h: Float,
        accent: Int, highlight: Int, deep: Int, paint: Paint
    ) {
        drawGlow(canvas, w * 0.52f, h * 0.36f, w * 0.44f, accent, 120, paint)

        // Forked lightning bolt
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.12f)
            lineTo(w * 0.46f, h * 0.42f)
            lineTo(w * 0.55f, h * 0.44f)
            lineTo(w * 0.42f, h * 0.74f)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = withAlpha(accent, 110)
        paint.strokeWidth = 10f
        canvas.drawPath(bolt, paint)
        paint.color = withAlpha(highlight, 245)
        paint.strokeWidth = 3.6f
        canvas.drawPath(bolt, paint)

        // Diagonal rain streaks
        paint.color = withAlpha(highlight, 125)
        paint.strokeWidth = 2.0f
        for (i in 0..11) {
            val rx = w * (0.08f + (i % 6) * 0.17f)
            val ry = h * (0.14f + (i / 6) * 0.38f + (i % 3) * 0.06f)
            canvas.drawLine(rx, ry, rx - 9f, ry + 26f, paint)
        }
        paint.style = Paint.Style.FILL

        paint.color = withAlpha(deep, 220)
        canvas.drawRect(0f, h * 0.78f, w, h, paint)
    }

    private fun drawWaterfallArt(
        canvas: Canvas, w: Float, h: Float,
        accent: Int, highlight: Int, deep: Int, paint: Paint
    ) {
        val lipY = h * 0.22f
        val poolY = h * 0.76f

        val cascade = Path().apply {
            moveTo(w * 0.35f, lipY)
            lineTo(w * 0.65f, lipY)
            lineTo(w * 0.70f, poolY)
            lineTo(w * 0.30f, poolY)
            close()
        }
        paint.shader = LinearGradient(
            w * 0.30f, 0f, w * 0.70f, 0f,
            intArrayOf(Color.TRANSPARENT, withAlpha(accent, 165), withAlpha(highlight, 230), withAlpha(accent, 165), Color.TRANSPARENT),
            floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(cascade, paint)
        paint.shader = null

        val leftCliff = Path().apply {
            moveTo(0f, h * 0.10f)
            cubicTo(w * 0.18f, h * 0.10f, w * 0.28f, h * 0.16f, w * 0.37f, lipY)
            lineTo(w * 0.26f, poolY + h * 0.04f)
            lineTo(0f, poolY + h * 0.06f)
            close()
        }
        val rightCliff = Path().apply {
            moveTo(w, h * 0.10f)
            cubicTo(w * 0.82f, h * 0.10f, w * 0.72f, h * 0.16f, w * 0.63f, lipY)
            lineTo(w * 0.74f, poolY + h * 0.04f)
            lineTo(w, poolY + h * 0.06f)
            close()
        }
        paint.color = withAlpha(deep, 225)
        canvas.drawPath(leftCliff, paint)
        canvas.drawPath(rightCliff, paint)

        paint.color = withAlpha(0xFF2E8560.toInt(), 200)
        canvas.drawOval(RectF(w * 0.02f, h * 0.06f, w * 0.32f, h * 0.19f), paint)
        canvas.drawOval(RectF(w * 0.68f, h * 0.06f, w * 0.98f, h * 0.19f), paint)

        drawGlow(canvas, w * 0.50f, poolY, w * 0.34f, highlight, 165, paint)
    }

    private fun drawWinterWindArt(canvas: Canvas, w: Float, h: Float, paint: Paint) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.70f,
            intArrayOf(0xFF3E7EC2.toInt(), 0xFF8EC5EB.toInt(), 0xFFE5F4FF.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        val farPeak = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.68f)
            lineTo(w * 0.28f, h * 0.38f)
            lineTo(w * 0.54f, h * 0.58f)
            lineTo(w * 0.78f, h * 0.34f)
            lineTo(w, h * 0.56f)
            lineTo(w, h)
            close()
        }
        paint.shader = LinearGradient(0f, h * 0.34f, 0f, h, 0xFFEBF6FF.toInt(), 0xFF5386B5.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPath(farPeak, paint)
        paint.shader = null

        val nearPeak = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.76f)
            lineTo(w * 0.42f, h * 0.54f)
            lineTo(w * 0.74f, h * 0.74f)
            lineTo(w, h * 0.62f)
            lineTo(w, h)
            close()
        }
        paint.shader = LinearGradient(0f, h * 0.54f, 0f, h, 0xFFD9EEFF.toInt(), 0xFF2F5E8C.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPath(nearPeak, paint)
        paint.shader = null

        paint.color = withAlpha(Color.WHITE, 215)
        for (i in 0..10) {
            canvas.drawCircle(w * ((i * 0.31f + 0.08f) % 0.88f), h * ((i * 0.23f + 0.12f) % 0.78f), 2.4f, paint)
        }
    }

    private fun drawCityNightArt(
        canvas: Canvas, w: Float, h: Float,
        accent: Int, highlight: Int, deep: Int, paint: Paint
    ) {
        drawGlow(canvas, w * 0.26f, h * 0.30f, w * 0.34f, accent, 125, paint)
        drawGlow(canvas, w * 0.76f, h * 0.34f, w * 0.36f, highlight, 115, paint)

        val towers = listOf(
            Triple(0.06f, 0.16f, 0.42f),
            Triple(0.24f, 0.15f, 0.58f),
            Triple(0.42f, 0.17f, 0.48f),
            Triple(0.61f, 0.15f, 0.64f),
            Triple(0.78f, 0.16f, 0.44f)
        )
        for ((idx, t) in towers.withIndex()) {
            val (xf, wf, hf) = t
            val tx = w * xf
            val tw = w * wf
            val topY = h * (0.96f - hf)
            paint.color = withAlpha(deep, 225)
            canvas.drawRect(tx, topY, tx + tw, h, paint)

            val tint = if (idx % 2 == 0) accent else highlight
            paint.color = withAlpha(tint, 175)
            canvas.drawRect(tx, topY, tx + 3.2f, h * 0.90f, paint)

            paint.color = withAlpha(if (idx % 3 == 0) 0xFFFFD8A8.toInt() else tint, 160)
            for (r in 0..3) {
                val wy = topY + h * hf * (0.16f + r * 0.18f)
                canvas.drawRect(tx + tw * 0.22f, wy, tx + tw * 0.50f, wy + 4f, paint)
                canvas.drawRect(tx + tw * 0.58f, wy, tx + tw * 0.80f, wy + 4f, paint)
            }
        }
    }

    private fun drawNightTrainArt(
        canvas: Canvas, w: Float, h: Float,
        accent: Int, highlight: Int, deep: Int, paint: Paint
    ) {
        // Starry twilight sky & glowing moon
        paint.color = withAlpha(Color.WHITE, 180)
        for (i in 0..10) {
            canvas.drawCircle(w * ((i * 0.29f + 0.08f) % 0.86f), h * ((i * 0.21f + 0.08f) % 0.40f), 1.7f, paint)
        }
        drawGlow(canvas, w * 0.78f, h * 0.22f, w * 0.20f, highlight, 125, paint)
        paint.color = withAlpha(highlight, 235)
        canvas.drawCircle(w * 0.78f, h * 0.22f, w * 0.072f, paint)

        // Distant twilight countryside hills
        val hills = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.62f)
            cubicTo(w * 0.28f, h * 0.52f, w * 0.60f, h * 0.66f, w, h * 0.56f)
            lineTo(w, h)
            close()
        }
        paint.color = withAlpha(0xFF151F3A.toInt(), 230)
        canvas.drawPath(hills, paint)

        // Overhead railway catenary wire & telegraph pole
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f
        paint.color = withAlpha(highlight, 80)
        val wire = Path().apply {
            moveTo(0f, h * 0.39f)
            cubicTo(w * 0.33f, h * 0.43f, w * 0.66f, h * 0.43f, w, h * 0.39f)
        }
        canvas.drawPath(wire, paint)
        paint.color = withAlpha(0xFF070A14.toInt(), 220)
        paint.strokeWidth = 3.2f
        canvas.drawLine(w * 0.26f, h * 0.34f, w * 0.26f, h * 0.72f, paint)
        paint.strokeWidth = 2.0f
        canvas.drawLine(w * 0.21f, h * 0.39f, w * 0.31f, h * 0.39f, paint)
        paint.style = Paint.Style.FILL

        // Locomotive headlight beam cutting into twilight
        val trackY = h * 0.72f
        val trainFrontX = w * 0.76f
        val beam = Path().apply {
            moveTo(trainFrontX, trackY - h * 0.06f)
            lineTo(w, trackY - h * 0.16f)
            lineTo(w, trackY + h * 0.02f)
            close()
        }
        paint.shader = LinearGradient(
            trainFrontX, trackY, w, trackY,
            intArrayOf(withAlpha(highlight, 145), withAlpha(accent, 55), Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(beam, paint)
        paint.shader = null

        // Silhouetted passenger sleeper train body
        val trainTop = trackY - h * 0.14f
        val trainBody = Path().apply {
            moveTo(0f, trackY)
            lineTo(0f, trainTop)
            lineTo(trainFrontX - w * 0.05f, trainTop)
            cubicTo(trainFrontX + w * 0.01f, trainTop, trainFrontX + w * 0.02f, trackY - h * 0.05f, trainFrontX, trackY)
            close()
        }
        paint.color = 0xFF090F20.toInt()
        canvas.drawPath(trainBody, paint)

        // Glowing golden-amber sleeper carriage windows & bright headlight
        paint.color = withAlpha(highlight, 235)
        val winY = trainTop + h * 0.036f
        val winH = h * 0.052f
        val winW = w * 0.072f
        for (k in 0..5) {
            val wx = w * 0.05f + k * (winW + w * 0.032f)
            if (wx + winW > trainFrontX - w * 0.05f) break
            canvas.drawRect(wx, winY, wx + winW, winY + winH, paint)
        }
        paint.color = Color.WHITE
        canvas.drawCircle(trainFrontX - 2f, trackY - h * 0.062f, 3.6f, paint)

        // Dark track embankment & glowing steel rail highlight
        paint.color = withAlpha(deep, 245)
        canvas.drawRect(0f, trackY, w, h, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.6f
        paint.color = withAlpha(accent, 185)
        canvas.drawLine(0f, trackY + 2f, w, trackY + 2f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSoftNoiseArt(
        canvas: Canvas, w: Float, h: Float,
        primary: Int, accent: Int, highlight: Int, paint: Paint
    ) {
        drawGlow(canvas, w * 0.32f, h * 0.30f, w * 0.56f, primary, 180, paint)
        drawGlow(canvas, w * 0.70f, h * 0.72f, w * 0.50f, accent, 145, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0..4) {
            val off = (i - 2) * h * 0.06f
            val silk = Path().apply {
                moveTo(-w * 0.05f, h * 0.78f + off)
                cubicTo(w * 0.35f, h * 0.58f + off, w * 0.65f, h * 0.42f - off * 0.6f, w * 1.05f, h * 0.22f + off * 0.5f)
            }
            paint.color = withAlpha(highlight, 135)
            paint.strokeWidth = 3.2f
            canvas.drawPath(silk, paint)
        }
        paint.style = Paint.Style.FILL

        val r = w * 0.24f
        paint.shader = RadialGradient(
            w * 0.43f, h * 0.43f, r * 1.25f,
            intArrayOf(0xFFFFFBF6.toInt(), withAlpha(highlight, 200), withAlpha(accent, 90)),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(w * 0.50f, h * 0.50f, r, paint)
        paint.shader = null
    }

    private fun drawDarkNoiseArt(
        canvas: Canvas, w: Float, h: Float,
        accent: Int, highlight: Int, deep: Int, paint: Paint
    ) {
        val r = w * 0.22f
        drawGlow(canvas, w * 0.50f, h * 0.50f, r * 2.15f, highlight, 180, paint)
        drawGlow(canvas, w * 0.50f, h * 0.50f, r * 2.8f, accent, 110, paint)

        paint.color = deep
        canvas.drawCircle(w * 0.50f, h * 0.50f, r, paint)

        paint.style = Paint.Style.STROKE
        paint.color = withAlpha(highlight, 180)
        paint.strokeWidth = 3.0f
        canvas.drawCircle(w * 0.50f, h * 0.50f, r, paint)

        canvas.save()
        canvas.rotate(-22f, w * 0.50f, h * 0.50f)
        paint.color = withAlpha(accent, 145)
        paint.strokeWidth = 2.6f
        canvas.drawOval(RectF(w * 0.14f, h * 0.37f, w * 0.86f, h * 0.63f), paint)
        canvas.restore()
        paint.style = Paint.Style.FILL
    }

    private fun drawResonanceArt(
        canvas: Canvas, w: Float, h: Float,
        accent: Int, highlight: Int, paint: Paint
    ) {
        drawGlow(canvas, w * 0.50f, h * 0.50f, w * 0.46f, accent, 175, paint)
        paint.style = Paint.Style.STROKE
        for (i in 1..4) {
            val radius = w * (0.11f * i)
            paint.color = withAlpha(if (i % 2 == 0) accent else highlight, (220 - i * 38).coerceAtLeast(60))
            paint.strokeWidth = if (i == 1) 4.2f else 2.8f
            canvas.drawCircle(w * 0.50f, h * 0.50f, radius, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(highlight, 235)
        canvas.drawCircle(w * 0.50f, h * 0.50f, 9f, paint)
    }

    private fun drawGlow(
        canvas: Canvas, cx: Float, cy: Float, radius: Float,
        color: Int, centerAlpha: Int, paint: Paint
    ) {
        paint.shader = RadialGradient(
            cx, cy, radius.coerceAtLeast(1f),
            intArrayOf(withAlpha(color, centerAlpha), withAlpha(color, centerAlpha / 3), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, paint)
        paint.shader = null
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
