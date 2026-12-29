package com.shortcutalter.app.widget.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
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
import kotlin.math.max
import kotlin.math.min

/**
 * A pane of glass with a body: cut to any outline, lit from the top left, thick at its edge and
 * floating a little above the wallpaper. A widget can't blur what is behind it, so depth comes
 * from what light does to a slab: a bright rim, a shaded far side, a glow where light leaves,
 * fine grain, and a soft shadow underneath.
 */
object GlassSlab {
    /** Room around the glass for its shadow, in dp. */
    const val MARGIN_DP = 5f

    private const val CACHE_BYTES = 12 * 1024 * 1024
    private val cache = object : android.util.LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** The slab for a [w]×[h] px widget at [k] px per dp. [key] must name everything [outline] depends on. */
    fun of(key: String, w: Int, h: Int, k: Float, style: GlassWidgetStyle, outline: () -> Path): Bitmap {
        val full = "$key|$w|$h|$k|${style.tint}|${style.opacity}"
        synchronized(cache) { cache.get(full) }?.let { return it }
        return draw(max(1, w), max(1, h), k, style, outline()).also { synchronized(cache) { cache.put(full, it) } }
    }

    private fun draw(w: Int, h: Int, k: Float, style: GlassWidgetStyle, path: Path): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val box = RectF().also { path.computeBounds(it, true) }
        val outside = Path(path).apply { toggleInverseFillType() }
        val cut = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }

        // The shadow lies only outside: seen through the glass it would just look dirty.
        c.saveLayer(null, null)
        c.save(); c.translate(0f, 1.8f * k)
        c.drawPath(path, blurred(0x8C000000.toInt(), 3f * k))
        c.restore()
        c.drawPath(path, cut)
        c.restore()

        c.saveLayer(null, null)
        val dark = isDark(style)
        val solid = style.opacity >= SOLID_FROM
        val a = style.paneAlpha
        fun tint(part: Float) = (style.tint and 0xFFFFFF) or ((a * part).toInt().coerceIn(0, 255) shl 24)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(box.left, box.top, box.right, box.bottom,
                if (solid) intArrayOf(tint(1f), tint(1f), tint(1f)) else if (dark) intArrayOf(tint(1.18f), tint(1f), tint(0.72f)) else intArrayOf(tint(0.62f), tint(0.30f), tint(1f)),
                floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)
        })
        // Light gathers where it enters and where it leaves.
        glow(c, box.left + box.width() * 0.18f, box.top, max(box.width(), box.height()) * 0.55f, if (dark) 0x26 else 0x4D)
        glow(c, box.right - box.width() * 0.12f, box.bottom, max(box.width(), box.height()) * 0.45f, if (dark) 0x1C else 0x40)
        c.drawPath(path, Paint().apply { shader = grain; alpha = if (dark) 0x0A else 0x10 })
        if (dark) {
            // Dark glass is thin and polished: a breath of light inside its edge and a hair of a rim.
            inner(c, outside, 0f, 1.4f * k, 2.6f * k, 0x4DFFFFFF)
            inner(c, outside, 0f, -2f * k, 3.5f * k, 0x47000000)
            rim(c, path, k)
            c.drawPath(outside, cut)
            c.restore()
            return out
        }

        // Thickness: the near edge catches light on its inner side, the far edge falls into shade.
        inner(c, outside, 0f, 3.5f * k, 4.5f * k, 0x80FFFFFF.toInt())
        inner(c, outside, -1.5f * k, -4.5f * k, 5f * k, 0x59000000)
        // The refracted line that runs just inside the rim.
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; strokeWidth = 7f * k; color = 0x1FFFFFFF
        })
        // The rim itself, brightest facing the light.
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; strokeWidth = 2.8f * k
            shader = LinearGradient(box.left, box.top, box.right, box.bottom,
                intArrayOf(0xFAFFFFFF.toInt(), 0x59FFFFFF, 0x38FFFFFF, 0x8CFFFFFF.toInt(), 0xE6FFFFFF.toInt()),
                floatArrayOf(0f, 0.32f, 0.55f, 0.8f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawPath(outside, cut)
        c.restore()
        return out
    }

    private fun isDark(style: GlassWidgetStyle) = androidx.core.graphics.ColorUtils.calculateLuminance(style.tint or 0xFF000000.toInt()) < 0.12

    /** The polished edge of dark glass: white at the two corners that face the light, gone between them. */
    fun rim(c: Canvas, path: Path, k: Float) {
        val b = RectF().also { path.computeBounds(it, true) }
        c.save(); c.clipPath(path)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; strokeWidth = 2f * k
            shader = LinearGradient(b.left, b.top, b.right, b.bottom,
                intArrayOf(0xF2FFFFFF.toInt(), 0x73FFFFFF, 0x1FFFFFFF, 0x73FFFFFF, 0xF2FFFFFF.toInt()), floatArrayOf(0f, .25f, .5f, .75f, 1f), Shader.TileMode.CLAMP)
        })
        c.restore()
    }

    private fun blurred(color: Int, radius: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; maskFilter = BlurMaskFilter(max(0.5f, radius), BlurMaskFilter.Blur.NORMAL)
    }

    private fun inner(c: Canvas, outside: Path, dx: Float, dy: Float, radius: Float, color: Int) {
        c.save(); c.translate(dx, dy); c.drawPath(bounded(outside, c), blurred(color, radius)); c.restore()
    }

    /** An inverse path as a finite one: blur can't work on an endless area. */
    private fun bounded(outside: Path, c: Canvas): Path {
        val pad = max(c.width, c.height) * 0.5f
        return Path(outside).apply {
            toggleInverseFillType()
            val hole = Path(this)
            reset(); fillType = Path.FillType.WINDING
            addRect(-pad, -pad, c.width + pad, c.height + pad, Path.Direction.CW)
            op(hole, Path.Op.DIFFERENCE)
        }
    }

    private fun glow(c: Canvas, x: Float, y: Float, r: Float, alpha: Int) {
        if (r <= 0f) return
        c.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(x, y, r, WidgetArt.alpha(Color.WHITE, alpha), 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
    }

    /** Frost: a small tile of fixed noise. */
    private val grain: BitmapShader by lazy {
        val n = 96
        val rnd = java.util.Random(7)
        val px = IntArray(n * n) { if (rnd.nextBoolean()) WidgetArt.alpha(Color.WHITE, rnd.nextInt(256)) else WidgetArt.alpha(Color.BLACK, rnd.nextInt(200)) }
        BitmapShader(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    /** Above this opacity a pane is one even colour with only its edges shaded. */
    private const val SOLID_FROM = 60

    // ---- Outlines -------------------------------------------------------------------------

    /** The outline of one of the [GlassShapes] in [box]. */
    fun outline(shape: Int, box: RectF, k: Float): Path = Path().apply {
        val short = min(box.width(), box.height())
        when (shape) {
            GlassShapes.CIRCLE -> addCircle(box.centerX(), box.centerY(), short / 2, Path.Direction.CW)
            GlassShapes.PILL -> addRoundRect(box, short / 2, short / 2, Path.Direction.CW)
            else -> {
                val r = min(short / 2, when (shape) { 1 -> 14f; 2 -> 4f; else -> GlassWidgetRenderer.TILE_RADIUS_DP } * k)
                addRoundRect(box, r, r, Path.Direction.CW)
            }
        }
    }

    /** Joins [parts] into one body, rounding the inner corners where they meet by [r]. */
    fun melt(r: Float, vararg parts: Path): Path {
        val all = Path()
        parts.forEach { all.op(it, Path.Op.UNION) }
        return shrink(grow(all, r), r)
    }

    fun grow(path: Path, by: Float): Path {
        val ring = Path().also { ringPaint(by).getFillPath(path, it) }
        return Path(path).apply { op(ring, Path.Op.UNION) }
    }

    private fun shrink(path: Path, by: Float): Path {
        val ring = Path().also { ringPaint(by).getFillPath(path, it) }
        return Path(path).apply { op(ring, Path.Op.DIFFERENCE) }
    }

    private fun ringPaint(by: Float) = Paint().apply { style = Paint.Style.STROKE; strokeWidth = by * 2; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }

    // ---- Things that stand on the glass ---------------------------------------------------

    /** Draws [path] as a solid raised body: it casts a shadow, and is lit from above. */
    fun raised(c: Canvas, path: Path, color: Int, depth: Float) {
        val b = RectF().also { path.computeBounds(it, true) }
        if (b.isEmpty || depth <= 0f) return
        val opaque = Color.alpha(color) == 255
        if (opaque) {
            c.save(); c.translate(0f, depth * 0.9f)
            c.drawPath(path, blurred(0x61000000, depth * 1.1f))
            c.restore()
        }
        val pad = depth * 2
        c.saveLayer(b.left - pad, b.top - pad, b.right + pad, b.bottom + pad, null)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, b.top, 0f, b.bottom, mix(color, Color.WHITE, if (opaque) 0.22f else 0f), mix(color, Color.BLACK, if (opaque) 0.10f else 0f), Shader.TileMode.CLAMP)
        })
        // Bevel: a lit upper lip and a shaded lower one, kept inside the body.
        val hole = Path().apply { addRect(b.left - pad * 2, b.top - pad * 2, b.right + pad * 2, b.bottom + pad * 2, Path.Direction.CW); op(path, Path.Op.DIFFERENCE) }
        val atop = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        c.save(); c.translate(0f, -depth * 0.7f); c.drawPath(hole, blurred(if (opaque) 0x57000000 else 0x26000000, depth * 0.6f).apply { xfermode = atop }); c.restore()
        c.save(); c.translate(0f, depth * 0.55f); c.drawPath(hole, blurred(0xCCFFFFFF.toInt(), depth * 0.4f).apply { xfermode = atop }); c.restore()
        c.restore()
    }

    /** A drawing made to stand up: light on its upper edges and shade on its lower ones. */
    fun emboss(art: Bitmap, depth: Float): Bitmap {
        val out = art.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val shift = IntArray(2)
        val soft = art.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(max(0.5f, depth * 0.7f), BlurMaskFilter.Blur.NORMAL) }, shift)
        val atop = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
        val cut = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        for ((dy, color) in listOf(-depth to 0x4D000000, depth to 0xB3FFFFFF.toInt())) {
            c.saveLayer(null, atop)
            c.drawColor(color)
            c.drawBitmap(soft, shift[0].toFloat(), shift[1] + dy, cut)
            c.restore()
        }
        return out
    }

    private fun mix(a: Int, b: Int, t: Float) = androidx.core.graphics.ColorUtils.blendARGB(a, (b and 0xFFFFFF) or (a and 0xFF000000.toInt()), t)
}
