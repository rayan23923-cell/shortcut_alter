package com.shortcutalter.app.widget.glass.mold

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.WidgetArt
import com.shortcutalter.app.widget.glass.WidgetCities
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle

/** Clocks: square ones, the time alone in twenty-eight faces, bars, and the world's. */
internal object ClockMolds {
    private fun Pen.dayLine(pattern: String = "d EEEE") = with(d) { date(pattern).caps() }

    val square = listOf(
        // The time over the date.
        Mold(152f, 152f) {
            text(d.time, cx, 66f, 44f, weight = 700, maxW = 124f)
            text(dayLine("d EEE"), cx, 101f, 18f, dim, 700)
        },
        // Three lines of numbers over the date.
        Mold(152f, 152f) {
            text(d.hh, cx, 29f, 34f, acc, 700); text(d.mm, cx, 69f, 34f, weight = 700)
            text(d.day(TextStyle.SHORT), cx, 104f, 18f, dim, 700)
            text(dayLine("d MMMM"), cx, 132f, 14f, weight = 600)
        },
        // Half lit, half glass.
        Mold(152f, 152f, flood = true) {
            flood(.5f)
            right(d.hh, 71f, cy, 50f, onAcc, 700, 62f); left(d.mm, 81f, cy, 50f, ink, 700, 62f)
        },
        // Time above, date below, and a smile to keep it company.
        Mold(152f, 152f) {
            left(d.time, 14f, 31f, 36f, weight = 700); left(d.day(), 14f, 59f, 14.5f, dim, 700)
            left(dayLine("d MMM"), 16f, 130f, 15f, dim, 700, 78f)
            smile(119f, 121f, 18f)
        },
        // Three tiles: numbers, a dial and the day.
        Mold(152f, 152f) {
            rr(13f, 13f, 74f, 139f, 16f, acc)
            text(d.hh, 43.5f, 42f, 33f, onAcc, 700); text(d.mm, 43.5f, 76f, 33f, onAcc, 700); text(d.half, 43.5f, 110f, 26f, onAcc, 700, maxW = 48f)
            rr(81f, 13f, 142f, 73f, 16f, well)
            for (i in 0 until 60) { val a = i * 6f; c.drawCircle(px(111.5f, a, 24f), py(43f, a, 24f), if (i % 5 == 0) 1.1f else .55f, fill(if (i % 5 == 0) ink else dim)) }
            hands(111.5f, 43f, 22f, Hands.THIN)
            rr(81f, 80f, 142f, 139f, 16f, well)
            text(d.day(TextStyle.SHORT), 111.5f, 97f, 15f, dim, 600, maxW = 52f); text("${d.today.dayOfMonth}", 111.5f, 119f, 26f, weight = 700)
        },
        // A lit sign over two tiles.
        Mold(152f, 152f) {
            rr(9f, 9f, 143f, 72f, 15f, acc)
            text(d.time, cx, 40.5f, 44f, onAcc, 700, maxW = 118f)
            rr(9f, 80f, 72f, 143f, 12f, well); rr(80f, 80f, 143f, 143f, 12f, well)
            text("${d.today.dayOfMonth}", 40.5f, 111.5f, 25f, weight = 600); text(d.day(TextStyle.SHORT), 111.5f, 111.5f, 21f, weight = 600, maxW = 52f)
        },
        // Somebody in the corner is looking at the time.
        Mold(152f, 152f) {
            text("${d.hh} ${d.mm}", cx, 38f, 42f, weight = 700, maxW = 126f)
            c.drawCircle(118f, 152f, 62f, fill(well))
            body(Path().apply { addRoundRect(RectF(15f, 71f, 85f, 98f), 13.5f, 13.5f, Path.Direction.CW); op(Path().apply { moveTo(66f, 92f); lineTo(90f, 107f); lineTo(80f, 86f); close() }, Path.Op.UNION) }, acc)
            text(dayLine("d MMM"), 50f, 84.5f, 12f, onAcc, 700, maxW = 58f)
            for (x in listOf(90f, 113f)) { c.drawOval(RectF(x - 11f, 113f, x + 11f, 137f), fill(-1)); c.drawCircle(x - 4f, 122f, 5.6f, fill(0xFF101012.toInt())) }
        },
        // Hours over minutes, nothing else.
        Mold(152f, 152f) { text(d.hh, cx, 51f, 48f, weight = 600); text(d.mm, cx, 100f, 48f, weight = 600) },
    )

    private val digits = listOf(
        R.font.digits_01, R.font.digits_02, R.font.digits_03, R.font.digits_04, R.font.digits_05, R.font.digits_06, R.font.digits_07,
        R.font.digits_08, R.font.digits_09, R.font.digits_10, R.font.digits_11, R.font.digits_12, R.font.digits_13, R.font.digits_14,
        R.font.digits_15, R.font.digits_16, R.font.digits_17, R.font.digits_18, R.font.digits_19, R.font.digits_20, R.font.digits_21,
        R.font.digits_22, R.font.digits_23, R.font.digits_24, R.font.digits_25, R.font.digits_26, R.font.digits_27, R.font.digits_28,
    )

    /** Nothing but the four digits, as wide as the widget: no pane, the numbers are the glass. */
    private fun bare(font: Int) = Mold(if (font == R.font.digits_10) 152f else 300f, if (font == R.font.digits_10) 200f else 130f, cut = null) {
        val s = d.hh + d.mm
        val p = type(s, 100f, ink, align = Paint.Align.LEFT, face = font(font))
        // Measured with the widest time, so that the size doesn't jump from minute to minute.
        val b = Rect().also { p.getTextBounds("0808", 0, 4, it) }
        p.textSize = minOf(100f * (w - 10) / b.width(), 100f * (h - 10) / b.height())
        p.getTextBounds("0808", 0, 4, b)
        val mid = b.exactCenterY()
        val path = Path().also { p.getTextPath(s, 0, 4, (w - p.measureText(s)) / 2, cy - mid, it) }
        body(path, ink, 1.6f)
    }

    val wide = digits.map(::bare) + listOf(
        Mold(300f, 128f, Cuts.slim) { text(d.time, cx, cy, 66f, weight = 600) },
        // A lit capsule and two round tiles.
        Mold(300f, 56f, cut = { w, h -> Path().apply {
            val u = w / 300f
            for ((l, r) in listOf(0f to 156f, 164f to 224f, 232f to 300f)) addRoundRect(RectF(l * u, 0f, r * u, h), h / 2, h / 2, Path.Direction.CW)
        } }, flood = true) {
            c.save(); c.clipRect(0f, 0f, 158f, h); flood(1f); c.restore()
            text(d.time, 78f, cy, 34f, onAcc, 700, maxW = 128f)
            text("${d.today.dayOfMonth}", 194f, cy, 25f, weight = 600); text(d.day(TextStyle.SHORT), 266f, cy, 20f, weight = 600, maxW = 54f)
        },
        // A small lit dial and the time beside it.
        Mold(300f, 100f, Cuts.slim) {
            disc(50f, cy, 39f, acc)
            for (i in 0 until 12) line(px(50f, i * 30f, 28f), py(cy, i * 30f, 28f), px(50f, i * 30f, 33f), py(cy, i * 30f, 33f), onAcc, 4.6f)
            hands(50f, cy, 25f, Hands.THIN, onAcc, -1)
            text(d.time, 190f, cy, 48f, weight = 600, maxW = 180f)
        },
        Mold(300f, 126f, Cuts.slim) {
            right(d.hh, 146f, 48f, 60f, acc, 700); left(d.mm, 154f, 48f, 60f, ink, 700)
            text(dayLine("d EEEE"), cx, 98f, 23f, weight = 600)
        },
        Mold(300f, 74f, Cuts.pill) {
            disc(37f, cy, 25f, acc); icon(R.drawable.symf_alarm, 37f, cy, 30f, onAcc)
            left(d.time, 74f, cy, 31f, weight = 700); line(184f, 22f, 184f, 52f, off, 1.4f)
            text(dayLine("EEE d MMM"), 238f, cy, 16f, weight = 600, maxW = 92f)
        },
    )

    // ---- The world --------------------------------------------------------------------------

    private class Spot(val name: String, val at: ZonedDateTime, val diff: String) { val day get() = at.hour in 6..17 }

    private fun Pen.spots(n: Int): List<Spot> {
        val here = ZoneId.systemDefault()
        val now = d.now.atZone(here)
        val ids = d.config.cities.ifEmpty { listOf("new_york", "tokyo", "paris") }.mapNotNull(WidgetCities::byId)
        fun diff(z: ZonedDateTime): String {
            val m = (z.offset.totalSeconds - now.offset.totalSeconds) / 60
            return if (m == 0) d.s(R.string.worldclock_same) else (if (m > 0) "+" else "-") + "${kotlin.math.abs(m) / 60}" + (if (m % 60 != 0) ":${d.two(kotlin.math.abs(m % 60))}" else "") + d.s(R.string.mold_h)
        }
        return (listOf(Spot(d.s(R.string.worldclock_here), now, d.s(R.string.worldclock_same))) + ids.map { c ->
            now.withZoneSameInstant(ZoneId.of(c.zone)).let { Spot(if (d.arabic) c.ar else c.en, it, diff(it)) }
        }).take(n)
    }
    private fun Pen.stamp(t: LocalTime) = d.clock(t) + if (d.is24) "" else " " + d.date("a", t)
    private fun Pen.lamp(s: Spot, x: Float, y: Float, r: Float) = if (s.day) disc(x, y, r, acc) else moon(x, y, r, 0xFF4FA3FF.toInt())

    val world = listOf(
        Mold(330f, 72f, Cuts.slim) {
            spots(2).forEachIndexed { i, s ->
                val x = if (i == 0) 84f else 246f
                text(s.name, x + 5, 16f, 10f, dim, maxW = 110f); lamp(s, x - 5 - type(s.name, 10f).measureText(s.name) / 2, 16f, 3.4f)
                text(stamp(s.at.toLocalTime()), x, 37f, 21f, weight = 700); text(d.date("EEE d MMM", s.at), x, 57f, 10f, dim)
            }
            line(165f, 16f, 165f, 56f, off, 1.4f)
        },
        Mold(330f, 90f, Cuts.slim) {
            spots(2).forEachIndexed { i, s -> val x = if (i == 0) 74f else 256f; text(s.name, x, 28f, 12f, dim, maxW = 110f); text(stamp(s.at.toLocalTime()), x, 54f, 23f, weight = 700, maxW = 122f) }
            disc(165f, cy, 32f, acc); icon(R.drawable.symf_swap_horiz, 165f, 35f, 18f, onAcc); text(spots(2).last().diff, 165f, 54f, 13f, onAcc, 700, maxW = 54f)
        },
        Mold(228f, 152f) {
            spots(4).forEachIndexed { i, s ->
                val l = if (i % 2 == 0) 9f else 117f; val t = if (i < 2) 9f else 79f
                if (i == 0 || i == 3) gloss(l, t, l + 102f, t + 64f, 13f) else rr(l, t, l + 102f, t + 64f, 13f, well)
                text(s.name, l + 55f, t + 14f, 10f, weight = 600, maxW = 72f); lamp(s, l + 46f - minOf(72f, type(s.name, 10f).measureText(s.name)) / 2, t + 14f, 3.4f)
                text(stamp(s.at.toLocalTime()), l + 51f, t + 34f, 19f, weight = 700, maxW = 92f); text(s.diff, l + 51f, t + 52f, 9.5f, dim, maxW = 90f)
            }
        },
        Mold(152f, 152f) {
            spots(2).forEachIndexed { i, s ->
                val y = if (i == 0) 27f else 108f
                lamp(s, 17f, y, 3.4f); left(s.name, 24f, y, 9.5f, dim, maxW = 60f); left(stamp(s.at.toLocalTime()), 13f, y + 16f, 16.5f, weight = 700, maxW = 76f)
                right(d.date("EEE d MMM", s.at), 140f, y, 10f, dim, 500, 52f); right(d.s(if (s.day) R.string.mold_daytime else R.string.mold_nighttime), 140f, y + 16f, 10f, dim, 500, 48f)
            }
            line(14f, 76f, 138f, 76f, off, 1f); rr(50f, 68f, 102f, 84f, 8f, acc); text(spots(2).last().diff, 76f, 76f, 9.5f, onAcc, 700, maxW = 44f)
        },
    )
}

/** How the hands of a drawn dial are cut. */
internal enum class Hands { LIT, HOLLOW, THIN, BATON }

/** Hour and minute hands on a dial of radius [r]. */
internal fun Pen.hands(x: Float, y: Float, r: Float, cut: Hands, hourColor: Int = ink, minuteColor: Int = acc) {
    val m = d.now.minute * 6f; val hr = d.now.hour % 12 * 30f + d.now.minute * .5f
    fun hand(a: Float, from: Float, to: Float, color: Int, width: Float) = line(px(x, a, from * r), py(y, a, from * r), px(x, a, to * r), py(y, a, to * r), color, width * r)
    when (cut) {
        Hands.LIT -> {
            hand(hr, .16f, .50f, minuteColor, .058f); hand(hr, 0f, .16f, minuteColor, .024f)
            hand(m, .16f, .84f, minuteColor, .058f); hand(m, 0f, .16f, minuteColor, .024f)
            hand(hr, .19f, .48f, WidgetArt.alpha(0xFFFFFFFF.toInt(), 0x99), .018f); hand(m, .19f, .82f, WidgetArt.alpha(0xFFFFFFFF.toInt(), 0x99), .018f)
        }
        Hands.HOLLOW -> {
            for ((a, to, col) in listOf(Triple(hr, .48f, hourColor), Triple(m, .78f, hourColor))) {
                hand(a, .12f, to, col, .115f); hand(a, .12f, to, 0xFF2A292C.toInt(), .066f); hand(a, 0f, .1f, col, .03f)
            }
            hand(m, .14f, .76f, WidgetArt.alpha(minuteColor, 0xCC), .032f)
        }
        Hands.THIN -> { hand(hr, 0f, .56f, hourColor, .09f); hand(m, 0f, .86f, hourColor, .06f); hand((m + 150f) % 360f, 0f, .24f, minuteColor, .03f) }
        Hands.BATON -> { hand(hr, .24f, .52f, hourColor, .10f); hand(m, .24f, .78f, minuteColor, .10f) }
    }
    if (cut == Hands.BATON) c.drawCircle(x, y, r * .13f, stroke(hourColor, r * .07f))
    else { c.drawCircle(x, y, r * .058f, fill(minuteColor)); if (cut != Hands.THIN) c.drawCircle(x, y, r * .022f, fill(0xFF1D1C1E.toInt())) }
}
