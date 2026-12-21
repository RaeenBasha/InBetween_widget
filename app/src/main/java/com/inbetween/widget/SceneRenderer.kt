package com.inbetween.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Paints the widget background: sky, sun or moon, rolling hills and the weather.
 * Drawn once per update into a bitmap, so nothing animates and no battery is spent between updates.
 */
object SceneRenderer {

    private class Palette(
        val sky: IntArray,
        val hills: IntArray, // far, middle, near
        val glow: Int,
        val cloud: Int,
    )

    private fun palette(phase: DayPhase) = when (phase) {
        DayPhase.MORNING -> Palette(
            sky = intArrayOf(0xFF5B6BB5.toInt(), 0xFFF3A1A6.toInt(), 0xFFFFD49A.toInt()),
            hills = intArrayOf(0xFFB78AA8.toInt(), 0xFF87597F.toInt(), 0xFF573759.toInt()),
            glow = 0xFFFFC27A.toInt(),
            cloud = 0xFFFFE3E6.toInt(),
        )
        DayPhase.DAY -> Palette(
            sky = intArrayOf(0xFF3B86DB.toInt(), 0xFF7DB9EE.toInt(), 0xFFC4E6F8.toInt()),
            hills = intArrayOf(0xFF9CC7A6.toInt(), 0xFF6AA97C.toInt(), 0xFF3F7F55.toInt()),
            glow = 0xFFFFF4C2.toInt(),
            cloud = 0xFFFFFFFF.toInt(),
        )
        DayPhase.EVENING -> Palette(
            sky = intArrayOf(0xFF2E2257.toInt(), 0xFFC4527A.toInt(), 0xFFFF9A5A.toInt()),
            hills = intArrayOf(0xFF6B3463.toInt(), 0xFF46204D.toInt(), 0xFF281232.toInt()),
            glow = 0xFFFF8A4C.toInt(),
            cloud = 0xFFF5B7C4.toInt(),
        )
        DayPhase.NIGHT -> Palette(
            sky = intArrayOf(0xFF070B26.toInt(), 0xFF141A45.toInt(), 0xFF2B2F62.toInt()),
            hills = intArrayOf(0xFF23274D.toInt(), 0xFF171A39.toInt(), 0xFF0C0E24.toInt()),
            glow = 0xFFCFD8FF.toInt(),
            cloud = 0xFF4A5075.toInt(),
        )
    }

    /** Party colours for an anniversary: rosier, warmer skies and a deep violet night for fireworks. */
    private fun festive(base: Palette, phase: DayPhase): Palette {
        val sky = when (phase) {
            DayPhase.MORNING -> intArrayOf(0xFFB0609E.toInt(), 0xFFFF9FB8.toInt(), 0xFFFFDC9C.toInt())
            DayPhase.DAY -> intArrayOf(0xFF7468D8.toInt(), 0xFFE397CF.toInt(), 0xFFFFD3E0.toInt())
            DayPhase.EVENING -> intArrayOf(0xFF451D69.toInt(), 0xFFDB4C88.toInt(), 0xFFFFB257.toInt())
            DayPhase.NIGHT -> intArrayOf(0xFF12082E.toInt(), 0xFF2C124D.toInt(), 0xFF4A1F64.toInt())
        }
        return Palette(
            sky = sky,
            // Daytime green turns muddy under a pink sky, so day hills become rose and plum.
            hills = if (phase == DayPhase.DAY) {
                intArrayOf(0xFFC48AB8.toInt(), 0xFF9A5E96.toInt(), 0xFF6B3A6E.toInt())
            } else {
                base.hills.map { lerp(it, 0xFF6E2A5E.toInt(), 0.3f) }.toIntArray()
            },
            glow = lerp(base.glow, 0xFFFFC46B.toInt(), 0.5f),
            cloud = base.cloud,
        )
    }

    private val partyColors = intArrayOf(
        0xFFFF6B8B.toInt(), // coral pink
        0xFFFFD25E.toInt(), // gold
        0xFF6FE0C0.toInt(), // mint
        0xFF7CC4FF.toInt(), // sky blue
        0xFFC79BFF.toInt(), // lilac
        0xFFFFFFFF.toInt(), // white
    )

    /** How grey the sky turns, and how much of the sun or moon shows through. */
    private fun overcast(w: Weather) = when (w) {
        Weather.CLEAR -> 0f
        Weather.PARTLY_CLOUDY -> 0.1f
        Weather.SNOW -> 0.4f
        Weather.FOG -> 0.45f
        Weather.CLOUDY -> 0.5f
        Weather.DRIZZLE -> 0.55f
        Weather.RAIN -> 0.65f
        Weather.STORM -> 0.75f
    }

    private fun cloudCount(w: Weather) = when (w) {
        Weather.CLEAR, Weather.FOG -> 0
        Weather.PARTLY_CLOUDY -> 2
        Weather.DRIZZLE, Weather.SNOW -> 3
        Weather.CLOUDY, Weather.RAIN -> 4
        Weather.STORM -> 5
    }

    fun render(widthDp: Float, heightDp: Float, pxPerDp: Float, scene: Scene, cornerDp: Float = 22f): Bitmap {
        val w = max(1, (widthDp * pxPerDp).roundToInt()).toFloat()
        val h = max(1, (heightDp * pxPerDp).roundToInt()).toFloat()
        val d = pxPerDp
        val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val party = scene.celebration
        // No rain on an anniversary: the sky clears for the celebration.
        val weather = if (party) Weather.CLEAR else scene.weather
        val pal = palette(scene.phase).let { if (party) festive(it, scene.phase) else it }
        val grey = overcast(weather)
        val night = scene.phase == DayPhase.NIGHT
        val greySky = if (night) 0xFF1E2130.toInt() else 0xFF8C95A5.toInt()
        val rnd = Random(scene.seed)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Sky
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            pal.sky.map { lerp(it, greySky, grey) }.toIntArray(), null, Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Hills are described as functions so the sun can sit exactly on the ridge.
        val scale = min(h, w * 0.5f)
        val far = ridge(w, h * 0.66f, scale * 0.10f, 5.1f, 0.8f, 11.3f, 2.1f)
        val mid = ridge(w, h * 0.77f, scale * 0.09f, 6.7f, 2.6f, 13.9f, 0.3f)
        val near = ridge(w, h * 0.89f, scale * 0.07f, 4.3f, 4.0f, 9.7f, 1.2f)

        // Stars
        if (night && grey < 0.5f) {
            val count = (w * h / (d * d) / 300f).toInt().coerceIn(18, 90)
            repeat(count) {
                paint.color = Color.argb((80 + rnd.nextInt(170) * (1 - grey)).toInt(), 255, 255, 255)
                c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.6f, (0.4f + rnd.nextFloat() * 0.9f) * d, paint)
            }
        }

        // Sun or moon
        val visible = 1f - grey
        when (scene.phase) {
            DayPhase.MORNING -> {
                val x = w * 0.3f
                drawSun(c, x, far(x) - 3 * d, 13 * d, pal.glow, 0xFFFFE6A8.toInt(), 0xFFFFB25C.toInt(), visible)
            }
            DayPhase.DAY -> {
                val p = scene.sunProgress
                val x = w * (0.2f + 0.6f * p)
                val y = h * (0.36f - 0.18f * sin(PI * p).toFloat())
                drawSun(c, x, y, 12 * d, pal.glow, 0xFFFFFDF0.toInt(), 0xFFFFE27A.toInt(), visible)
            }
            DayPhase.EVENING -> {
                val x = w * 0.72f
                drawSun(c, x, far(x) + 2 * d, 16 * d, pal.glow, 0xFFFFD08A.toInt(), 0xFFFF6B3D.toInt(), visible)
            }
            DayPhase.NIGHT -> drawMoon(
                c, w * 0.8f, h * 0.3f, 11 * d, scene.moonPhase, scene.southernHemisphere, visible,
            )
        }

        // Hills, far to near, with a lone tree on the nearest one
        val hillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        listOf(far, mid, near).forEachIndexed { i, ridgeY ->
            hillPaint.color = lerp(pal.hills[i], if (night) 0xFF14161F.toInt() else 0xFF5E6672.toInt(), grey * 0.5f)
            c.drawPath(fill(w, h, ridgeY), hillPaint)
            if (i == 2) drawTree(c, w * 0.87f, ridgeY(w * 0.87f), scale * 0.2f, hillPaint)
        }

        // Clouds
        val cloudColor = lerp(pal.cloud, if (night) 0xFF2E3242.toInt() else 0xFF6B7280.toInt(), grey * 0.8f)
        repeat(cloudCount(weather)) { i ->
            val size = (16 + rnd.nextInt(14)) * d
            val x = w * (i + 0.2f + rnd.nextFloat() * 0.6f) / cloudCount(weather)
            val y = h * (0.12f + rnd.nextFloat() * 0.25f)
            drawCloud(c, x - size * 0.5f, y, size, cloudColor, if (night) 170 else 225)
        }

        // Weather on top
        when (weather) {
            Weather.DRIZZLE -> drawRain(c, w, h, d, rnd, 0.6f)
            Weather.RAIN -> drawRain(c, w, h, d, rnd, 1f)
            Weather.STORM -> {
                drawRain(c, w, h, d, rnd, 1.3f)
                drawLightning(c, w * (0.35f + rnd.nextFloat() * 0.3f), h * 0.25f, h * 0.45f, d)
            }
            Weather.SNOW -> drawSnow(c, w, h, d, rnd)
            Weather.FOG -> drawFog(c, w, h)
            else -> Unit
        }

        if (party) drawCelebration(c, w, h, d, night, Random(scene.seed + 1))

        // A light veil on bright skies keeps the white text readable.
        if (!night) {
            paint.color = Color.argb(if (scene.phase == DayPhase.DAY) 40 else 24, 20, 10, 30)
            c.drawRect(0f, 0f, w, h, paint)
        }

        // Rounded corners with smooth (anti-aliased) edges
        val corner = Path().apply {
            addRoundRect(RectF(0f, 0f, w, h), cornerDp * d, cornerDp * d, Path.Direction.CW)
            fillType = Path.FillType.INVERSE_WINDING
        }
        c.drawPath(corner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        })
        return bitmap
    }

    /** Fireworks (at night), bunting along the top, confetti and a few hearts. */
    private fun drawCelebration(c: Canvas, w: Float, h: Float, d: Float, night: Boolean, rnd: Random) {
        if (night) {
            // Bursts on the left and middle, clear of the moon on the right
            listOf(0.16f to 0.32f, 0.44f to 0.22f, 0.62f to 0.4f).forEachIndexed { i, (fx, fy) ->
                val r = min(h, w * 0.5f) * (0.2f + rnd.nextFloat() * 0.08f)
                drawFirework(c, w * fx, h * fy, r, d, partyColors[(i * 2 + rnd.nextInt(2)) % 5], rnd)
            }
        }
        drawBunting(c, w, h, d)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val count = (w * h / (d * d) / 220f).toInt().coerceIn(24, 110)
        repeat(count) {
            val x = rnd.nextFloat() * w
            val y = h * 0.12f + rnd.nextFloat() * h * 0.86f
            p.color = withAlpha(partyColors[rnd.nextInt(partyColors.size)], 0.85f)
            if (rnd.nextInt(3) == 0) {
                c.drawCircle(x, y, (0.9f + rnd.nextFloat() * 0.8f) * d, p)
            } else {
                c.save()
                c.rotate(rnd.nextFloat() * 180f, x, y)
                c.drawRect(x - 1.1f * d, y - 2.4f * d, x + 1.1f * d, y + 2.4f * d, p)
                c.restore()
            }
        }

        repeat(5) {
            val size = (5f + rnd.nextFloat() * 4f) * d
            p.color = withAlpha(if (it % 2 == 0) 0xFFFF7FA3.toInt() else 0xFFFFFFFF.toInt(), 0.8f)
            drawHeart(c, w * (0.08f + rnd.nextFloat() * 0.84f), h * (0.2f + rnd.nextFloat() * 0.45f), size, p)
        }
    }

    /** Two strings of little flags, hanging in a gentle curve across the top. */
    private fun drawBunting(c: Canvas, w: Float, h: Float, d: Float) {
        val sag = min(h * 0.1f, 12 * d)
        val flag = min(h * 0.11f, 9 * d)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f * d
            color = Color.argb(150, 255, 255, 255)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        listOf(0f to 0.5f, 0.5f to 1f).forEachIndexed { strand, (from, to) ->
            val x0 = w * from - 2 * d
            val x1 = w * to + 2 * d
            val top = 3 * d
            // A parabola through both ends, lowest in the middle
            val y = { x: Float -> val t = (x - x0) / (x1 - x0); top + sag * 4 * t * (1 - t) }
            c.drawPath(Path().apply {
                moveTo(x0, y(x0))
                var x = x0
                while (x < x1) { x += 2 * d; lineTo(x, y(x)) }
            }, line)
            val flags = max(3, ((x1 - x0) / (flag * 1.5f)).toInt())
            for (i in 0 until flags) {
                val cx = x0 + (x1 - x0) * (i + 0.5f) / flags
                val cy = y(cx)
                p.color = withAlpha(partyColors[(i + strand * 3) % 5], 0.95f)
                c.drawPath(Path().apply {
                    moveTo(cx - flag * 0.45f, cy)
                    lineTo(cx + flag * 0.45f, cy)
                    lineTo(cx, cy + flag)
                    close()
                }, p)
            }
        }
    }

    private fun drawFirework(c: Canvas, x: Float, y: Float, r: Float, d: Float, color: Int, rnd: Random) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(x, y, r * 1.2f, withAlpha(color, 0.35f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r * 1.2f, p)
        p.shader = null
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.1f * d
        val rays = 14
        val turn = rnd.nextFloat()
        for (i in 0 until rays) {
            val a = 2 * PI * (i + turn) / rays
            val ux = cos(a).toFloat()
            val uy = sin(a).toFloat()
            p.shader = LinearGradient(
                x + ux * r * 0.3f, y + uy * r * 0.3f, x + ux * r, y + uy * r,
                withAlpha(color, 0.1f), withAlpha(color, 0.95f), Shader.TileMode.CLAMP,
            )
            c.drawLine(x + ux * r * 0.3f, y + uy * r * 0.3f, x + ux * r * 0.92f, y + uy * r * 0.92f, p)
            p.shader = null
            p.color = withAlpha(lerp(color, Color.WHITE, 0.5f), 1f)
            c.drawCircle(x + ux * r, y + uy * r, 1.2f * d, p)
        }
    }

    private fun drawHeart(c: Canvas, x: Float, y: Float, s: Float, p: Paint) {
        c.drawPath(Path().apply {
            moveTo(x, y + s * 0.35f)
            cubicTo(x - s * 1.1f, y - s * 0.35f, x - s * 0.45f, y - s * 0.95f, x, y - s * 0.4f)
            cubicTo(x + s * 0.45f, y - s * 0.95f, x + s * 1.1f, y - s * 0.35f, x, y + s * 0.35f)
            close()
        }, p)
    }

    private fun ridge(w: Float, base: Float, amp: Float, f1: Float, p1: Float, f2: Float, p2: Float): (Float) -> Float =
        { x ->
            val t = x / w
            base - amp * (1f + 0.6f * sin(t * f1 + p1) + 0.4f * sin(t * f2 + p2))
        }

    private fun fill(w: Float, h: Float, ridgeY: (Float) -> Float) = Path().apply {
        moveTo(0f, h)
        val step = max(2f, w / 120f)
        var x = 0f
        while (x < w) {
            lineTo(x, ridgeY(x))
            x += step
        }
        lineTo(w, ridgeY(w))
        lineTo(w, h)
        close()
    }

    private fun drawSun(c: Canvas, x: Float, y: Float, r: Float, glow: Int, core: Int, edge: Int, visible: Float) {
        val alpha = (0.25f + 0.75f * visible)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            x, y, r * 5,
            intArrayOf(withAlpha(glow, 0.65f * alpha), withAlpha(glow, 0.2f * alpha), Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r * 5, p)
        p.shader = RadialGradient(x, y, r, withAlpha(core, alpha), withAlpha(edge, alpha), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p)
    }

    /**
     * Draws the moon as it looks tonight. The lit part is a half disc on the bright side,
     * closed off by half an ellipse (the terminator) whose width follows the phase.
     */
    private fun drawMoon(c: Canvas, x: Float, y: Float, r: Float, phase: Double, southern: Boolean, visible: Float) {
        val alpha = 0.3f + 0.7f * visible
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val illumination = ((1 - cos(2 * PI * phase)) / 2).toFloat()

        p.shader = RadialGradient(
            x, y, r * 4,
            intArrayOf(Color.argb((70 * alpha * (0.3f + illumination)).toInt(), 207, 216, 255), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r * 4, p)
        p.shader = null

        // The unlit part is still faintly visible (earthshine).
        p.color = Color.argb((45 * alpha).toInt(), 220, 225, 255)
        c.drawCircle(x, y, r, p)

        if (illumination < 0.02f) return
        val k = cos(2 * PI * phase).toFloat() // > 0 crescent, < 0 gibbous
        val litRight = (phase < 0.5) != southern
        val crescent = k > 0
        val rx = r * abs(k)
        val lit = Path().apply {
            moveTo(x, y - r)
            arcTo(RectF(x - r, y - r, x + r, y + r), -90f, if (litRight) 180f else -180f)
            val throughRight = litRight == crescent
            arcTo(RectF(x - rx, y - r, x + rx, y + r), 90f, if (throughRight) -180f else 180f)
            close()
        }
        p.color = withAlpha(0xFFF7F2DE.toInt(), alpha)
        c.drawPath(lit, p)
    }

    private fun drawTree(c: Canvas, x: Float, groundY: Float, size: Float, p: Paint) {
        c.drawRect(x - size * 0.05f, groundY - size * 0.55f, x + size * 0.05f, groundY + size * 0.1f, p)
        c.drawCircle(x, groundY - size * 0.7f, size * 0.28f, p)
        c.drawCircle(x - size * 0.2f, groundY - size * 0.55f, size * 0.2f, p)
        c.drawCircle(x + size * 0.2f, groundY - size * 0.57f, size * 0.21f, p)
    }

    private fun drawCloud(c: Canvas, x: Float, y: Float, s: Float, color: Int, alpha: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = alpha }
        val path = Path().apply {
            addCircle(x + s * 0.35f, y, s * 0.35f, Path.Direction.CW)
            addCircle(x + s * 0.8f, y - s * 0.2f, s * 0.45f, Path.Direction.CW)
            addCircle(x + s * 1.25f, y, s * 0.33f, Path.Direction.CW)
            addRoundRect(RectF(x, y - s * 0.1f, x + s * 1.6f, y + s * 0.32f), s * 0.2f, s * 0.2f, Path.Direction.CW)
        }
        c.drawPath(path, p) // one path, so overlapping parts don't look darker
    }

    private fun drawRain(c: Canvas, w: Float, h: Float, d: Float, rnd: Random, intensity: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.1f * d
            strokeCap = Paint.Cap.ROUND
        }
        val count = (w * h / (d * d) / 260f * intensity).toInt().coerceIn(20, 160)
        repeat(count) {
            val x = rnd.nextFloat() * (w + 10 * d)
            val y = h * 0.2f + rnd.nextFloat() * h * 0.8f
            val len = (5 + rnd.nextFloat() * 5) * d
            p.color = Color.argb(90 + rnd.nextInt(80), 220, 230, 255)
            c.drawLine(x, y, x - len * 0.25f, y + len, p)
        }
    }

    private fun drawSnow(c: Canvas, w: Float, h: Float, d: Float, rnd: Random) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val count = (w * h / (d * d) / 280f).toInt().coerceIn(20, 120)
        repeat(count) {
            p.color = Color.argb(170 + rnd.nextInt(80), 255, 255, 255)
            c.drawCircle(rnd.nextFloat() * w, h * 0.15f + rnd.nextFloat() * h * 0.85f, (0.8f + rnd.nextFloat() * 1.3f) * d, p)
        }
    }

    private fun drawFog(c: Canvas, w: Float, h: Float) {
        val p = Paint()
        listOf(0.45f, 0.62f, 0.8f).forEach { centre ->
            val top = h * (centre - 0.1f)
            val bottom = h * (centre + 0.1f)
            p.shader = LinearGradient(
                0f, top, 0f, bottom,
                intArrayOf(Color.TRANSPARENT, Color.argb(110, 230, 232, 240), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP,
            )
            c.drawRect(0f, top, w, bottom, p)
        }
    }

    private fun drawLightning(c: Canvas, x: Float, top: Float, length: Float, d: Float) {
        val bolt = Path().apply {
            moveTo(x, top)
            lineTo(x - 5 * d, top + length * 0.45f)
            lineTo(x + 2 * d, top + length * 0.45f)
            lineTo(x - 4 * d, top + length)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        p.color = Color.argb(90, 255, 245, 180)
        p.strokeWidth = 5 * d
        c.drawPath(bolt, p)
        p.color = 0xFFFFF7C8.toInt()
        p.strokeWidth = 1.8f * d
        c.drawPath(bolt, p)
    }

    private fun withAlpha(color: Int, alpha: Float) =
        Color.argb((Color.alpha(color) * alpha.coerceIn(0f, 1f)).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun lerp(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).roundToInt()
        return Color.argb(
            ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)),
        )
    }
}
