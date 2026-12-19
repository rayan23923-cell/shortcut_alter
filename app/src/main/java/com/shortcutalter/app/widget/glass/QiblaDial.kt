package com.shortcutalter.app.widget.glass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

/** Draws the Qibla compass for the widget: a ring with ticks, N at the top, and a needle
 * pointing [bearing] degrees clockwise from north. Home-screen widgets can't read the
 * compass sensor, so this is a map-style "from north" dial; the live compass is in-app. */
object QiblaDial {
    fun bitmap(bearing: Double, ink: Int, accent: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val radius = size * 0.44f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size * 0.012f
        paint.color = withAlpha(ink, 0x55)
        c.drawCircle(cx, cx, radius, paint)

        for (i in 0 until 72) {
            val major = i % 18 == 0
            val minor = i % 6 == 0
            val a = Math.toRadians(i * 5.0)
            val outer = radius - size * 0.03f
            val inner = outer - size * (if (major) 0.07f else if (minor) 0.045f else 0.022f)
            paint.strokeWidth = size * (if (major) 0.014f else 0.007f)
            paint.color = withAlpha(ink, if (major) 0xFF else if (minor) 0x99 else 0x55)
            paint.strokeCap = Paint.Cap.ROUND
            c.drawLine(
                cx + outer * sin(a).toFloat(), cx - outer * cos(a).toFloat(),
                cx + inner * sin(a).toFloat(), cx - inner * cos(a).toFloat(), paint,
            )
        }

        paint.style = Paint.Style.FILL
        paint.color = ink
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size * 0.09f
        paint.isFakeBoldText = true
        c.drawText("N", cx, cx - radius + size * 0.21f, paint)

        // Needle: a slim kite from the centre to the bearing, with a small square (Kaaba) at the tip.
        val a = Math.toRadians(bearing)
        val tipR = radius - size * 0.14f
        val tipX = cx + tipR * sin(a).toFloat()
        val tipY = cx - tipR * cos(a).toFloat()
        val side = Math.toRadians(bearing + 90)
        val w = size * 0.035f
        val tail = size * 0.08f
        val path = Path().apply {
            moveTo(tipX, tipY)
            lineTo(cx + w * sin(side).toFloat(), cx - w * cos(side).toFloat())
            lineTo(cx - tail * sin(a).toFloat(), cx + tail * cos(a).toFloat())
            lineTo(cx - w * sin(side).toFloat(), cx + w * cos(side).toFloat())
            close()
        }
        paint.color = accent
        c.drawPath(path, paint)
        c.save()
        c.rotate(bearing.toFloat(), tipX, tipY)
        val k = size * 0.045f
        c.drawRect(tipX - k, tipY - k * 2.2f, tipX + k, tipY - k * 0.2f, paint)
        c.restore()
        paint.color = ink
        c.drawCircle(cx, cx, size * 0.025f, paint)
        return bmp
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
}
