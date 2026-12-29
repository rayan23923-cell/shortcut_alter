package com.shortcutalter.app.widget.glass.mold

import android.app.PendingIntent
import android.graphics.Path
import android.graphics.RectF
import com.shortcutalter.app.widget.glass.GlassSlab
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * One drawn design, as data: a piece of glass [w] by [h] units large, what is drawn on it, and
 * where it can be tapped. The renderer fits it into whatever room the widget has and keeps its
 * proportions, so a design looks the same at every size.
 *
 * @param cut the outline of the glass in units; null for designs that float without any.
 * @param flood true when the drawing covers the glass up to its rim, which is then drawn again.
 */
class Mold(
    val w: Float,
    val h: Float,
    val cut: ((Float, Float) -> Path)? = Cuts.tile,
    val flood: Boolean = false,
    val name: Int = 0,
    val zones: List<Zone> = emptyList(),
    val draw: Pen.() -> Unit,
)

/** A place that can be tapped, in units. [action] may answer null: then the widget's own tap counts. */
class Zone(val l: Float, val t: Float, val r: Float, val b: Float, val action: (MoldData, Int) -> PendingIntent?)

/** Every drawn design by kind. They follow a kind's older layouts, so a placed widget keeps its design. */
object Molds {
    /** How many zones the layout with buttons has. */
    const val ZONES = 12

    private val table: Map<GlassWidgetKind, List<Mold>> by lazy {
        mapOf(
            GlassWidgetKind.CLOCK to ClockMolds.square,
            GlassWidgetKind.DIGITS to ClockMolds.wide,
            GlassWidgetKind.DIAL to DialMolds.all,
            GlassWidgetKind.DATE to DateMolds.square,
            GlassWidgetKind.CALENDAR to DateMolds.wide,
            GlassWidgetKind.PROGRESS to DateMolds.progress,
            GlassWidgetKind.COUNTDOWN to DateMolds.countdown,
            GlassWidgetKind.WORLDCLOCK to ClockMolds.world,
            GlassWidgetKind.SYSTEM to DeviceMolds.battery,
            GlassWidgetKind.DEVICE to DeviceMolds.info,
            GlassWidgetKind.SWITCH to SwitchMolds.switches,
            GlassWidgetKind.LEVEL to SwitchMolds.levels,
            GlassWidgetKind.WEATHER to WeatherMolds.all,
            GlassWidgetKind.MEDIA to MediaMolds.all,
            GlassWidgetKind.PHOTO to ShapeMolds.photos,
            GlassWidgetKind.LAUNCHER to ShapeMolds.launchers,
            GlassWidgetKind.APPS to ShapeMolds.folders,
            GlassWidgetKind.CONTACTS to ShapeMolds.contacts,
            GlassWidgetKind.QUOTE to WordMolds.quotes,
            GlassWidgetKind.NOTE to WordMolds.notes,
        )
    }

    fun of(kind: GlassWidgetKind): List<Mold> = table[kind].orEmpty()

    /** The mold behind a kind's [layout], or null for the older layouts. */
    fun of(kind: GlassWidgetKind, layout: Int): Mold? = if (layout < kind.molded) null else of(kind).getOrNull(layout - kind.molded)
}

/** Outlines of glass and of photos. All of them fill the box they are given. */
object Cuts {
    /** The corner of a tile, as a part of its short side. */
    const val CORNER = 0.155f

    fun rounded(r: Float): (Float, Float) -> Path = { w, h -> Path().apply { addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW) } }
    val tile: (Float, Float) -> Path = { w, h -> rounded(min(w, h) * CORNER)(w, h) }
    val slim: (Float, Float) -> Path = { w, h -> rounded(min(w, h) * 0.24f)(w, h) }
    val pill: (Float, Float) -> Path = { w, h -> rounded(min(w, h) / 2)(w, h) }
    val circle: (Float, Float) -> Path = { w, h -> Path().apply { addOval(RectF(0f, 0f, w, h), Path.Direction.CW) } }

    /** Scales [p] so that it fills a [w] by [h] box. */
    private fun fit(p: Path, w: Float, h: Float) = p.apply {
        // The real extent: computeBounds would count the control points of rounded corners too.
        val b = approximate(0.2f).let { a -> var l = 1e9f; var t = 1e9f; var r = -1e9f; var o = -1e9f
            for (i in a.indices step 3) { l = min(l, a[i + 1]); r = maxOf(r, a[i + 1]); t = min(t, a[i + 2]); o = maxOf(o, a[i + 2]) }; RectF(l, t, r, o) }
        transform(android.graphics.Matrix().apply { setRectToRect(b, RectF(0f, 0f, w, h), android.graphics.Matrix.ScaleToFit.CENTER) })
    }

    /** A closed curve given by its radius at each angle, 0 at the top. */
    private fun polar(radius: (Double) -> Double): (Float, Float) -> Path = { w, h ->
        fit(Path().apply {
            val n = 720
            for (i in 0 until n) {
                val a = 2 * PI * i / n; val r = radius(a) * 100
                val x = (sin(a) * r).toFloat(); val y = (-cos(a) * r).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }, w, h)
    }

    /** A disc with [n] soft waves. */
    fun wavy(n: Int, depth: Double, turn: Double = 0.0) = polar { a -> 1 + depth * cos(n * (a - turn)) }

    /** Overlapping discs around a centre. */
    fun flower(n: Int, disc: Float, turn: Double = 0.0): (Float, Float) -> Path = { w, h ->
        val p = Path().apply { addCircle(0f, 0f, 100f, Path.Direction.CW) }
        for (i in 0 until n) {
            val a = 2 * PI * i / n + turn
            p.op(Path().apply { addCircle((sin(a) * 100).toFloat(), (-cos(a) * 100).toFloat(), 100 * disc, Path.Direction.CW) }, Path.Op.UNION)
        }
        fit(p, w, h)
    }

    /** Long petals that meet in the middle. */
    fun petals(n: Int, width: Float): (Float, Float) -> Path = { w, h ->
        val p = Path()
        for (i in 0 until n) p.op(Path().apply {
            addOval(RectF(-width * 100, -100f, width * 100, 10f), Path.Direction.CW)
            transform(android.graphics.Matrix().apply { setRotate(360f * i / n) })
        }, Path.Op.UNION)
        fit(p, w, h)
    }

    /** Straight points: [n] of them, down to [inner]. */
    fun star(n: Int, inner: Float, round: Float = 0f): (Float, Float) -> Path = { w, h ->
        polygon(round, *(0 until 2 * n).map { i ->
            val a = PI * i / n; val r = if (i % 2 == 0) 100f else 100 * inner
            (sin(a) * r).toFloat() to (-cos(a) * r).toFloat()
        }.toTypedArray())(w, h)
    }

    /** A polygon with corners rounded by [round] (its longest side is about 200). */
    fun polygon(round: Float, vararg pts: Pair<Float, Float>): (Float, Float) -> Path = { w, h ->
        val p = Path().apply { pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
        val out = if (round <= 0f) p else Path().also {
            android.graphics.Paint().apply { pathEffect = android.graphics.CornerPathEffect(round); style = android.graphics.Paint.Style.FILL }.getFillPath(p, it)
        }
        fit(out, w, h)
    }

    fun regular(n: Int, round: Float, turn: Double = 0.0) = polygon(round, *(0 until n).map { i ->
        val a = 2 * PI * i / n + turn
        (sin(a) * 100).toFloat() to (-cos(a) * 100).toFloat()
    }.toTypedArray())

    /** Between a circle and a square. */
    fun squircle(power: Double) = polar { a -> 1 / Math.pow(Math.pow(Math.abs(cos(a)), power) + Math.pow(Math.abs(sin(a)), power), 1 / power) }

    /** Discs in a grid. */
    fun discs(n: Int): (Float, Float) -> Path = { w, h ->
        val s = min(w, h) / n
        Path().apply { for (x in 0 until n) for (y in 0 until n) addCircle((w - s * n) / 2 + (x + 0.5f) * s, (h - s * n) / 2 + (y + 0.5f) * s, s * 0.5f, Path.Direction.CW) }
    }

    /** A disc of square pixels. */
    fun pixels(n: Int): (Float, Float) -> Path = { w, h ->
        val s = min(w, h) / n; val p = Path(); val c = n / 2f
        for (row in 0 until n) {
            val y = row + 0.5f - c
            val half = Math.round(Math.sqrt((c * c - y * y).toDouble())).toFloat()
            p.op(Path().apply { addRect((c - half) * s, row * s, (c + half) * s, (row + 1) * s + 0.2f, Path.Direction.CW) }, Path.Op.UNION)
        }
        p
    }

    val heart: (Float, Float) -> Path = { w, h ->
        fit(Path().apply {
            moveTo(0f, 92f); cubicTo(-40f, 58f, -100f, 22f, -100f, -30f); cubicTo(-100f, -68f, -72f, -90f, -46f, -90f)
            cubicTo(-24f, -90f, -8f, -78f, 0f, -60f); cubicTo(8f, -78f, 24f, -90f, 46f, -90f); cubicTo(72f, -90f, 100f, -68f, 100f, -30f)
            cubicTo(100f, 22f, 40f, 58f, 0f, 92f); close()
        }, w, h)
    }
    /** A square turned on its corner with its top pushed in. */
    val chevronHeart = polygon(14f, 0f to 95f, -100f to 0f, -50f to -52f, 0f to -4f, 50f to -52f, 100f to 0f)
    val arch: (Float, Float) -> Path = { w, h ->
        Path().apply { addRoundRect(RectF(0f, 0f, w, h), floatArrayOf(w / 2, w / 2, w / 2, w / 2, w * .13f, w * .13f, w * .13f, w * .13f), Path.Direction.CW) }
    }
    val leaf: (Float, Float) -> Path = { w, h ->
        Path().apply { addRoundRect(RectF(0f, 0f, w, h), floatArrayOf(w * .13f, w * .13f, w * .95f, w * .95f, w * .13f, w * .13f, w * .13f, w * .13f), Path.Direction.CW) }
    }
    /** Three corners round, the fourth nearly not. */
    val drop: (Float, Float) -> Path = { w, h ->
        Path().apply { addRoundRect(RectF(0f, 0f, w, h), floatArrayOf(w / 2, w / 2, w * .22f, w * .22f, w / 2, w / 2, w * .22f, w * .22f), Path.Direction.CW) }
    }
    /** An oval leaning to one side. */
    val pebble: (Float, Float) -> Path = { w, h ->
        fit(Path().apply { addOval(RectF(-100f, -68f, 100f, 68f), Path.Direction.CW); transform(android.graphics.Matrix().apply { setRotate(48f) }) }, w, h)
    }
    val twoPills: (Float, Float) -> Path = { w, h ->
        GlassSlab.melt(w * .02f, Path().apply { addRoundRect(RectF(0f, 0f, w, h * .505f), h / 4, h / 4, Path.Direction.CW) }, Path().apply { addRoundRect(RectF(0f, h * .495f, w, h), h / 4, h / 4, Path.Direction.CW) })
    }
    /** Narrow in the middle. */
    val hourglass = polygon(16f, -84f to -100f, 84f to -100f, 40f to 0f, 84f to 100f, -84f to 100f, -40f to 0f)
    val spool: (Float, Float) -> Path = { w, h ->
        Path().apply {
            addRoundRect(RectF(0f, 0f, w, h), w * .1f, w * .1f, Path.Direction.CW)
            for (x in listOf(0f, w)) op(Path().apply { addOval(RectF(x - w * .22f, h * .22f, x + w * .22f, h * .78f), Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }.let { GlassSlab.melt(w * .02f, it) }
    }
    /** Two of a melted drop's shapes: no symmetry on purpose. */
    val splash = polar { a -> 1 + .07 * sin(3 * a + .6) + .06 * sin(5 * a + 2.1) + .045 * sin(8 * a) }
    val puddle = polar { a -> 1 + .09 * sin(2 * a + 1.0) + .08 * sin(3 * a + .2) + .05 * sin(7 * a + 1.3) }
}
