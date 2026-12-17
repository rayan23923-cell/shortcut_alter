package com.shortcutalter.app.widget.glass

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class GlassWidgetMathTest {
    @Test
    fun `noon is half the day`() {
        val p = GlassWidgetMath.progress(LocalDateTime.of(2026, 3, 10, 12, 0))
        assertEquals(50, GlassWidgetMath.percent(p.day))
    }

    @Test
    fun `start of period is zero and month uses its real length`() {
        val p = GlassWidgetMath.progress(LocalDateTime.of(2026, 2, 1, 0, 0))
        assertEquals(0, GlassWidgetMath.percent(p.day))
        assertEquals(0, GlassWidgetMath.percent(p.month))
        // Feb 15 00:00 of a 28-day February is exactly 50%.
        val mid = GlassWidgetMath.progress(LocalDateTime.of(2026, 2, 15, 0, 0))
        assertEquals(50, GlassWidgetMath.percent(mid.month))
    }

    @Test
    fun `week starts on the configured day`() {
        // 2026-12-19 is a Saturday.
        val sat = GlassWidgetMath.progress(LocalDateTime.of(2026, 12, 19, 0, 0), DayOfWeek.SATURDAY)
        assertEquals(0, GlassWidgetMath.percent(sat.week))
        val mon = GlassWidgetMath.progress(LocalDateTime.of(2026, 12, 19, 0, 0), DayOfWeek.MONDAY)
        assertEquals(71, GlassWidgetMath.percent(mon.week)) // 5 of 7 days
    }

    @Test
    fun `countdown counts whole days and goes negative after the date`() {
        val today = LocalDate.of(2026, 12, 17)
        assertEquals(15, GlassWidgetMath.daysUntil(today, GlassWidgetMath.nextNewYear(today)))
        assertEquals(-2, GlassWidgetMath.daysUntil(today, LocalDate.of(2026, 12, 15)))
    }

    @Test
    fun `percent is clamped`() {
        assertEquals(0, GlassWidgetMath.percent(-1f))
        assertEquals(100, GlassWidgetMath.percent(2f))
    }
}
