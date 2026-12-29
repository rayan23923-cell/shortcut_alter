package com.shortcutalter.app.widget.glass.mold

import android.graphics.Path
import android.graphics.RectF
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassWidgetMath
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/** The day, the month, the year, and how long until a day that matters. */
internal object DateMolds {
    private fun Pen.monthName(style: TextStyle = TextStyle.FULL_STANDALONE) = d.month(style)

    /** The month as a table: first the weekdays' letters, then the days, today on a lit chip. */
    private fun Pen.table(l: Float, t: Float, r: Float, b: Float, size: Float, short: Boolean = false, square: Boolean = false) {
        val first = d.today.withDayOfMonth(1)
        val start = WeekFields.of(d.locale).firstDayOfWeek
        val lead = Math.floorMod(first.dayOfWeek.value - start.value, 7)
        val rows = (lead + first.lengthOfMonth() + 6) / 7
        val sx = (r - l) / 7; val sy = (b - t) / (rows + 1)
        for (i in 0 until 7) { val dow = start.plus(i.toLong()); text(if (short) d.dayShort(dow) else d.dayLetter(dow), l + (col(i) + .5f) * sx, t + sy * .5f, size * .92f, dim, 600, maxW = sx * .95f) }
        for (day in 1..first.lengthOfMonth()) {
            val i = lead + day - 1; val x = l + (col(i % 7) + .5f) * sx; val y = t + (i / 7 + 1.5f) * sy; val now = day == d.today.dayOfMonth
            if (now) { val k = minOf(sx, sy) * .52f; if (square) rr(x - k, y - k, x + k, y + k, k * .4f, acc) else disc(x, y, k, acc) }
            text("$day", x, y, size, if (now) onAcc else ink, 600)
        }
    }
    /** Weeks run the way the language is read. */
    private fun Pen.col(i: Int) = if (d.arabic) 6 - i else i

    val square = listOf(
        Mold(152f, 152f) { text(d.date("EEE MMM"), cx, 52f, 18f, acc, 700); text("${d.today.dayOfMonth}", cx, 90f, 48f, weight = 700) },
        Mold(152f, 152f) {
            text(d.date("MMMM yyyy"), cx, 20f, 12.5f, weight = 700, maxW = 92f)
            for (s in listOf(-1, 1)) c.drawPath(Path().apply { val x = cx + s * 60f; moveTo(x - s * 1.6f, 16.5f); lineTo(x + s * 1.8f, 20f); lineTo(x - s * 1.6f, 23.5f) }, stroke(acc, 1.5f))
            table(10f, 33f, 142f, 142f, 9.6f)
        },
        // A day out.
        Mold(152f, 152f) {
            left(d.day(), 14f, 30f, 18f, weight = 700); left(d.date("MMMM d"), 14f, 52f, 18f, weight = 700)
            c.drawCircle(46f, 95f, 11.5f, stroke(acc, 3.4f)); for (i in 0 until 12) line(px(46f, i * 30f, 17f), py(95f, i * 30f, 17f), px(46f, i * 30f, 21.5f), py(95f, i * 30f, 21.5f), acc, 3.2f)
            c.drawPath(Path().apply { moveTo(62f, 139f); lineTo(84f, 117f); quadTo(88f, 113f, 92f, 117f); lineTo(97f, 122f); moveTo(82f, 139f); lineTo(114f, 112f); quadTo(118f, 109f, 121f, 113f); lineTo(137f, 134f) }, stroke(acc, 3.4f))
            line(17f, 139f, 50f, 139f, acc, 3.4f); line(60f, 139f, 137f, 139f, acc, 3.4f)
        },
        Mold(152f, 152f, flood = true) {
            c.save(); c.clipRect(0f, 0f, w, 37f); flood(1f); c.restore()
            text(d.day(), cx, 19f, 18f, onAcc, 700); text("${d.today.dayOfMonth}", cx, 83f, 60f, weight = 800); text(monthName(), cx, 122f, 14f, weight = 500)
        },
        // Rings for the days gone by, discs for those to come.
        Mold(152f, 152f) {
            val n = d.today.lengthOfMonth(); val now = d.today.dayOfMonth
            for (i in 0 until 35) {
                val x = 22.5f + (i % 7) * 18f; val y = 40f + (i / 7) * 18f; if (i >= n) { c.drawCircle(x, y, 8.4f, fill(com.shortcutalter.app.widget.glass.WidgetArt.alpha(ink, 0x1A))); continue }
                when { i + 1 < now -> c.drawCircle(x, y, 7f, stroke(acc, 2.6f)); i + 1 == now -> { c.drawCircle(x, y, 8.6f, fill(accOff)); disc(x, y, 6f, acc) }; else -> c.drawCircle(x, y, 8.4f, fill(off)) }
            }
            text(monthName(), cx, 18f, 12f, dim, 600)
        },
        Mold(152f, 152f) { text(monthName(if (d.arabic) TextStyle.FULL_STANDALONE else TextStyle.SHORT_STANDALONE), cx, 36f, 40f, acc, 300, maxW = 116f); text("${d.today.dayOfMonth}", cx, 84f, 56f, weight = 700); text(d.day(), cx, 126f, 19f, weight = 400) },
        Mold(152f, 68f, Cuts.slim) {
            right("${d.today.dayOfMonth}", 72f, cy, 36f, weight = 600)
            left(d.day(), 79f, 25f, 12.5f, weight = 700); left(monthName(), 79f, 43f, 18f, acc, 700)
        },
        Mold(152f, 152f) {
            left(monthName(), 16f, 25f, 15.5f, acc, 700, 76f); right("${GlassWidgetMath.percent(GlassWidgetMath.progress(d.now).month)}%", 137f, 25f, 15f, weight = 700)
            dots(22f, 51f, 18f, 19f, 6.2f, 7, d.today.lengthOfMonth(), d.today.dayOfMonth)
        },
        Mold(152f, 152f) {
            left("${d.today.year}", 16f, 25f, 15.5f, acc, 700, 76f); right("${GlassWidgetMath.percent(GlassWidgetMath.progress(d.now).year)}%", 137f, 25f, 15f, weight = 700)
            dots(20f, 50f, 22.4f, 24f, 8f, 6, 24, d.today.monthValue * 2 - (if (d.today.dayOfMonth <= 15) 1 else 0))
        },
    )

    val wide = listOf(
        Mold(300f, 140f) {
            text("${d.today.dayOfMonth}", 62f, 46f, 42f, weight = 700); text(d.day(), 62f, 78f, 13.5f, weight = 700, maxW = 88f); text(monthName(), 62f, 98f, 18f, acc, 700, maxW = 88f)
            table(118f, 12f, 288f, 130f, 10.5f)
        },
        Mold(300f, 140f) {
            val f = font(R.font.digits_14)
            text("12", 68f, 30f, 44f, off, face = f); text("06", 68f, 112f, 44f, off, face = f)
            for ((s, x) in listOf("9" to 32f, "3" to 104f)) { c.save(); c.scale(1.1f, 1.5f, x, 70f); text(s, x, 70f, 58f, off, face = f); c.restore() }
            hands(68f, 70f, 56f, Hands.THIN)
            table(140f, 12f, 290f, 130f, 9.8f, square = true)
        },
        Mold(300f, 140f) {
            val f = font(R.font.digits_14)
            text(d.time, 84f, 44f, 50f, face = f, maxW = 110f)
            val n = "${d.today.dayOfMonth}"; val nw = type(n, 44f, face = f).measureText(n)
            text(n, 32f, 98f, 44f, acc, align = android.graphics.Paint.Align.LEFT, face = f); left(monthName(), 38f + nw, 98f, 25f, weight = 700, maxW = 104f - nw)
            for (i in 0 until 60) line(px(220f, i * 6f, if (i % 5 == 0) 46f else 50f), py(70f, i * 6f, if (i % 5 == 0) 46f else 50f), px(220f, i * 6f, 53f), py(70f, i * 6f, 53f), if (i % 5 == 0) dim else off, .9f)
            for (i in 1..12) text("$i", px(220f, i * 30f, 38f), py(70f, i * 30f, 38f), 8.5f, dim, 500)
            hands(220f, 70f, 46f, Hands.THIN)
        },
        // The week as seven dots.
        Mold(300f, 134f, Cuts.slim) {
            left(d.day(), 26f, 42f, 28f, acc, 700, 190f); right("${d.today.dayOfMonth}", 274f, 42f, 28f, weight = 700)
            val start = WeekFields.of(d.locale).firstDayOfWeek
            dots(38f, 91f, 37.4f, 0f, 12.6f, 7, 7, Math.floorMod(d.today.dayOfWeek.value - start.value, 7) + 1)
        },
        Mold(330f, 72f, Cuts.slim) {
            val start = d.today.with(java.time.temporal.TemporalAdjusters.previousOrSame(WeekFields.of(d.locale).firstDayOfWeek))
            for (i in 0 until 7) {
                val day = start.plusDays(i.toLong()); val x = 36f + col(i) * 43f; val now = day == d.today
                text(d.dayShort(day.dayOfWeek), x, 20f, 10f, if (now) acc else dim, 600, maxW = 40f)
                if (now) disc(x, 46f, 14.5f, acc); text("${day.dayOfMonth}", x, 46f, 16.5f, if (now) onAcc else ink, 600)
            }
        },
        Mold(300f, 210f) {
            left(d.date("MMMM yyyy"), 22f, 24f, 17f, acc, 700, 190f)
            for (s in listOf(-1, 1)) c.drawPath(Path().apply { val x = 266f + s * 11f; moveTo(x - s * 2.4f, 19f); lineTo(x + s * 2.4f, 24f); lineTo(x - s * 2.4f, 29f) }, stroke(acc, 2.2f))
            table(10f, 42f, 290f, 200f, 15f, short = true)
        },
        // Every day of the year is one dot.
        yearDots(),
    )

    private fun yearDots() = Mold(330f, 180f) {
        val n = d.today.lengthOfYear(); val gone = d.today.dayOfYear
        left(d.many(R.plurals.mold_days_left, n - gone), 16f, 28f, 16f, acc, 700, 200f); left("${d.today.year}", 16f, 47f, 10f, dim, 600, 180f)
        right("${GlassWidgetMath.percent(gone / n.toFloat())}%", 314f, 28f, 20f, weight = 700); right(d.date("EEE d MMM"), 314f, 47f, 10f, dim, 600, 110f)
        dots(18f, 66f, 9.485f, 9.3f, 3f, 32, n, gone, acc, ink)
    }

    val progress = listOf(
        Mold(330f, 72f, Cuts.slim) {
            val p = GlassWidgetMath.progress(d.now).year
            left(d.s(R.string.mold_year_progress, "${d.today.year}"), 20f, 25f, 13f, weight = 700, maxW = 128f)
            left(String.format(java.util.Locale.US, "%.1f%%", p * 100), 156f, 25f, 17f, weight = 700); right(d.s(R.string.mold_day_of, d.today.dayOfYear, d.today.lengthOfYear()), 310f, 25f, 11.5f, weight = 600, maxW = 94f)
            bar(20f, 47f, 310f, 55f, p, acc, well)
        },
        yearDots(),
    )

    private class Until(val title: String, val days: Long, val at: LocalDate, val part: Float)
    private fun Pen.until(): Until {
        val at = d.config.countdownEpochDay?.let(LocalDate::ofEpochDay) ?: GlassWidgetMath.nextNewYear(d.today)
        val n = GlassWidgetMath.daysUntil(d.today, at)
        return Until(d.config.countdownTitle.ifBlank { d.s(R.string.glass_countdown_default_title) }, n, at, (1 - n / 365f).coerceIn(.03f, 1f))
    }
    private fun Pen.caption(u: Until) = d.s(if (u.days > 0) R.string.glass_countdown_days_left else if (u.days == 0L) R.string.glass_countdown_today else R.string.glass_countdown_days_ago)

    val countdown = listOf(
        Mold(152f, 152f) { val u = until(); text(u.title, cx, 23f, 13f, weight = 500); text("${Math.abs(u.days)}", cx, 60f, 45f, acc, 700); text(caption(u), cx, 95f, 13f, weight = 500); capsule(15f, 110f, 139f, 140f, u.part) },
        Mold(152f, 152f) { val u = until(); text(u.title, cx, 21f, 13f, weight = 500); text("${Math.abs(u.days)}", cx, 74f, 62f, acc, 700); text(caption(u), cx, 132f, 13f, weight = 500) },
        Mold(330f, 72f, Cuts.slim) {
            val u = until(); val n = "${Math.abs(u.days)}"
            val x = 20f + left(n, 20f, cy, 32f, weight = 700, maxW = 70f) + 6f; para(caption(u), x, cy, 44f, 11f, acc, 700, 2, android.text.Layout.Alignment.ALIGN_NORMAL)
            bar(x + 52f, 24f, 268f, 30f, u.part, acc, well); right("${GlassWidgetMath.percent(u.part)}%", 310f, 27f, 12f, weight = 700)
            left("${u.title} · ${d.date("d MMM yyyy", u.at)}", x + 52f, 48f, 11.5f, weight = 600)
        },
        Mold(152f, 152f) {
            val u = until(); rr(16f, 14f, 46f, 138f, 15f, accOff); rr(16f, 14f + 94f * (1 - u.part), 46f, 138f, 15f, acc)
            right(u.title, 139f, 26f, 16f, weight = 700, maxW = 84f); right(d.date("d MMM yyyy", u.at), 139f, 46f, 9.5f, dim, 600, 84f)
            right("${Math.abs(u.days)}", 139f, 87f, 44f, weight = 700, maxW = 84f); right(caption(u), 139f, 125f, 16f, acc, 700, 84f)
        },
        Mold(152f, 152f) {
            val u = until(); val y = Math.abs(u.days) / 365.25
            para(u.title, 14f, 32f, 124f, 13f, weight = 500, lines = 2); text(d.many(R.plurals.mold_days, Math.abs(u.days).toInt()), cx, 76f, 27f, acc, 700, maxW = 124f)
            text(if (y < 1) d.date("d MMM yyyy", u.at) else d.s(R.string.mold_years, String.format(java.util.Locale.US, "%.1f", y)), cx, 128f, 14.5f, weight = 500)
        },
    )
}
