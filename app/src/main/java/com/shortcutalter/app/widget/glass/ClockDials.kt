package com.shortcutalter.app.widget.glass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Clock faces for the analog glass clocks, drawn as bitmaps behind an AnalogClock whose
 * own dial is empty. Numerals follow the device language (Arabic-Indic in Arabic).
 */
object ClockDials {
    private fun digits(n: Int, locale: Locale): String =
        if (locale.language == "ar") n.toString().map { '\u0660' + (it - '0') }.joinToString("") else n.toString()

    private fun alpha(color: Int, a: Int) = (color and 0x00FFFFFF) or (a shl 24)

    /** Ticks all round plus the twelve hour numerals. */
    fun numerals(size: Int, ink: Int, accent: Int, locale: Locale): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val r = size / 2f * 0.96f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 60) {
            val hour = i % 5 == 0
            p.color = if (hour) ink else alpha(ink, 0x66)
            p.strokeWidth = size * if (hour) 0.012f else 0.006f
            val a = Math.toRadians(i * 6.0 - 90)
            val inner = r * if (hour) 0.88f else 0.93f
            c.drawLine(cx + (cos(a) * inner).toFloat(), cx + (sin(a) * inner).toFloat(), cx + (cos(a) * r).toFloat(), cx + (sin(a) * r).toFloat(), p)
        }
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink; textSize = size * 0.085f; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        for (h in 1..12) {
            val a = Math.toRadians(h * 30.0 - 90)
            val rr = r * 0.72f
            val x = cx + (cos(a) * rr).toFloat()
            val y = cx + (sin(a) * rr).toFloat() - (t.ascent() + t.descent()) / 2
            c.drawText(digits(h, locale), x, y, t)
        }
        p.color = accent
        c.drawCircle(cx, cx, size * 0.028f, p)
        return bmp
    }

    /** A scalloped badge with two big numerals and an accent dot. */
    fun cookie(size: Int, ink: Int, accent: Int, locale: Locale): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val path = Path()
        val lobes = 12
        val steps = 360
        for (i in 0..steps) {
            val a = Math.toRadians(i.toDouble() * 360 / steps - 90)
            val rr = size / 2f * (0.90f + 0.06f * cos(lobes * a).toFloat())
            val x = cx + (cos(a) * rr).toFloat()
            val y = cx + (sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(ink, 0x24) })
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink; textSize = size * 0.17f; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        }
        val mid = cx - (t.ascent() + t.descent()) / 2
        c.drawText(digits(9, locale), size * 0.2f, mid, t)
        c.drawText(digits(3, locale), size * 0.8f, mid, t)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val a = Math.toRadians(-45.0)
        c.drawCircle(cx + (cos(a) * size * 0.36f).toFloat(), cx + (sin(a) * size * 0.36f).toFloat(), size * 0.03f, dot)
        return bmp
    }

    /** Minute ticks running round the edge of a wide card (behind big digits). */
    fun wide(w: Int, h: Int, ink: Int, accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        val cx = w / 2f
        val cy = h / 2f
        val inset = h * 0.04f
        val rect = RectF(inset, inset, w - inset, h - inset)
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            // Where the ray from the centre meets the rectangle's edge.
            val k = min(if (dx != 0f) (rect.width() / 2) / kotlin.math.abs(dx) else Float.MAX_VALUE,
                if (dy != 0f) (rect.height() / 2) / kotlin.math.abs(dy) else Float.MAX_VALUE)
            val ex = cx + dx * k
            val ey = cy + dy * k
            val hour = i % 5 == 0
            val len = h * if (hour) 0.11f else 0.06f
            p.color = if (i == 0) accent else if (hour) ink else alpha(ink, 0x55)
            p.strokeWidth = h * if (hour) 0.018f else 0.009f
            c.drawLine(ex, ey, ex - dx * len, ey - dy * len, p)
        }
        return bmp
    }

    /** A ring of dots with accent quarter marks around a digital time. */
    fun ring(size: Int, ink: Int, accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = size * 0.012f
        p.color = alpha(ink, 0x30)
        c.drawCircle(cx, cx, size * 0.44f, p)
        p.style = Paint.Style.FILL
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val quarter = i % 15 == 0
            p.color = if (quarter) accent else if (i % 5 == 0) ink else alpha(ink, 0x50)
            val rr = size * 0.44f
            c.drawCircle(cx + (cos(a) * rr).toFloat(), cx + (sin(a) * rr).toFloat(), size * if (quarter) 0.022f else if (i % 5 == 0) 0.012f else 0.006f, p)
        }
        return bmp
    }
}
