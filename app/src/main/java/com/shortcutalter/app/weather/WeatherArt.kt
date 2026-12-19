package com.shortcutalter.app.weather

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.shortcutalter.core.weather.WeatherCondition
import kotlin.math.cos
import kotlin.math.sin

/**
 * Wamid's own colour weather glyphs and backdrops, drawn on a Canvas (home-screen
 * widgets can't host custom views, but they can show bitmaps). Glyphs are cached by
 * condition/day/size since a forecast widget shows the same few many times.
 */
object WeatherArt {
    private const val SUN = 0xFFFFC94A.toInt()
    private const val SUN_CORE = 0xFFFFB020.toInt()
    private const val MOON = 0xFFE9E4D4.toInt()
    private const val CLOUD = 0xFFF4F6F9.toInt()
    private const val CLOUD_SHADE = 0xFFC9D2DD.toInt()
    private const val CLOUD_DARK = 0xFF8C97A6.toInt()
    private const val RAIN = 0xFF5AB0FF.toInt()
    private const val SNOW = 0xFFFFFFFF.toInt()
    private const val BOLT = 0xFFFFD23F.toInt()
    // A shader paint still multiplies by the paint colour's alpha, so it must be opaque.
    private const val OPAQUE = 0xFF000000.toInt()

    private val cache = HashMap<String, Bitmap>()

    fun icon(condition: WeatherCondition, isDay: Boolean, px: Int): Bitmap {
        val key = "$condition.$isDay.$px"
        synchronized(cache) { cache[key]?.let { return it } }
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = px.toFloat()
        when (condition) {
            WeatherCondition.CLEAR -> if (isDay) sun(c, s * .5f, s * .5f, s * .2f, rays = true) else moon(c, s * .5f, s * .5f, s * .3f)
            WeatherCondition.PARTLY_CLOUDY -> {
                if (isDay) sun(c, s * .36f, s * .36f, s * .15f, rays = true) else moon(c, s * .36f, s * .36f, s * .2f)
                cloud(c, s * .56f, s * .64f, s * .72f, CLOUD, CLOUD_SHADE)
            }
            WeatherCondition.CLOUDY -> {
                cloud(c, s * .38f, s * .44f, s * .56f, CLOUD_SHADE, CLOUD_DARK)
                cloud(c, s * .56f, s * .62f, s * .74f, CLOUD, CLOUD_SHADE)
            }
            WeatherCondition.FOG -> {
                cloud(c, s * .5f, s * .42f, s * .7f, CLOUD, CLOUD_SHADE)
                val p = stroke(CLOUD, s * .06f)
                listOf(.68f to .2f, .8f to .3f).forEach { (y, inset) -> c.drawLine(s * inset, s * y, s * (1 - inset), s * y, p) }
            }
            WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> {
                cloud(c, s * .5f, s * .42f, s * .76f, CLOUD, CLOUD_SHADE)
                val p = stroke(RAIN, s * (if (condition == WeatherCondition.RAIN) .055f else .045f))
                val len = if (condition == WeatherCondition.RAIN) .16f else .08f
                listOf(.32f, .5f, .68f).forEach { x ->
                    c.drawLine(s * x, s * .66f, s * (x - .05f), s * (.66f + len), p)
                }
            }
            WeatherCondition.SNOW -> {
                cloud(c, s * .5f, s * .42f, s * .76f, CLOUD, CLOUD_SHADE)
                val p = fill(SNOW)
                listOf(.32f to .72f, .5f to .8f, .68f to .72f, .41f to .88f, .59f to .88f).forEach { (x, y) ->
                    c.drawCircle(s * x, s * y, s * .04f, p)
                }
            }
            WeatherCondition.STORM -> {
                cloud(c, s * .5f, s * .4f, s * .78f, CLOUD_SHADE, CLOUD_DARK)
                val bolt = Path().apply {
                    moveTo(s * .55f, s * .52f); lineTo(s * .4f, s * .74f); lineTo(s * .5f, s * .74f)
                    lineTo(s * .44f, s * .93f); lineTo(s * .63f, s * .68f); lineTo(s * .53f, s * .68f); close()
                }
                c.drawPath(bolt, fill(BOLT))
            }
        }
        synchronized(cache) { cache[key] = bmp }
        return bmp
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    private fun stroke(color: Int, w: Float) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND }

    private fun sun(c: Canvas, cx: Float, cy: Float, r: Float, rays: Boolean) {
        if (rays) {
            val p = stroke(SUN, r * .28f)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                c.drawLine(
                    cx + (r * 1.4f * cos(a)).toFloat(), cy + (r * 1.4f * sin(a)).toFloat(),
                    cx + (r * 1.9f * cos(a)).toFloat(), cy + (r * 1.9f * sin(a)).toFloat(), p,
                )
            }
        }
        val p = fill(SUN).apply { shader = RadialGradient(cx - r * .3f, cy - r * .3f, r * 1.3f, SUN, SUN_CORE, Shader.TileMode.CLAMP) }
        c.drawCircle(cx, cy, r, p)
    }

    private fun moon(c: Canvas, cx: Float, cy: Float, r: Float) {
        val layer = c.saveLayer(null, null)
        c.drawCircle(cx, cy, r, fill(MOON))
        val cut = fill(0).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        c.drawCircle(cx + r * .45f, cy - r * .35f, r * .85f, cut)
        c.restoreToCount(layer)
    }

    /** A cumulus: three puffs on a flat base, lit from the top. */
    private fun cloud(c: Canvas, cx: Float, cy: Float, w: Float, top: Int, bottom: Int) {
        val h = w * .5f
        val left = cx - w / 2
        val base = cy + h * .45f
        val p = fill(top).apply { shader = LinearGradient(0f, cy - h, 0f, base, top, bottom, Shader.TileMode.CLAMP) }
        val path = Path().apply {
            addRoundRect(RectF(left, base - h * .5f, left + w, base), h * .25f, h * .25f, Path.Direction.CW)
            addCircle(left + w * .3f, base - h * .45f, h * .38f, Path.Direction.CW)
            addCircle(left + w * .58f, base - h * .6f, h * .5f, Path.Direction.CW)
            addCircle(left + w * .8f, base - h * .38f, h * .3f, Path.Direction.CW)
        }
        c.drawPath(path, p)
    }

    /** iOS-style temperature range: a faint track for the week's spread, the day's span in
     * a cool-to-warm gradient, and a dot for "now" on today's row. */
    fun rangeBar(wPx: Int, hPx: Int, weekMin: Double, weekMax: Double, min: Double, max: Double, now: Double?, track: Int): Bitmap {
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = hPx / 2f
        val span = (weekMax - weekMin).coerceAtLeast(1.0)
        fun x(t: Double) = (r + ((t - weekMin) / span).toFloat().coerceIn(0f, 1f) * (wPx - 2 * r))
        c.drawRoundRect(RectF(0f, 0f, wPx.toFloat(), hPx.toFloat()), r, r, fill(track))
        val x0 = x(min) - r
        val x1 = x(max) + r
        val p = fill(OPAQUE).apply {
            shader = LinearGradient(0f, 0f, wPx.toFloat(), 0f, intArrayOf(tempColor(weekMin), tempColor((weekMin + weekMax) / 2), tempColor(weekMax)), null, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(RectF(x0, 0f, x1, hPx.toFloat()), r, r, p)
        if (now != null) {
            c.drawCircle(x(now), r, r * 1.05f, fill(0xFFFFFFFF.toInt()))
            c.drawCircle(x(now), r, r * .55f, fill(tempColor(now)))
        }
        return bmp
    }

    private fun tempColor(t: Double): Int = when {
        t < 0 -> 0xFF7FB2FF.toInt()
        t < 10 -> 0xFF6CC6E8.toInt()
        t < 18 -> 0xFF7ED3A1.toInt()
        t < 26 -> 0xFFF2CE5C.toInt()
        t < 34 -> 0xFFF59E4C.toInt()
        else -> 0xFFEF6A4E.toInt()
    }

    /** The "sky" design's backdrop: a gradient for the weather and time of day, with a
     * soft glow where the sun or moon would be. Corners are left to the glass shape. */
    fun sky(wPx: Int, hPx: Int, condition: WeatherCondition, isDay: Boolean, cornerPx: Float): Bitmap {
        val (top, bottom) = when {
            condition == WeatherCondition.STORM -> 0xFF2B2D42.toInt() to 0xFF4A4E69.toInt()
            condition == WeatherCondition.SNOW -> if (isDay) 0xFF8EA6C1.toInt() to 0xFFC9D6E6.toInt() else 0xFF2E3B52.toInt() to 0xFF56657E.toInt()
            condition == WeatherCondition.FOG -> 0xFF6F7C86.toInt() to 0xFFA5AFB6.toInt()
            condition == WeatherCondition.RAIN || condition == WeatherCondition.DRIZZLE ->
                if (isDay) 0xFF41566A.toInt() to 0xFF6E8396.toInt() else 0xFF1E2833.toInt() to 0xFF3A4A5A.toInt()
            condition == WeatherCondition.CLOUDY -> if (isDay) 0xFF5F7387.toInt() to 0xFF93A5B5.toInt() else 0xFF232B36.toInt() to 0xFF465363.toInt()
            isDay -> 0xFF2F6FD0.toInt() to 0xFF74B4F5.toInt()
            else -> 0xFF0E1A2E.toInt() to 0xFF2A4365.toInt()
        }
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rect = RectF(0f, 0f, wPx.toFloat(), hPx.toFloat())
        c.drawRoundRect(rect, cornerPx, cornerPx, fill(OPAQUE).apply { shader = LinearGradient(0f, 0f, 0f, hPx.toFloat(), top, bottom, Shader.TileMode.CLAMP) })
        val glowColor = when {
            condition == WeatherCondition.CLEAR && isDay -> 0x66FFE29A
            condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY -> 0x33FFFFFF
            else -> 0x1FFFFFFF
        }
        val gx = wPx * .82f
        val gy = hPx * .12f
        val glow = fill(OPAQUE).apply { shader = RadialGradient(gx, gy, hPx * .75f, glowColor, 0, Shader.TileMode.CLAMP) }
        c.save()
        val clip = Path().apply { addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW) }
        c.clipPath(clip)
        c.drawRect(rect, glow)
        if (!isDay && condition == WeatherCondition.CLEAR) {
            val star = fill(0xB3FFFFFF.toInt())
            val rnd = java.util.Random(7)
            repeat(26) { c.drawCircle(rnd.nextFloat() * wPx, rnd.nextFloat() * hPx * .6f, 1f + rnd.nextFloat() * 2f, star) }
        }
        c.restore()
        return bmp
    }
}
