package com.shortcutalter.app.widget.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.sin

/**
 * Bitmaps for the media and sound-effect widgets (RemoteViews can't draw on their own):
 * spectrum bars, a record disc with a progress ring, and the equalizer curve. The bars are
 * a decorative animation keyed to the track and position, not a live analysis of the
 * audio (that would need the microphone permission).
 */
object MediaArt {

    fun visualizer(w: Int, h: Int, seed: Int, step: Long, playing: Boolean, accent: Int, ink: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val count = 28
        val gap = w / (count * 4f)
        val bw = (w - gap * (count - 1)) / count
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, h.toFloat(), 0f, 0f, accent, (ink and 0x00FFFFFF) or 0xCC000000.toInt(), Shader.TileMode.CLAMP)
        }
        for (i in 0 until count) {
            val wave = 0.5f + 0.5f * sin(i * 0.55f + seed * 0.13f + step * 0.9f)
            val jitter = (abs((seed * 31 + i * 17 + step * 7).toInt()) % 100) / 100f
            val envelope = 1f - abs(i - count / 2.5f) / count
            val level = if (playing) (0.15f + 0.85f * (0.55f * wave + 0.45f * jitter) * (0.5f + envelope)).coerceIn(0.08f, 1f) else 0.08f + 0.04f * wave
            val bh = h * level
            val x = i * (bw + gap)
            c.drawRoundRect(RectF(x, h - bh, x + bw, h.toFloat()), bw / 2, bw / 2, paint)
        }
        return bmp
    }

    fun disc(size: Int, art: Bitmap?, fraction: Float, accent: Int, ink: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val ring = s * 0.06f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Progress ring.
        p.style = Paint.Style.STROKE
        p.strokeWidth = ring
        p.strokeCap = Paint.Cap.ROUND
        p.color = (ink and 0x00FFFFFF) or 0x33000000
        val oval = RectF(ring / 2, ring / 2, s - ring / 2, s - ring / 2)
        c.drawArc(oval, 0f, 360f, false, p)
        p.color = accent
        c.drawArc(oval, -90f, 360f * fraction.coerceIn(0f, 1f), false, p)
        // Record.
        val inset = ring * 1.8f
        val disc = RectF(inset, inset, s - inset, s - inset)
        p.style = Paint.Style.FILL
        if (art != null) {
            val shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = disc.width() / minOf(art.width, art.height)
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate(disc.left, disc.top) })
            p.shader = shader
            c.drawOval(disc, p)
            p.shader = null
        } else {
            p.color = 0xFF17181C.toInt()
            c.drawOval(disc, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = s * 0.006f
            p.color = 0x22FFFFFF
            var r = disc.width() / 2 * 0.92f
            while (r > disc.width() * 0.2f) {
                c.drawCircle(s / 2, s / 2, r, p)
                r -= s * 0.035f
            }
            p.style = Paint.Style.FILL
            p.color = accent
            c.drawCircle(s / 2, s / 2, disc.width() * 0.17f, p)
        }
        p.color = 0xFF0E0E10.toInt()
        c.drawCircle(s / 2, s / 2, s * 0.03f, p)
        return bmp
    }

    fun eqCurve(w: Int, h: Int, levels: IntArray, minMb: Int, maxMb: Int, enabled: Boolean, accent: Int, ink: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (ink and 0x00FFFFFF) or 0x26000000; strokeWidth = h / 90f }
        c.drawLine(0f, h / 2f, w.toFloat(), h / 2f, grid)
        if (levels.isEmpty()) return bmp
        val pad = h * 0.12f
        fun y(mb: Int) = pad + (h - 2 * pad) * (1f - (mb - minMb).toFloat() / (maxMb - minMb).coerceAtLeast(1))
        val xs = FloatArray(levels.size) { if (levels.size == 1) w / 2f else w * (0.08f + 0.84f * it / (levels.size - 1)) }
        val path = Path().apply {
            moveTo(0f, y(levels.first()))
            lineTo(xs[0], y(levels[0]))
            for (i in 1 until levels.size) {
                val mx = (xs[i - 1] + xs[i]) / 2
                cubicTo(mx, y(levels[i - 1]), mx, y(levels[i]), xs[i], y(levels[i]))
            }
            lineTo(w.toFloat(), y(levels.last()))
        }
        val color = if (enabled) accent else (ink and 0x00FFFFFF) or 0x66000000
        val fill = Path(path).apply { lineTo(w.toFloat(), h.toFloat()); lineTo(0f, h.toFloat()); close() }
        c.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), (color and 0x00FFFFFF) or 0x55000000, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = h / 30f; this.color = color; strokeCap = Paint.Cap.ROUND
        })
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        xs.forEachIndexed { i, x -> c.drawCircle(x, y(levels[i]), h / 22f, dot) }
        return bmp
    }
}
