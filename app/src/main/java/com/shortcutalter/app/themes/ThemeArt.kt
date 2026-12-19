package com.shortcutalter.app.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Wallpapers and themed icons, all drawn here (no bundled images to license). */
object ThemeArt {
    private const val OPAQUE = 0xFF000000.toInt()

    /** A wallpaper for [theme] at [w]x[h]: the theme's gradient, soft light blobs and,
     * for some themes, a faint eight-point-star lattice. */
    fun wallpaper(theme: WamidTheme, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val stops = theme.wall.toIntArray()
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            color = OPAQUE
            shader = LinearGradient(0f, 0f, w * 0.3f, h.toFloat(), stops, null, Shader.TileMode.CLAMP)
        })
        val blobs = listOf(Triple(0.18f, 0.22f, 0.65f), Triple(0.85f, 0.62f, 0.75f), Triple(0.35f, 0.92f, 0.55f))
        blobs.forEachIndexed { i, (x, y, r) ->
            val color = theme.glow[i % theme.glow.size]
            c.drawCircle(w * x, h * y, w * r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = OPAQUE
                shader = RadialGradient(w * x, h * y, w * r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
            })
        }
        if (theme.pattern) starLattice(c, w, h, theme.glow.first())
        return bmp
    }

    private fun starLattice(c: Canvas, w: Int, h: Int, tone: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w / 540f
            color = (tone and 0x00FFFFFF) or 0x1A000000
        }
        val step = w / 4.5f
        var row = 0
        var y = -step / 2
        while (y < h + step) {
            var x = if (row % 2 == 0) 0f else step / 2
            while (x < w + step) {
                star(c, x, y, step * 0.32f, p)
                x += step
            }
            y += step / 2
            row++
        }
    }

    /** An eight-point star: two overlapping squares. */
    private fun star(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        for (k in 0..1) {
            val path = Path()
            for (i in 0 until 4) {
                val a = Math.toRadians(45.0 * k + 90.0 * i)
                val x = cx + (r * cos(a)).toFloat()
                val y = cy + (r * sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            c.drawPath(path, p)
        }
    }

    fun shapePath(shape: Int, size: Float): Path = when (shape) {
        IconStyle.CIRCLE -> Path().apply { addCircle(size / 2, size / 2, size / 2, Path.Direction.CW) }
        IconStyle.ROUNDED -> Path().apply { addRoundRect(RectF(0f, 0f, size, size), size * 0.24f, size * 0.24f, Path.Direction.CW) }
        IconStyle.LEAF -> Path().apply {
            val big = size * 0.46f
            val small = size * 0.12f
            addRoundRect(RectF(0f, 0f, size, size), floatArrayOf(big, big, small, small, big, big, small, small), Path.Direction.CW)
        }
        else -> squircle(size)
    }

    /** A superellipse (n = 5): the smooth "squircle" plate. */
    private fun squircle(size: Float): Path {
        val path = Path()
        val r = size / 2
        val n = 5.0
        for (i in 0..72) {
            val t = Math.toRadians(i * 5.0)
            val ct = cos(t)
            val st = sin(t)
            val x = r + r * (abs(ct).pow(2 / n) * sign(ct)).toFloat()
            val y = r + r * (abs(st).pow(2 / n) * sign(st)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    /**
     * [icon] restyled for [style]: the theme's plate, then the app's monochrome glyph (API
     * 33 adaptive icons) tinted with the theme colour, else its foreground layer, else the
     * whole icon, centred and scaled to sit inside the plate.
     */
    fun themedIcon(icon: Drawable, style: IconStyle, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val size = px.toFloat()
        val plate = shapePath(style.shape, size)
        c.drawPath(plate, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OPAQUE
            shader = LinearGradient(0f, 0f, 0f, size, style.top, style.bottom, Shader.TileMode.CLAMP)
        })
        c.drawPath(plate, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = size / 64f
            color = 0x33FFFFFF
        })
        c.save()
        c.clipPath(plate)
        val adaptive = icon as? AdaptiveIconDrawable
        val mono = if (adaptive != null && Build.VERSION.SDK_INT >= 33) adaptive.monochrome else null
        when {
            mono != null -> {
                // Adaptive layers are 108dp with the visible 72dp in the middle.
                val pad = (-size * 0.25f).toInt()
                mono.setBounds(pad, pad, px - pad, px - pad)
                mono.colorFilter = PorterDuffColorFilter(style.glyph, PorterDuff.Mode.SRC_IN)
                mono.draw(c)
                mono.colorFilter = null
            }
            adaptive?.foreground != null -> {
                val fg = adaptive.foreground!!
                val pad = (-size * 0.12f).toInt()
                fg.setBounds(pad, pad, px - pad, px - pad)
                fg.draw(c)
            }
            else -> {
                val inset = (size * 0.2f).toInt()
                icon.setBounds(inset, inset, px - inset, px - inset)
                icon.draw(c)
            }
        }
        c.restore()
        return bmp
    }

    fun themedIcon(context: Context, pkg: String, style: IconStyle, px: Int): Bitmap? = runCatching {
        themedIcon(context.packageManager.getApplicationIcon(pkg), style, px)
    }.getOrNull()
}
