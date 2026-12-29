package com.shortcutalter.app.widget.glass.mold

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.annotation.FontRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassSlab
import com.shortcutalter.app.widget.glass.WidgetArt
import com.shortcutalter.app.widget.glass.WidgetFonts
import com.shortcutalter.core.weather.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a [Mold] in its own units. One rule of colour: [ink] in three strengths, one accent and
 * its dimmed self, and wells cut darker into the glass.
 */
class Pen(val c: Canvas, val d: MoldData, val ink: Int, val acc: Int, val w: Float, val h: Float) {
    val lightInk = androidx.core.graphics.ColorUtils.calculateLuminance(ink) > 0.5
    val onAcc = WidgetArt.on(acc)
    val dim = WidgetArt.alpha(ink, 0x99)
    /** Unlit parts. */
    val off = WidgetArt.alpha(ink, 0x3D)
    val accOff = WidgetArt.alpha(acc, 0x66)
    /** A well cut into the glass. */
    val well = if (lightInk) 0x80101012.toInt() else 0x1F000000
    val cx get() = w / 2
    val cy get() = h / 2

    fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    fun stroke(color: Int, width: Float, cap: Paint.Cap = Paint.Cap.ROUND) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width; strokeCap = cap; strokeJoin = Paint.Join.ROUND
    }

    // ---- Words -----------------------------------------------------------------------------

    private fun isArabic(s: String) = s.any { it in '\u0600'..'\u06FF' }
    private val sans by lazy { font(R.font.face_sans) }
    private val readex by lazy { WidgetFonts.typeface(d.context, WidgetFonts.byKey(WidgetFonts.SIGNATURE_KEY)) }
    private val chosen by lazy { d.config.fontKey.takeIf { it.isNotBlank() }?.let { WidgetFonts.typeface(d.context, WidgetFonts.byKey(it)) } }

    /** Digits and Latin in a plain grotesque, Arabic in Readex, or all in the Studio's font. */
    private fun faceFor(s: String) = chosen ?: if (isArabic(s)) readex else sans

    fun type(s: String, size: Float, color: Int = ink, weight: Int = 600, align: Paint.Align = Paint.Align.CENTER, face: Typeface? = null) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = face ?: faceFor(s); textSize = size; this.color = color; textAlign = align
            if (face == null) runCatching { fontVariationSettings = "'wght' ${if (isArabic(s)) min(weight, 700) else weight}" }
        }

    /** The smallest writing that can still be read, about 9 dp on a widget of the usual size. */
    private val least = 9.1f / if (w > 200 && w / h > 1.3f) 330f / w else 160f / max(w, h)

    /** One line whose capitals are centred on [y], shrunk to [maxW] and, once that would make it
     * too small to read, cut short instead. Answers its width. */
    fun text(
        words: String, x: Float, y: Float, size: Float, color: Int = ink, weight: Int = 600, align: Paint.Align = Paint.Align.CENTER,
        maxW: Float = w * 0.88f, face: Typeface? = null,
    ): Float {
        var s = words
        val p = type(s, size, color, weight, align, face)
        val wide = p.measureText(s)
        if (wide > maxW) {
            p.textSize = max(size * maxW / wide, min(size, least))
            if (p.measureText(s) > maxW + 0.5f) s = android.text.TextUtils.ellipsize(s, android.text.TextPaint(p), maxW, android.text.TextUtils.TruncateAt.END).toString()
        }
        d.said += s
        d.wrote(s, p.textSize)
        val b = Rect().also { p.getTextBounds("0", 0, 1, it) }
        c.drawText(s, x, y - b.exactCenterY(), p)
        return min(wide, maxW)
    }
    fun left(s: String, x: Float, y: Float, size: Float, color: Int = ink, weight: Int = 600, maxW: Float = w - x - 8) = text(s, x, y, size, color, weight, Paint.Align.LEFT, maxW)
    fun right(s: String, x: Float, y: Float, size: Float, color: Int = ink, weight: Int = 600, maxW: Float = x - 8) = text(s, x, y, size, color, weight, Paint.Align.RIGHT, maxW)

    /** A paragraph of at most [lines], centred on [y] or starting there. */
    fun para(
        s: String, l: Float, y: Float, width: Float, size: Float, color: Int = ink, weight: Int = 600, lines: Int = 4,
        align: android.text.Layout.Alignment = android.text.Layout.Alignment.ALIGN_CENTER, middle: Boolean = true,
    ) {
        d.said += s
        // Laid out ten times larger: line metrics are whole numbers.
        var k = size
        lateinit var box: android.text.StaticLayout
        repeat(4) {
            val p = android.text.TextPaint(type(s, k * 10, color, weight, Paint.Align.LEFT))
            box = android.text.StaticLayout.Builder.obtain(s, 0, s.length, p, (width * 10).toInt()).setAlignment(align)
                .setLineSpacing(0f, if (isArabic(s)) 0.95f else 1.08f).setIncludePad(false).build()
            if (box.lineCount > lines) k *= 0.86f
        }
        if (box.lineCount > lines) {
            val p = android.text.TextPaint(type(s, k * 10, color, weight, Paint.Align.LEFT))
            box = android.text.StaticLayout.Builder.obtain(s, 0, s.length, p, (width * 10).toInt()).setAlignment(align)
                .setIncludePad(false).setMaxLines(lines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        }
        d.wrote(s, k)
        c.save(); c.translate(l, if (middle) y - box.height / 20f else y); c.scale(0.1f, 0.1f); box.draw(c); c.restore()
    }

    fun font(@FontRes res: Int): Typeface = synchronized(fonts) { fonts.getOrPut(res) { runCatching { ResourcesCompat.getFont(d.context, res) }.getOrNull() ?: Typeface.DEFAULT_BOLD } }

    // ---- Bodies ----------------------------------------------------------------------------

    fun rr(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        val p = Path().apply { val q = min(radius, min(r - l, b - t) / 2); addRoundRect(RectF(l, t, r, b), q, q, Path.Direction.CW) }
        body(p, color)
    }
    fun disc(x: Float, y: Float, r: Float, color: Int) = body(Path().apply { addCircle(x, y, r, Path.Direction.CW) }, color)

    /** Solid colours stand a little above the glass; everything see-through lies in it. */
    fun body(p: Path, color: Int, depth: Float = 0.75f) {
        if (color ushr 24 == 255) GlassSlab.raised(c, p, color, depth) else c.drawPath(p, fill(color))
    }

    /** A pane on the pane: lit at its top left, with a hair of a rim. */
    fun gloss(l: Float, t: Float, r: Float, b: Float, radius: Float) {
        val q = min(radius, min(r - l, b - t) / 2)
        val box = RectF(l, t, r, b)
        c.drawRoundRect(box, q, q, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(l, t, r, b, WidgetArt.alpha(ink, 0x66), WidgetArt.alpha(ink, 0x17), Shader.TileMode.CLAMP)
        })
        rim(Path().apply { addRoundRect(RectF(box).apply { inset(.25f, .25f) }, q, q, Path.Direction.CW) }, 0.5f)
    }

    /** The bright line on an edge, strongest at the two corners that face the light. */
    fun rim(p: Path, width: Float) {
        val b = RectF().also { p.computeBounds(it, true) }
        c.drawPath(p, stroke(0, width).apply {
            color = 0xFF000000.toInt()
            shader = LinearGradient(b.left, b.top, b.right, b.bottom, intArrayOf(0xE6FFFFFF.toInt(), 0x1FFFFFFF, 0xE6FFFFFF.toInt()), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        })
    }

    /** A bar in a groove, filled from the left. */
    fun bar(l: Float, t: Float, r: Float, b: Float, part: Float, on: Int = acc, rest: Int = accOff) {
        val q = (b - t) / 2
        rr(l, t, r, b, q, rest)
        if (part > 0f) rr(l, t, l + max(b - t, (r - l) * part.coerceIn(0f, 1f)), b, q, on)
    }

    /** A capsule of glass with the reading lying inside it. */
    fun capsule(l: Float, t: Float, r: Float, b: Float, part: Float) {
        gloss(l, t, r, b, (b - t) / 2)
        val i = (b - t) * 0.16f
        bar(l + i, t + i, r - i, b - i, part, acc, 0)
    }

    /** [count] dots in rows of [cols], the first [lit] of them on. */
    fun dots(l: Float, t: Float, stepX: Float, stepY: Float, r: Float, cols: Int, count: Int, lit: Int, on: Int = ink, rest: Int = off) {
        val a = Path(); val b = Path()
        for (i in 0 until count) (if (i < lit) a else b).addCircle(l + (i % cols) * stepX, t + (i / cols) * stepY, r, Path.Direction.CW)
        c.drawPath(b, fill(rest)); if (!a.isEmpty) body(a, on, r * .1f)
    }

    fun arc(x: Float, y: Float, r: Float, from: Float, sweep: Float, color: Int, width: Float) =
        c.drawArc(RectF(x - r, y - r, x + r, y + r), from, sweep, false, stroke(color, width))

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float, cap: Paint.Cap = Paint.Cap.ROUND) = c.drawLine(x1, y1, x2, y2, stroke(color, width, cap))

    /** Fills everything left of (or, standing, below) the reading. */
    fun flood(part: Float, color: Int = acc, standing: Boolean = false) {
        val p = part.coerceIn(0f, 1f)
        if (standing) c.drawRect(0f, h * (1 - p), w, h, sheen(color)) else c.drawRect(0f, 0f, w * p, h, sheen(color))
    }
    private fun sheen(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 0f, h, androidx.core.graphics.ColorUtils.blendARGB(color, -1, .14f), androidx.core.graphics.ColorUtils.blendARGB(color, 0xFF000000.toInt(), .06f), Shader.TileMode.CLAMP)
    }

    fun icon(@DrawableRes res: Int, x: Float, y: Float, size: Float, color: Int = ink) {
        val dr = ContextCompat.getDrawable(d.context, res)?.mutate() ?: return
        dr.setTint(color or 0xFF000000.toInt()); dr.alpha = color ushr 24
        // Drawn large and scaled: a drawable's bounds are whole numbers.
        c.save(); c.translate(x - size / 2, y - size / 2); c.scale(size / 200, size / 200); dr.setBounds(0, 0, 200, 200); dr.draw(c); c.restore()
    }

    fun picture(b: Bitmap, p: Path, box: RectF) {
        val m = Matrix(); val s = max(box.width() / b.width, box.height() / b.height)
        m.setScale(s, s); m.postTranslate(box.centerX() - b.width * s / 2, box.centerY() - b.height * s / 2)
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) } })
    }

    // ---- Small things of our own -------------------------------------------------------------

    /** Wamid's smile: two eyes and a mouth in a ring. */
    fun smile(x: Float, y: Float, r: Float, color: Int = acc, t: Float = r * .16f, mood: Float = 1f) {
        c.drawCircle(x, y, r - t / 2, stroke(color, t))
        for (s in listOf(-1, 1)) c.drawCircle(x + s * r * .32f, y - r * .16f, r * .11f, fill(color))
        val k = r * .34f
        c.drawPath(Path().apply { moveTo(x - k, y + r * .2f + (1 - mood) * r * .12f); quadTo(x, y + r * (.2f + .42f * mood), x + k, y + r * .2f + (1 - mood) * r * .12f) }, stroke(color, t * .85f))
    }

    /** The sun as a disc in a soft rosette. */
    fun sun(x: Float, y: Float, r: Float) {
        c.drawPath(Cuts.wavy(12, .075)(2 * r, 2 * r).apply { offset(x - r, y - r) }, fill(accOff))
        disc(x, y, r * .6f, acc)
    }

    fun moon(x: Float, y: Float, r: Float, color: Int = acc) = body(Path().apply {
        addCircle(x, y, r, Path.Direction.CW); op(Path().apply { addCircle(x + r * .5f, y - r * .35f, r * .82f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
    }, color, r * .03f)

    fun cloud(x: Float, y: Float, s: Float, color: Int) {
        val p = Path().apply { addRoundRect(RectF(x - s * .5f, y - s * .02f, x + s * .5f, y + s * .32f), s * .17f, s * .17f, Path.Direction.CW) }
        p.op(Path().apply { addCircle(x + s * .08f, y - s * .02f, s * .27f, Path.Direction.CW) }, Path.Op.UNION)
        p.op(Path().apply { addCircle(x - s * .22f, y + s * .08f, s * .18f, Path.Direction.CW) }, Path.Op.UNION)
        c.drawPath(p, fill(color))
    }

    /** The sky in one glyph, [s] wide. */
    fun sky(cond: WeatherCondition, day: Boolean, x: Float, y: Float, s: Float) {
        val dark = androidx.core.graphics.ColorUtils.blendARGB(acc, 0xFF101010.toInt(), .52f)
        fun lamp(lx: Float, ly: Float, r: Float) = if (day) sun(lx, ly, r) else moon(lx, ly, r * .85f)
        when (cond) {
            WeatherCondition.CLEAR -> lamp(x, y, s * .46f)
            WeatherCondition.PARTLY_CLOUDY -> { cloud(x + s * .06f, y + s * .1f, s * .88f, dark); lamp(x - s * .2f, y - s * .14f, s * .27f) }
            WeatherCondition.CLOUDY, WeatherCondition.FOG -> {
                cloud(x + s * .12f, y - s * .12f, s * .7f, accOff); cloud(x - s * .06f, y + s * .06f, s * .8f, dark)
                if (cond == WeatherCondition.FOG) for (i in 0..1) line(x - s * .36f, y + s * (.46f + i * .11f), x + s * .3f, y + s * (.46f + i * .11f), accOff, s * .05f)
            }
            else -> {
                cloud(x, y - s * .1f, s * .88f, dark)
                when (cond) {
                    WeatherCondition.SNOW -> for (i in -1..1) c.drawCircle(x + i * s * .22f, y + s * (if (i == 0) .42f else .34f), s * .05f, fill(acc))
                    WeatherCondition.STORM -> c.drawPath(Path().apply { moveTo(x + s * .08f, y + s * .02f); lineTo(x - s * .12f, y + s * .3f); lineTo(x + s * .02f, y + s * .3f); lineTo(x - s * .06f, y + s * .52f); lineTo(x + s * .18f, y + s * .2f); lineTo(x + s * .04f, y + s * .2f); close() }, fill(acc))
                    else -> for (i in -1..1) line(x + i * s * .22f, y + s * .32f, x + i * s * .22f - s * .05f, y + s * .45f, acc, s * .06f)
                }
            }
        }
    }

    /** From (x, y), [deg] clockwise from the top, [r] away. */
    fun px(x: Float, deg: Float, r: Float) = x + (sin(deg * PI / 180) * r).toFloat()
    fun py(y: Float, deg: Float, r: Float) = y - (cos(deg * PI / 180) * r).toFloat()

    companion object { private val fonts = HashMap<Int, Typeface>() }
}
