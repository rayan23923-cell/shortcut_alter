package com.shortcutalter.app.wallpapers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import androidx.annotation.StringRes
import com.shortcutalter.app.R

/**
 * Wallpapers of coloured light behind ribbed glass, drawn on the phone at its own size. The
 * colours are [blobs] of light over [base]; each rib then shows a squeezed, shifted slice of
 * them, as a real fluted pane does, with a lit and a shaded side.
 */
enum class RibbedGlass(@StringRes val label: Int, val base: Int, val upright: Boolean, val ribs: Int, private val blobs: List<Blob>) {
    EMBER(
        R.string.ribbed_ember, 0xFF120302.toInt(), false, 46,
        listOf(Blob(0.75f, 0.12f, 0.75f, 0xFFFF1E1E), Blob(0.15f, 0.55f, 0.6f, 0xFFFF5A36), Blob(0.05f, 0.35f, 0.3f, 0xFFFFD9A8), Blob(0.95f, 0.85f, 0.55f, 0xFFB30012)),
    ),
    VIOLET(
        R.string.ribbed_violet, 0xFF1A1060.toInt(), false, 54,
        listOf(Blob(0.45f, 0.48f, 0.75f, 0xFFFF4AC0), Blob(0.95f, 0.65f, 0.5f, 0xFFFF2D6E), Blob(0.1f, 0.1f, 0.7f, 0xFF4A2BD8), Blob(0.4f, 0.98f, 0.5f, 0xFF2A36C8)),
    ),
    CITRUS(
        R.string.ribbed_citrus, 0xFF5E1038.toInt(), false, 54,
        listOf(Blob(0.5f, 0.02f, 0.85f, 0xFF39B21D), Blob(0.6f, 0.42f, 0.8f, 0xFFFFC400), Blob(0.2f, 0.66f, 0.6f, 0xFFFF8F00), Blob(0.7f, 0.98f, 0.6f, 0xFFA3164F)),
    ),
    COPPER(
        R.string.ribbed_copper, 0xFF070505.toInt(), true, 15,
        listOf(Blob(0.75f, 0.3f, 0.6f, 0xFFFF7A1A), Blob(0.2f, 0.75f, 0.45f, 0xFFCFE0CF), Blob(0.95f, 0.8f, 0.4f, 0xFFE05A00), Blob(0.05f, 0.1f, 0.35f, 0xFF7A2A08)),
    ),
    TIDE(
        R.string.ribbed_tide, 0xFF020A1E.toInt(), true, 17,
        listOf(Blob(0.25f, 0.2f, 0.7f, 0xFF00AEFF), Blob(0.85f, 0.5f, 0.6f, 0xFF1240FF), Blob(0.3f, 0.85f, 0.45f, 0xFF00E0C0), Blob(0.95f, 0.05f, 0.3f, 0xFFB8F0FF)),
    ),
    SMOKE(
        R.string.ribbed_smoke, 0xFF060607.toInt(), true, 21,
        listOf(Blob(0.7f, 0.18f, 0.6f, 0xFF6E7078), Blob(0.15f, 0.6f, 0.5f, 0xFF3A3C44), Blob(0.9f, 0.9f, 0.45f, 0xFF52545C)),
    );

    /** A pool of light: centre and radius as shares of the picture's width and height. */
    data class Blob(val x: Float, val y: Float, val r: Float, val color: Long)

    fun draw(w: Int, h: Int): Bitmap {
        // The light itself is soft, so it is drawn small and stretched.
        val sw = 180
        val sh = (sw * h / w.toFloat()).toInt().coerceAtLeast(1)
        val light = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        Canvas(light).apply {
            drawColor(base)
            blobs.forEach { b ->
                val c = b.color.toInt()
                val clear = c and 0x00FFFFFF
                val r = b.r * maxOf(sw.toFloat(), sh * 0.62f)
                drawPaint(Paint().apply {
                    color = 0xFF000000.toInt()
                    shader = RadialGradient(b.x * sw, b.y * sh, r, intArrayOf(c, (c and 0x00FFFFFF) or 0x99000000.toInt(), clear), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                })
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
        val length = if (upright) w else h
        val step = length / ribs.toFloat()
        val source = (if (upright) sw else sh) / ribs.toFloat()
        // How many ribs' worth of light each rib gathers: that overlap is the glass effect.
        val reach = if (upright) 4.5f else 5.5f
        for (i in 0 until ribs) {
            val from = (i * step).toInt()
            val to = if (i == ribs - 1) length else ((i + 1) * step).toInt()
            val max = if (upright) sw else sh
            val span = (source * reach).coerceAtMost(max.toFloat())
            val start = ((i + 0.5f) * source - span / 2).coerceIn(0f, max - span)
            val a = start.toInt()
            val b = (start + span).toInt().coerceIn(a + 1, max)
            if (upright) canvas.drawBitmap(light, Rect(a, 0, b, sh), Rect(from, 0, to, h), smooth)
            else canvas.drawBitmap(light, Rect(0, a, sw, b), Rect(0, from, w, to), smooth)
        }
        // One rib's own shading, repeated.
        canvas.drawPaint(Paint().apply {
            color = 0xFF000000.toInt()
            shader = LinearGradient(
                0f, 0f, if (upright) step else 0f, if (upright) 0f else step,
                intArrayOf(0x40FFFFFF, 0x00FFFFFF, 0x00000000, 0x59000000), floatArrayOf(0f, 0.22f, 0.55f, 1f), Shader.TileMode.REPEAT,
            )
        })
        light.recycle()
        return out
    }
}
