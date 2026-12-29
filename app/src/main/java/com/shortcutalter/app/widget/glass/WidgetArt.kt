package com.shortcutalter.app.widget.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * The drawn parts of the signature designs (see tools/widgets/generate_signature_layouts.py):
 * battery capsules and bulb, the year in dots, the squircle clock face, text posters, and the
 * shapes photos, covers and app icons are cut into. Flat colour, no outlines, no gloss.
 */
object WidgetArt {
    fun alpha(color: Int, a: Int) = (color and 0x00FFFFFF) or (a shl 24)

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun blank(w: Int, h: Int) = Bitmap.createBitmap(max(1, w), max(1, h), Bitmap.Config.ARGB_8888)

    /** Black or white, whichever reads on a solid disc of [color]. */
    fun on(color: Int): Int =
        if (androidx.core.graphics.ColorUtils.calculateLuminance(color or (0xFF shl 24)) > 0.32) 0xFF101114.toInt() else Color.WHITE

    /** Upright capsules filled up to [level]; [framed] adds the battery's body around them. */
    fun capsules(w: Int, h: Int, count: Int, level: Float, ink: Int, framed: Boolean): Bitmap {
        val bmp = blank(w, h)
        val c = Canvas(bmp)
        val pad = if (framed) h * 0.13f else 0f
        if (framed) c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h * 0.36f, h * 0.36f, fill(alpha(ink, 0x73)))
        val gap = (w - 2 * pad) / count * 0.16f
        val bw = (w - 2 * pad - gap * (count - 1)) / count
        for (i in 0 until count) {
            val x = pad + i * (bw + gap)
            val rect = RectF(x, pad, x + bw, h - pad)
            val r = bw / 2
            val part = (level.coerceIn(0f, 1f) * count - i).coerceIn(0f, 1f)
            // Framed: the empty ones are holes in the body, showing the glass behind.
            c.drawRoundRect(rect, r, r, if (framed) fill(0).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) } else fill(alpha(ink, 0x66)))
            if (part > 0f) {
                val top = rect.bottom - max(bw, rect.height() * part)
                c.drawRoundRect(RectF(rect.left, top, rect.right, rect.bottom), r, r, fill(ink or (0xFF shl 24)))
            }
        }
        return bmp
    }

    /** A round bulb filled with [accent] up to [level], its surface tilted a little. */
    fun bulb(size: Int, level: Float, accent: Int, ink: Int): Bitmap {
        val bmp = blank(size, size)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val ring = s * 0.045f
        c.drawCircle(s / 2, s / 2, s / 2 - ring / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = ring; color = alpha(ink, 0x80)
        })
        val r = s / 2 - ring * 2.4f
        c.save()
        c.clipPath(Path().apply { addCircle(s / 2, s / 2, r, Path.Direction.CW) })
        val y = s / 2 + r - 2 * r * level.coerceIn(0f, 1f)
        val tilt = if (level > 0.96f || level < 0.04f) 0f else r * 0.16f
        c.drawPath(Path().apply { moveTo(0f, y + tilt); lineTo(s, y - tilt); lineTo(s, s); lineTo(0f, s); close() }, fill(accent or (0xFF shl 24)))
        c.restore()
        return bmp
    }

    /** One dot per day of the year: past days bright, today in the accent, the rest faint. */
    fun yearDots(w: Int, h: Int, day: Int, days: Int, accent: Int, ink: Int): Bitmap {
        val bmp = blank(w, h)
        val c = Canvas(bmp)
        val cols = (1..days).first { cols -> val cell = w.toFloat() / cols; kotlin.math.ceil(days / cols.toFloat()) * cell <= h }
        val cell = w.toFloat() / cols
        for (i in 0 until days) {
            val color = when {
                i + 1 == day -> accent or (0xFF shl 24)
                i + 1 < day -> ink or (0xFF shl 24)
                else -> alpha(ink, 0x40)
            }
            c.drawCircle((i % cols + 0.5f) * cell, (i / cols + 0.5f) * cell, cell * if (i + 1 == day) 0.46f else 0.34f, fill(color))
        }
        return bmp
    }

    /** Four round lobes, the badge and photo shape. */
    fun cloverPath(size: Float, inset: Float = 0f): Path {
        val r = size * 0.27f
        val near = r + inset
        val far = size - r - inset
        val lobe = r
        return Path().apply {
            addCircle(size / 2, near, lobe, Path.Direction.CW)
            listOf(near to size / 2, far to size / 2, size / 2 to far).forEach { (x, y) ->
                op(Path().apply { addCircle(x, y, lobe, Path.Direction.CW) }, Path.Op.UNION)
            }
            op(Path().apply { addRect(size * 0.3f, size * 0.3f, size * 0.7f, size * 0.7f, Path.Direction.CW) }, Path.Op.UNION)
        }
    }

    /** Three overlapping capsules stepping down, the second photo shape. */
    private fun stairsPath(size: Float): Path = Path().apply {
        val h = size * 0.44f
        val starts = listOf(0f to 0.62f, 0.10f to 0.86f, 0.30f to 1f)
        starts.forEachIndexed { i, (from, to) ->
            val y = i * size * 0.28f
            val p = Path().apply { addRoundRect(RectF(size * from, y, size * to, y + h), h / 2, h / 2, Path.Direction.CW) }
            if (i == 0) set(p) else op(p, Path.Op.UNION)
        }
    }

    fun badge(size: Int, accent: Int): Bitmap {
        val bmp = blank(size, size)
        val c = Canvas(bmp)
        val s = size.toFloat()
        c.drawPath(cloverPath(s), fill(accent or (0xFF shl 24)))
        // An hourglass's worth of time: a simple clock hand pair in the middle.
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = on(accent); style = Paint.Style.STROKE; strokeWidth = s * 0.055f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        c.drawPath(Path().apply { moveTo(s * 0.5f, s * 0.32f); lineTo(s * 0.5f, s * 0.52f); lineTo(s * 0.63f, s * 0.6f) }, p)
        return bmp
    }

    /** [src] cut into the photo shape [kind] (1 clover, 2 staircase) with a fine rim. */
    fun shapedPhoto(src: Bitmap, kind: Int): Bitmap {
        val size = src.width.coerceAtMost(640)
        val bmp = blank(size, size)
        val path = if (kind == 1) cloverPath(size.toFloat(), size * 0.004f) else stairsPath(size.toFloat())
        val c = Canvas(bmp)
        c.drawPath(path, coverPaint(src, size, size))
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = size * 0.006f; color = 0x61FFFFFF })
        return bmp
    }

    private fun coverPaint(src: Bitmap, w: Int, h: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.BLACK
        shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            val k = max(w / src.width.toFloat(), h / src.height.toFloat())
            setLocalMatrix(Matrix().apply { setScale(k, k); postTranslate((w - src.width * k) / 2, (h - src.height * k) / 2) })
        }
    }

    /** The cover in a round disc, or a note on an accent disc when there is none. */
    fun roundCover(art: Bitmap?, size: Int, accent: Int, note: Drawable?): Bitmap {
        val bmp = blank(size, size)
        val c = Canvas(bmp)
        val r = size / 2f
        if (art != null) c.drawCircle(r, r, r, coverPaint(art, size, size))
        else {
            c.drawCircle(r, r, r, fill(accent or (0xFF shl 24)))
            note?.mutate()?.apply { setTint(on(accent)); val i = (size * 0.27f).toInt(); setBounds(i, i, size - i, size - i); draw(c) }
        }
        return bmp
    }

    /** The cover filling a tile, dimmed towards the bottom so the title reads. */
    fun tileCover(art: Bitmap?, w: Int, h: Int, radius: Float, accent: Int, note: Drawable?): Bitmap {
        val bmp = blank(w, h)
        val c = Canvas(bmp)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        if (art != null) c.drawRoundRect(rect, radius, radius, coverPaint(art, w, h))
        else note?.mutate()?.apply {
            setTint(alpha(accent, 0xFF)); val s = (h * 0.26f).toInt(); val x = (w - s) / 2; val y = (h * 0.12f).toInt(); setBounds(x, y, x + s, y + s); draw(c)
        }
        c.drawRoundRect(rect, radius, radius, fill(Color.BLACK).apply {
            shader = LinearGradient(0f, h * 0.25f, 0f, h.toFloat(), 0, if (art != null) 0xD9000000.toInt() else 0x33000000, Shader.TileMode.CLAMP)
        })
        return bmp
    }

    /** An app icon as a full round disc, whatever shape the launcher cuts icons into. */
    fun discIcon(icon: Drawable, size: Int): Bitmap {
        val bmp = blank(size, size)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val circle = Path().apply { addCircle(s / 2, s / 2, s / 2, Path.Direction.CW) }
        if (icon is AdaptiveIconDrawable) {
            // The layers are 108dp for a 72dp visible part: draw them half as large again.
            val out = (s * 0.25f).toInt()
            val layer = blank(size, size)
            val lc = Canvas(layer)
            listOf(icon.background, icon.foreground).forEach { l -> l?.setBounds(-out, -out, size + out, size + out); l?.draw(lc) }
            c.drawPath(circle, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(layer, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
        } else {
            c.drawPath(circle, fill(Color.WHITE))
            val pad = (s * 0.18f).toInt()
            InsetDrawable(icon, 0).apply { setBounds(pad, pad, size - pad, size - pad); draw(c) }
        }
        return bmp
    }

    /** Ticks on a rounded square with 12, 3, 6 and 9; the hands are the AnalogClock's own. */
    fun squircleDial(size: Int, ink: Int, locale: Locale): Bitmap {
        val bmp = blank(size, size)
        val c = Canvas(bmp)
        val m = size / 2f
        val r = m * 0.96f
        val n = 5.0
        fun edge(a: Double) = r / (abs(cos(a)).pow(n) + abs(sin(a)).pow(n)).pow(1 / n).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val hour = i % 5 == 0
            val e = edge(a)
            val inner = e - size * if (hour) 0.085f else 0.045f
            p.color = if (hour) ink else alpha(ink, 0x66)
            p.strokeWidth = size * if (hour) 0.009f else 0.006f
            c.drawLine(m + (cos(a) * e).toFloat(), m + (sin(a) * e).toFloat(), m + (cos(a) * inner).toFloat(), m + (sin(a) * inner).toFloat(), p)
        }
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = alpha(ink, 0x99); textSize = size * 0.13f; textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        val mid = m - (t.ascent() + t.descent()) / 2
        listOf(Triple(12, 0f, -1f), Triple(3, 1f, 0f), Triple(6, 0f, 1f), Triple(9, -1f, 0f)).forEach { (h, x, y) ->
            c.drawText(WidgetContent.number(h, locale), m + x * size * 0.31f, mid + y * size * 0.31f, t)
        }
        return bmp
    }

    /** Volume as one thick capsule. */
    fun slider(w: Int, h: Int, level: Float, ink: Int): Bitmap {
        val bmp = blank(w, h)
        val c = Canvas(bmp)
        val r = h / 2f
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, fill(alpha(ink, 0x66)))
        c.drawRoundRect(RectF(0f, 0f, max(h.toFloat(), w * level.coerceIn(0f, 1f)), h.toFloat()), r, r, fill(ink or (0xFF shl 24)))
        return bmp
    }

    /**
     * A short text as a poster: one or two words a line, every line set as wide as the
     * others allow, alternating the text colour with two vivid ones.
     */
    fun poster(context: Context, text: String, fontKey: String, w: Int, h: Int, ink: Int, accent: Int, second: Int): Bitmap {
        val bmp = blank(w, h)
        val c = Canvas(bmp)
        val lines = posterLines(text)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetFonts.typeface(context, WidgetFonts.byKey(fontKey.ifBlank { "lalezar" }))
            textAlign = Paint.Align.CENTER
            textSize = 100f
        }
        // Real glyph bounds, not font metrics: posters are set tight.
        data class Line(val text: String, val size: Float, val top: Float, val height: Float)
        val gap = h * 0.045f
        val maxLine = h * if (lines.size <= 2) 0.46f else 0.36f
        val set = lines.map { line ->
            val b = android.graphics.Rect()
            paint.getTextBounds(line, 0, line.length, b)
            val k = minOf(w * 0.98f / paint.measureText(line).coerceAtLeast(1f), maxLine / b.height().coerceAtLeast(1))
            Line(line, 100f * k, b.top * k, b.height() * k)
        }
        val total = set.sumOf { it.height.toDouble() }.toFloat() + gap * (set.size - 1)
        val fit = minOf(1f, h / total)
        var y = (h - total * fit) / 2
        val colors = intArrayOf(ink, accent, ink, second)
        set.forEachIndexed { i, line ->
            paint.textSize = line.size * fit
            paint.color = colors[i % colors.size] or (0xFF shl 24)
            c.drawText(line.text, w / 2f, y - line.top * fit, paint)
            y += (line.height + gap) * fit
        }
        return bmp
    }

    /** Splits [text] into at most five lines of similar length, never inside a word. */
    internal fun posterLines(text: String): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf(" ")
        val count = when { words.size <= 3 -> words.size; words.size <= 8 -> 4; else -> 5 }
        val target = words.sumOf { it.length + 1 } / count.toFloat()
        val out = mutableListOf<String>()
        var line = ""
        words.forEachIndexed { i, word ->
            val joined = if (line.isEmpty()) word else "$line $word"
            val left = words.size - i
            if (line.isNotEmpty() && out.size < count - 1 && (joined.length > target * 1.25f || left <= count - 1 - out.size)) {
                out += line
                line = word
            } else line = joined
        }
        return out + line
    }
}

/** The vivid set the discs are filled with. */
object WidgetPalette {
    val discs: List<Int> = GlassPalette.accents.filter { it.key != "white" && it.key != "ink" }.map { it.argb }

    /** The disc colour closest in hue to a shortcut's own (paler) colour. */
    fun vivid(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        if (hsv[1] < 0.12f) return if (hsv[2] < 0.4f) 0xFF3A3B40.toInt() else Color.WHITE
        return discs.minBy { d ->
            val o = FloatArray(3)
            Color.colorToHSV(d, o)
            abs(o[0] - hsv[0]).let { minOf(it, 360 - it) }
        }
    }

    /** A second vivid colour that sits well beside [accent] in a poster. */
    fun partner(accent: Int): Int {
        val i = discs.indexOf(accent)
        return if (i < 0) discs.first() else discs[(i + 2) % discs.size]
    }
}
