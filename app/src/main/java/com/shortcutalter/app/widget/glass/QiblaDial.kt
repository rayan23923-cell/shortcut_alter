package com.shortcutalter.app.widget.glass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/** Draws the Qibla compass for the widget: a broad ring of ticks, the four directions with N
 * at the top, and an accent marker in the ring at [bearing] degrees clockwise from north.
 * Home-screen widgets can't read the compass sensor, so this is a map-style "from north" dial;
 * the live compass is in-app. */
object QiblaDial {
    fun bitmap(bearing: Double, ink: Int, accent: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val m = size / 2f
        val outer = size * 0.47f
        val inner = size * 0.31f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // The ring, with the glass showing through its middle.
        paint.color = WidgetArt.alpha(ink, 0x80)
        c.drawCircle(m, m, outer, paint)
        c.drawCircle(m, m, inner, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        paint.color = 0x40000000
        c.drawCircle(m, m, inner, paint)

        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 60) {
            val major = i % 5 == 0
            val a = Math.toRadians(i * 6.0)
            val from = outer - size * 0.025f
            val to = from - size * 0.055f
            paint.strokeWidth = size * if (major) 0.013f else 0.008f
            paint.color = if (major) WidgetArt.alpha(ink, 0xFF) else 0x8C000000.toInt()
            c.drawLine(m + from * sin(a).toFloat(), m - from * cos(a).toFloat(), m + to * sin(a).toFloat(), m - to * cos(a).toFloat(), paint)
        }

        paint.color = WidgetArt.alpha(ink, 0xFF)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size * 0.075f
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        val r = size * 0.225f
        listOf("N", "E", "S", "W").forEachIndexed { i, label ->
            c.save()
            c.rotate(i * 90f, m, m)
            c.drawText(label, m, m - r + size * 0.027f, paint)
            c.restore()
        }

        // Centre: a disc with a cross.
        paint.color = WidgetArt.alpha(ink, 0x80)
        c.drawCircle(m, m, size * 0.125f, paint)
        paint.color = WidgetArt.alpha(ink, 0xFF)
        paint.strokeWidth = size * 0.011f
        val k = size * 0.045f
        c.drawLine(m - k, m, m + k, m, paint)
        c.drawLine(m, m - k, m, m + k, paint)

        // The marker: a rounded triangle pointing out of the ring.
        c.save()
        c.rotate(bearing.toFloat(), m, m)
        val tip = m - outer + size * 0.02f
        val base = m - inner - size * 0.02f
        val half = size * 0.062f
        paint.color = WidgetArt.alpha(accent, 0xFF)
        paint.style = Paint.Style.FILL_AND_STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = size * 0.022f
        c.drawPath(Path().apply { moveTo(m, tip); lineTo(m + half, base); lineTo(m - half, base); close() }, paint)
        c.restore()
        return bmp
    }
}
