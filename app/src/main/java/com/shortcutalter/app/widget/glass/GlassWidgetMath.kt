package com.shortcutalter.app.widget.glass

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * The pure arithmetic behind the progress and countdown widgets — no Android types, so
 * it's unit-tested on the JVM (see GlassWidgetMathTest) rather than eyeballed on a device.
 */
object GlassWidgetMath {
    data class PeriodProgress(val day: Float, val week: Float, val month: Float, val year: Float)

    /** Fraction (0..1) of the current day/week/month/year that has elapsed at [now]. */
    fun progress(now: LocalDateTime, firstDayOfWeek: DayOfWeek = DayOfWeek.SATURDAY): PeriodProgress {
        val today = now.toLocalDate()
        val dayStart = today.atStartOfDay()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).atStartOfDay()
        val monthStart = today.withDayOfMonth(1).atStartOfDay()
        val yearStart = today.withDayOfYear(1).atStartOfDay()
        return PeriodProgress(
            day = fraction(dayStart, dayStart.plusDays(1), now),
            week = fraction(weekStart, weekStart.plusWeeks(1), now),
            month = fraction(monthStart, monthStart.plusMonths(1), now),
            year = fraction(yearStart, yearStart.plusYears(1), now),
        )
    }

    /** Whole days from [today] until [target]; negative once the date has passed. */
    fun daysUntil(today: LocalDate, target: LocalDate): Long = ChronoUnit.DAYS.between(today, target)

    /** The default countdown target when the user hasn't picked one: next January 1st. */
    fun nextNewYear(today: LocalDate): LocalDate = LocalDate.of(today.year + 1, 1, 1)

    /** Percent (0..100) for display, rounded down so "100%" only shows at the very end. */
    fun percent(fraction: Float): Int = (fraction * 100).toInt().coerceIn(0, 100)

    private fun fraction(start: LocalDateTime, end: LocalDateTime, now: LocalDateTime): Float {
        val total = Duration.between(start, end).seconds.toDouble()
        val done = Duration.between(start, now).seconds.toDouble()
        return (done / total).coerceIn(0.0, 1.0).toFloat()
    }
}
