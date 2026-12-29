package com.shortcutalter.app.widget.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.res.ResourcesCompat
import com.shortcutalter.app.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The large drawn faces: numerals that are the artwork, fills that are the reading, and the
 * small characters that keep some of them company. Every digit, dial and character here is
 * drawn by this file; the two typefaces are open (SIL OFL).
 *
 * One rule of colour: white glass in three strengths (solid, [SOFT], [GHOST]) and one accent.
 */
class WidgetFaces(private val context: Context, private val ink: Int, private val accent: Int) {

    private val density = context.resources.displayMetrics.density
    private val onAccent = WidgetArt.on(accent)
    private val soft = WidgetArt.alpha(ink, SOFT)
    private val ghost = WidgetArt.alpha(ink, GHOST)

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun line(color: Int, width: Float, cap: Paint.Cap = Paint.Cap.ROUND) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width; strokeCap = cap; strokeJoin = Paint.Join.ROUND
    }

    private val readex by lazy { WidgetFonts.typeface(context, WidgetFonts.byKey(WidgetFonts.SIGNATURE_KEY)) }
    private val ruqaa by lazy { WidgetFonts.typeface(context, WidgetFonts.byKey("aref_ruqaa")) }
    private val abril by lazy { ResourcesCompat.getFont(context, R.font.face_abril) ?: Typeface.SERIF }
    private val script by lazy { ResourcesCompat.getFont(context, R.font.face_sacramento) ?: Typeface.SERIF }

    private fun type(face: Typeface, size: Float, color: Int, weight: Int = 500, align: Paint.Align = Paint.Align.CENTER) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face; textSize = size; this.color = color; textAlign = align
            if (face === readex) fontVariationSettings = "'wght' $weight"
        }

    /** Draws [text] so that the middle of its capitals sits on [cy], shrinking it to [maxW]. */
    private fun Canvas.label(text: String, x: Float, cy: Float, p: Paint, maxW: Float = Float.MAX_VALUE) {
        val w = p.measureText(text)
        if (w > maxW) p.textSize *= maxW / w
        val b = android.graphics.Rect()
        p.getTextBounds("0", 0, 1, b)
        drawText(text, x, cy - b.exactCenterY(), p)
    }

    /** Solid parts stand on the glass; [depth] is about a hundredth of the face. */
    private fun Canvas.solid(path: Path, color: Int, depth: Float) = GlassSlab.raised(this, path, color, depth)
    private fun Canvas.solidDisc(x: Float, y: Float, r: Float, color: Int, depth: Float) =
        solid(Path().apply { addCircle(x, y, r, Path.Direction.CW) }, color, depth)
    private fun Canvas.solidBar(r: RectF, radius: Float, color: Int, depth: Float) =
        solid(Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }, color, depth)

    /** [label], but as letters with a body. */
    private fun Canvas.solidLabel(text: String, x: Float, cy: Float, p: Paint, depth: Float, maxW: Float = Float.MAX_VALUE) {
        val w = p.measureText(text)
        if (w > maxW) p.textSize *= maxW / w
        val b = android.graphics.Rect()
        p.getTextBounds("0", 0, 1, b)
        solid(Path().also { p.getTextPath(text, 0, text.length, x, cy - b.exactCenterY(), it) }, p.color, depth)
    }

    /** Small writing: only a soft shadow, so it stays sharp. */
    private fun Paint.lifted() = apply { setShadowLayer(textSize * 0.10f, 0f, textSize * 0.05f, 0x66000000) }

    // ---- Numerals -------------------------------------------------------------------------

    /** "Rail" numerals: one continuous bar bent into each digit, as tall or as wide as asked. */
    private fun rail(digit: Char, box: RectF, t: Float): Path {
        val l = box.left + t / 2; val r = box.right - t / 2
        val a = box.top + t / 2; val b = box.bottom - t / 2
        val m = (a + b) / 2
        val p = Path()
        fun go(vararg v: Float) { p.moveTo(v[0], v[1]); for (i in 2 until v.size step 2) p.lineTo(v[i], v[i + 1]) }
        when (digit) {
            '0' -> { go(l, m, l, a, r, a, r, b, l, b); p.close() }
            '1' -> { val x = (l + r) / 2 + t * 0.35f; go(x - t * 1.15f, a, x, a, x, b + t / 2) }
            '2' -> go(l, a + (m - a) * 0.62f, l, a, r, a, r, m, l, m, l, b, r + t / 2, b)
            '3' -> { go(l, a + (m - a) * 0.5f, l, a, r, a, r, m, l + t * 0.4f, m); go(l + t * 0.4f, m, r, m, r, b, l, b, l, b - (b - m) * 0.5f) }
            '4' -> { go(l, a - t / 2, l, m + (b - m) * 0.28f, r, m + (b - m) * 0.28f); go(r, a - t / 2, r, b + t / 2) }
            '5' -> go(r + t / 2, a, l, a, l, m, r, m, r, b, l, b, l, b - (b - m) * 0.5f)
            '6' -> { go(r, a + (m - a) * 0.5f, r, a, l, a, l, m); go(l, m, r, m, r, b, l, b, l, m - t / 2) }
            '7' -> go(l - t / 2, a, r, a, r, m, (l + r) / 2, m + (b - m) * 0.45f, (l + r) / 2, b + t / 2)
            '8' -> { go(l, (a + m) / 2, l, a, r, a, r, m, l, m); p.close(); go(l, (b + m) / 2, l, m, r, m, r, b, l, b); p.close() }
            '9' -> { go(r, m, l, m, l, a, r, a, r, b, l, b, l, b - (b - m) * 0.5f) }
        }
        val out = Path()
        // The bend must stay outside half the bar, or the inner side of a corner folds over.
        Paint().apply {
            style = Paint.Style.STROKE; strokeWidth = t; strokeCap = Paint.Cap.BUTT; strokeJoin = Paint.Join.ROUND
            pathEffect = CornerPathEffect(min((r - l) / 2, t * 1.1f))
        }.getFillPath(p, out)
        return out
    }

    /** [text] in rail numerals across [box]; a colon takes a third of a digit's width. */
    private fun rails(text: String, box: RectF, t: Float, gap: Float): Path {
        val units = text.sumOf { if (it == ':') 0.0 else 1.0 }.toFloat()
        val colons = text.count { it == ':' }
        val dw = (box.width() - gap * (text.length - 1) - colons * t) / units
        val out = Path()
        var x = box.left
        text.forEach { ch ->
            if (ch == ':') {
                val cy = box.centerY(); val d = box.height() * 0.16f
                out.addCircle(x + t / 2, cy - d, t / 2, Path.Direction.CW)
                out.addCircle(x + t / 2, cy + d, t / 2, Path.Direction.CW)
                x += t + gap
            } else {
                out.op(rail(ch, RectF(x, box.top, x + dw, box.bottom), t), Path.Op.UNION)
                x += dw + gap
            }
        }
        return out
    }

    /**
     * Numerals built from quarter circles and squares on two columns by three rows. In
     * [BLOCKS] each cell is F full, a b c d a quarter round at top-left, top-right,
     * bottom-right, bottom-left, O a disc (drawn in the second colour) and . empty.
     */
    private fun blocks(digit: Char, x: Float, y: Float, cell: Float, body: Path, spots: Path) {
        val rows = BLOCKS.getValue(digit)
        for (row in 0 until 3) for (col in 0 until 2) {
            val l = x + col * cell; val t = y + row * cell
            val r = RectF(l, t, l + cell, t + cell)
            when (val k = rows[row][col]) {
                'F' -> body.addRect(r.left, r.top, r.right + 0.5f, r.bottom + 0.5f, Path.Direction.CW)
                'O' -> spots.addOval(r, Path.Direction.CW)
                'a', 'b', 'c', 'd' -> {
                    // A quarter disc whose centre is the corner opposite the round one.
                    val cx = if (k == 'a' || k == 'd') r.right else r.left
                    val cy = if (k == 'a' || k == 'b') r.bottom else r.top
                    val start = when (k) { 'a' -> 180f; 'b' -> 270f; 'c' -> 0f; else -> 90f }
                    body.moveTo(cx, cy)
                    body.arcTo(RectF(cx - cell, cy - cell, cx + cell, cy + cell), start, 90f)
                    body.close()
                }
                else -> Unit
            }
        }
        if (digit == '0') {
            val slot = RectF(x + cell * 0.72f, y + cell * 0.8f, x + cell * 1.28f, y + cell * 2.2f)
            body.op(Path().apply { addRoundRect(slot, cell * 0.28f, cell * 0.28f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }
    }

    // ---- Clocks ---------------------------------------------------------------------------

    /** The hour fills the tile; minutes in the accent and AM/PM on a chip stand beside it. */
    fun tallClock(c: Canvas, w: Float, h: Float, hour: String, minute: String, half: String) {
        val p = min(w, h) * 0.085f
        val split = w * 0.655f
        val t = w * 0.105f
        c.solid(rails(hour, RectF(p, p, split, h - p), t, w * 0.03f), ink, w * 0.014f)
        val x = split + w * 0.045f
        c.solid(rails(minute, RectF(x, p, w - p, h * 0.52f), t * 0.40f, w * 0.026f), accent, w * 0.009f)
        val chip = RectF(x, h * 0.60f, w - p, h - p)
        c.solidBar(chip, w * 0.065f, soft, w * 0.012f)
        c.label(half, chip.centerX(), chip.centerY(), type(readex, h * 0.105f, ink, 600).lifted(), chip.width() * 0.8f)
    }

    /** The time in the middle of a column of minutes that runs off both ends of the tile. */
    fun wheelClock(c: Canvas, w: Float, h: Float, hour: Int, minute: Int) {
        val size = h * 0.27f
        val p = type(abril, size, ink, align = Paint.Align.LEFT)
        val hh = "%d:".format(java.util.Locale.US, hour)
        fun two(m: Int) = "%02d".format(java.util.Locale.US, Math.floorMod(m, 60))
        val total = p.measureText(hh) + p.measureText("00")
        val x = (w - total) / 2 + p.measureText(hh)
        c.solidLabel(hh + two(minute), x - p.measureText(hh), h / 2, p, h * 0.009f)
        val q = type(abril, size * 0.92f, WidgetArt.alpha(ink, 0x66), align = Paint.Align.LEFT)
        for (i in listOf(-2, -1, 1, 2)) c.label(two(minute + i), x + size * 0.03f, h / 2 + i * h * 0.225f, q)
    }

    /** Minutes and hour so large the tile crops them, with the date across the front. */
    fun croppedClock(c: Canvas, w: Float, h: Float, hour: String, minute: String, date: String) {
        val p = type(readex, h * 0.80f, ink, 700, Paint.Align.RIGHT)
        c.saveLayerAlpha(0f, 0f, w, h, 0x61)
        c.label(hour, w * 0.86f, h * 0.15f, p, w * 0.80f)
        c.label(minute, w * 1.03f, h * 0.76f, type(readex, h * 0.80f, ink, 700, Paint.Align.RIGHT))
        c.restore()
        c.label(date, w * 0.09f, h * 0.83f, type(readex, h * 0.135f, ink, 700, Paint.Align.LEFT).lifted(), w * 0.82f)
    }

    /** The glass of [wheelClock]: a drum of minutes with the time as a bar across it. */
    fun wheelOutline(w: Float, h: Float, hour: Int, minute: Int): Path {
        val p = type(abril, h * 0.27f, ink, align = Paint.Align.LEFT)
        val hh = p.measureText("%d:".format(java.util.Locale.US, hour)); val mm = p.measureText("00")
        val x = (w - hh - mm) / 2 + hh
        val pad = w * 0.075f
        val drum = RectF(x - pad, 0f, x + mm + pad, h)
        val bar = RectF((w - hh - mm) / 2 - pad * 1.3f, h * 0.30f, drum.right, h * 0.70f)
        return GlassSlab.melt(w * 0.06f, rounded(drum, drum.width() / 2.4f), rounded(bar, bar.height() / 2.4f))
    }

    private fun rounded(r: RectF, radius: Float) = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }

    /** Four numerals of quarter circles, two over two; their discs carry the accent. */
    fun blockClock(c: Canvas, w: Float, h: Float, hour: String, minute: String) {
        blockRows(w, h, hour, minute).forEachIndexed { row, (body, spots) ->
            c.solid(body, if (row == 0) ink else WidgetArt.alpha(ink, 0x99), w * 0.012f)
            c.solid(spots, accent, w * 0.012f)
        }
    }

    /** The glass of [blockClock]: the numerals' own contour, a finger wider. */
    fun blockOutline(w: Float, h: Float, hour: String, minute: String): Path =
        blockRows(w, h, hour, minute).flatMap { listOf(it.first, it.second) }.map { GlassSlab.grow(it, w * 0.075f) }
            .let { GlassSlab.melt(w * 0.05f, *it.toTypedArray()) }

    private fun blockRows(w: Float, h: Float, hour: String, minute: String): List<Pair<Path, Path>> {
        val gapX = w * 0.075f; val gapY = h * 0.07f
        val cell = min((w * 0.80f - gapX) / 4, (h * 0.84f - gapY) / 6)
        val x0 = (w - cell * 4 - gapX) / 2; val y0 = (h - cell * 6 - gapY) / 2
        return listOf(hour, minute).mapIndexed { row, two ->
            val body = Path(); val spots = Path()
            two.forEachIndexed { col, d ->
                val one = Path()
                blocks(d, x0 + col * (cell * 2 + gapX), y0 + row * (cell * 3 + gapY), cell, one, spots)
                body.op(one, Path.Op.UNION)
            }
            body to spots
        }
    }

    /** Ghost numerals across the whole tile, the weekday handwritten over them, the date on a chip. */
    fun signedClock(c: Canvas, w: Float, h: Float, time: String, day: String, date: String) {
        val p = w * 0.10f
        c.drawPath(rails(time, RectF(p, p, w - p, h - p), w * 0.075f, w * 0.022f), fill(ghost))
        val arabic = day.any { it in '\u0600'..'\u06FF' }
        c.solidLabel(day, w / 2, h * 0.47f, type(if (arabic) ruqaa else script, h * if (arabic) 0.27f else 0.33f, ink), h * 0.007f, w * 0.84f)
        val t = type(readex, h * 0.088f, onAccent, 600)
        val cw = min(t.measureText(date) + h * 0.13f, w * 0.8f)
        val chip = RectF(w - p - cw, h - p - h * 0.155f, w - p, h - p)
        c.solidBar(chip, chip.height() / 2, accent, w * 0.011f)
        c.label(date, chip.centerX(), chip.centerY(), t, cw * 0.86f)
    }

    /** Giant 12, 3, 6 and 9; the hands over them are the AnalogClock's own. */
    fun numeralDial(c: Canvas, w: Float, h: Float) {
        val s = min(w, h); val cx = w / 2; val cy = h / 2
        val n = type(readex, s * 0.30f, ghost, 700)
        c.solidLabel("12", cx, cy - s * 0.30f, n, s * 0.008f); c.solidLabel("6", cx, cy + s * 0.30f, n, s * 0.008f)
        c.solidLabel("3", cx + s * 0.33f, cy, n, s * 0.008f); c.solidLabel("9", cx - s * 0.33f, cy, n, s * 0.008f)
    }

    // ---- Levels ---------------------------------------------------------------------------

    /** The glass of [fillTile]: a battery cell with its cap. */
    fun cellOutline(w: Float, h: Float): Path = GlassSlab.melt(
        w * 0.03f, rounded(RectF(0f, h * CAP, w, h), w * 0.17f), rounded(RectF(w * 0.33f, 0f, w * 0.67f, h * 0.2f), w * 0.05f),
    )

    /** The cell itself is the gauge: it fills from the bottom to [level]. */
    fun fillTile(c: Canvas, w: Float, h: Float, level: Float, icon: Drawable?, title: String, value: String, rtl: Boolean) {
        val top = h * (CAP + (1 - CAP) * (1 - level.coerceIn(0f, 1f)))
        c.drawRect(0f, top, w, h, Paint().apply {
            shader = android.graphics.LinearGradient(0f, top, 0f, h, WidgetArt.alpha(ink, 0x94), WidgetArt.alpha(ink, 0x57), android.graphics.Shader.TileMode.CLAMP)
        })
        // The surface of the charge catches the light.
        if (level < 0.99f) c.drawRect(0f, top, w, top + h * 0.012f, fill(WidgetArt.alpha(ink, 0xB3)))
        val p = w * 0.10f
        val r = w * 0.10f
        val x = if (rtl) w - p else p
        val dx = if (rtl) x - r else x + r
        val dy = h * CAP + p * 0.9f + r
        c.solidDisc(dx, dy, r, accent, w * 0.012f)
        icon?.mutate()?.apply { setTint(onAccent); val i = r * 0.58f; setBounds((dx - i).toInt(), (dy - i).toInt(), (dx + i).toInt(), (dy + i).toInt()); draw(c) }
        val side = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
        c.label(title, x, h * 0.58f, type(readex, h * 0.105f, ink, 500, side).lifted(), w * 0.8f)
        c.solidLabel(value, x, h * 0.80f, type(readex, h * 0.25f, ink, 600, side), h * 0.010f, w * 0.8f)
    }

    /** A thick ring that reaches the rim of the round pane. */
    fun ring(c: Canvas, w: Float, h: Float, level: Float, value: String) {
        val s = min(w, h) * 0.95f; val t = s * 0.185f
        val r = RectF((w - s) / 2 + t / 2, (h - s) / 2 + t / 2, (w + s) / 2 - t / 2, (h + s) / 2 - t / 2)
        // A groove in the glass, and the charge lying in it.
        c.drawOval(r, line(0x40000000, t))
        c.drawOval(RectF(r).apply { inset(-t / 2, -t / 2) }, line(0x33000000, s * 0.01f))
        c.drawOval(RectF(r).apply { inset(t / 2, t / 2) }, line(0x66FFFFFF, s * 0.008f))
        val arc = if (level > 0.995f) Path().apply { addOval(r, Path.Direction.CW) } else Path().apply { addArc(r, -90f, 360 * level.coerceIn(0.01f, 1f)) }
        c.solid(Path().also { line(ink, t * 0.80f).getFillPath(arc, it) }, ink, s * 0.014f)
        c.solidLabel(value, w / 2, h / 2, type(readex, s * 0.165f, ink, 600), s * 0.007f)
    }

    /** One dot for each percent, lit from the bottom. */
    fun dots(c: Canvas, w: Float, h: Float, level: Float) {
        val p = w * 0.085f; val cell = (w - 2 * p) / 10
        val lit = Math.round(level * 100)
        for (i in 0 until 100) {
            val row = 9 - i / 10; val col = i % 10
            c.solidDisc(p + (col + 0.5f) * cell, (h - w) / 2 + p + (row + 0.5f) * cell, cell * 0.35f, if (i < lit) accent else WidgetArt.alpha(ink, 0x38), cell * 0.10f)
        }
    }

    private fun boltPath(w: Float, h: Float) = Path().apply {
        moveTo(0.14f, -0.5f); lineTo(-0.36f, 0.10f); lineTo(-0.04f, 0.10f); lineTo(-0.14f, 0.5f); lineTo(0.36f, -0.10f); lineTo(0.04f, -0.10f); close()
        transform(Matrix().apply { setScale(h * 0.32f, h * 0.32f); postTranslate(w / 2, h * 0.5f) })
    }

    /** The glass of [bolt]: the last of its echoes. */
    fun boltOutline(w: Float, h: Float): Path = GlassSlab.grow(boltPath(w, h), h * 0.335f)

    /** A bolt and its echoes, the reading above and below. */
    fun bolt(c: Canvas, w: Float, h: Float, title: String, value: String) {
        val path = boltPath(w, h)
        for (i in 3 downTo 1) c.solid(GlassSlab.grow(path, i * h * 0.082f), WidgetArt.alpha(ink, 0x1F), h * 0.010f)
        c.solid(GlassSlab.grow(path, h * 0.015f), accent, h * 0.014f)
        c.label(title, w * 0.52f, h * 0.17f, type(readex, h * 0.085f, ink, 500).lifted(), w * 0.46f)
        c.solidLabel(value, w * 0.48f, h * 0.83f, type(readex, h * 0.15f, ink, 600), h * 0.008f)
    }

    // ---- Buttons --------------------------------------------------------------------------

    /** The player as a click wheel: volume above and below, skip at the sides, progress around play. */
    fun clickWheel(c: Canvas, w: Float, h: Float, progress: Float, playing: Boolean) {
        val s = min(w, h); val cx = w / 2; val cy = h / 2
        // A dished ring with the play button standing in its middle.
        c.drawCircle(cx, cy, s * 0.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(0f, cy - s * 0.45f, 0f, cy + s * 0.45f, 0x94000000.toInt(), 0x42000000, android.graphics.Shader.TileMode.CLAMP)
        })
        c.drawCircle(cx, cy, s * 0.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = s * 0.008f
            shader = android.graphics.LinearGradient(0f, cy - s * 0.45f, 0f, cy + s * 0.45f, 0x66000000, 0x99FFFFFF.toInt(), android.graphics.Shader.TileMode.CLAMP)
        })
        val g = line(ink, s * 0.016f, Paint.Cap.ROUND); val m = s * 0.036f
        c.drawLine(cx - m, cy - s * 0.33f, cx + m, cy - s * 0.33f, g); c.drawLine(cx, cy - s * 0.33f - m, cx, cy - s * 0.33f + m, g)
        c.drawLine(cx - m, cy + s * 0.33f, cx + m, cy + s * 0.33f, g)
        skip(c, cx - s * 0.33f, cy, s * 0.042f, ink, -1); skip(c, cx + s * 0.33f, cy, s * 0.042f, ink, 1)
        val r = s * 0.185f
        c.solidDisc(cx, cy, r, accent, s * 0.018f)
        playMark(c, cx, cy, s * 0.07f, onAccent, playing)
        val o = RectF(cx - r * 1.16f, cy - r * 1.16f, cx + r * 1.16f, cy + r * 1.16f)
        c.drawArc(o, -90f, 360 * progress, false, line(ink, s * 0.022f))
    }

    private fun triangle(cx: Float, cy: Float, r: Float, dir: Int) = Path().apply {
        moveTo(cx - dir * r * 0.75f, cy - r); lineTo(cx + dir * r, cy); lineTo(cx - dir * r * 0.75f, cy + r); close()
    }

    /** Two solid arrowheads. */
    private fun skip(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, dir: Int) {
        val p = line(color, r * 0.3f).apply { style = Paint.Style.FILL_AND_STROKE }
        c.drawPath(triangle(cx - r * 0.85f, cy, r * 0.85f, dir), p); c.drawPath(triangle(cx + r * 0.85f, cy, r * 0.85f, dir), p)
    }

    private fun playMark(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, playing: Boolean) {
        val p = line(color, r * 0.3f).apply { style = Paint.Style.FILL_AND_STROKE }
        if (playing) for (s in listOf(-1, 1)) c.drawRoundRect(RectF(cx + s * r * 0.5f - r * 0.2f, cy - r * 0.8f, cx + s * r * 0.5f + r * 0.2f, cy + r * 0.8f), r * 0.1f, r * 0.1f, p)
        else c.drawPath(triangle(cx + r * 0.05f, cy, r * 0.85f, 1), p)
    }

    // ---- Weather, characters --------------------------------------------------------------

    /** The sky's own glyph, large, with the temperature and the place in the opposite corner. */
    fun weather(c: Canvas, w: Float, h: Float, icon: Bitmap, temp: String, line: String, rtl: Boolean) {
        val d = w * 0.52f
        val left = if (rtl) w * 0.94f - d else w * 0.06f
        c.drawBitmap(icon, null, RectF(left, h * 0.06f, left + d, h * 0.06f + d), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        val x = if (rtl) w * 0.115f else w - w * 0.115f
        val side = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT
        c.solidLabel(temp, x, h * 0.70f, type(readex, h * 0.20f, ink, 700, side), h * 0.009f)
        c.label(line, x, h * 0.87f, type(readex, h * 0.092f, ink, 500, side).lifted(), w * 0.77f)
    }

    /** The glass of [weather]: a bubble around the sky's glyph, resting on the bar with the words. */
    fun weatherOutline(w: Float, h: Float, rtl: Boolean): Path {
        val r = w * 0.32f
        val cx = if (rtl) w - r else r
        return GlassSlab.melt(w * 0.07f, Path().apply { addCircle(cx, r, r, Path.Direction.CW) }, rounded(RectF(0f, h * 0.52f, w, h), w * 0.2f))
    }

    /** A greeting, the time, and Wamid's spark: a drowsy little star that sits in the corner. */
    fun greeting(c: Canvas, w: Float, h: Float, hello: String, time: String, rtl: Boolean, asleep: Boolean) {
        val x = if (rtl) w - w * 0.115f else w * 0.115f
        val side = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
        c.label(hello, x, h * 0.135f, type(readex, h * 0.098f, ink, 500, side).lifted(), w * 0.77f)
        c.solidLabel(time, x, h * 0.305f, type(readex, h * 0.19f, ink, 700, side), h * 0.009f)
        val r = w * 0.235f
        val cx = if (rtl) w * 0.305f else w * 0.695f
        spark(c, cx, h * 0.695f, r, asleep)
    }

    /** The glass of [greeting]: a speech bubble grown together with the spark that says it. */
    fun greetingOutline(w: Float, h: Float, rtl: Boolean): Path {
        val r = w * 0.305f
        val cx = if (rtl) r else w - r
        return GlassSlab.melt(w * 0.07f, rounded(RectF(0f, 0f, w, h * 0.46f), w * 0.2f), Path().apply { addCircle(cx, h - r, r, Path.Direction.CW) })
    }

    /** The character: a soft four-pointed spark with a face. */
    fun spark(c: Canvas, cx: Float, cy: Float, r: Float, asleep: Boolean) {
        val body = Path()
        val steps = 120
        for (i in 0..steps) {
            val a = 2 * Math.PI * i / steps
            val k = r * (0.87 + 0.13 * cos(4 * a))
            val px = cx + (cos(a) * k).toFloat(); val py = cy + (sin(a) * k).toFloat()
            if (i == 0) body.moveTo(px, py) else body.lineTo(px, py)
        }
        body.close()
        c.solid(body, accent, r * 0.06f)
        val face = 0xFF101114.toInt()
        val e = r * 0.24f
        if (asleep) {
            val p = line(face, r * 0.065f)
            for (s in listOf(-1, 1)) c.drawArc(RectF(cx + s * e - r * 0.13f, cy - r * 0.24f, cx + s * e + r * 0.13f, cy), 10f, 160f, false, p)
        } else {
            for (s in listOf(-1, 1)) {
                c.drawCircle(cx + s * e, cy - r * 0.10f, r * 0.20f, fill(Color.WHITE))
                c.drawCircle(cx + s * e + r * 0.06f, cy - r * 0.06f, r * 0.10f, fill(face))
            }
        }
        c.drawArc(RectF(cx - r * 0.24f, cy, cx + r * 0.24f, cy + r * 0.34f), 20f, 140f, false, line(face, r * 0.065f))
    }

    fun draw(w: Int, h: Int, block: WidgetFaces.(Canvas) -> Unit): Bitmap =
        Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { block(Canvas(it)) }

    companion object {
        /** Lit glass: buttons, chips, unlit parts of a gauge. */
        const val SOFT = 0x5C

        /** Numerals that sit behind something else. */
        const val GHOST = 0x52

        /** How much of a battery cell's height its cap takes. */
        private const val CAP = 0.055f

        private val BLOCKS = mapOf(
            '0' to listOf("ab", "FF", "dc"),
            '1' to listOf("OF", ".F", ".F"),
            '2' to listOf("Ob", "ac", "FF"),
            '3' to listOf("Ob", ".F", "Oc"),
            '4' to listOf("FO", "dF", ".F"),
            '5' to listOf("FF", "Fb", "Oc"),
            '6' to listOf("aO", "Fb", "dc"),
            '7' to listOf("FF", ".c", ".O"),
            '8' to listOf("ab", "OO", "dc"),
            '9' to listOf("ab", "dF", "Oc"),
        )
    }
}
