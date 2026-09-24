package com.shortcutalter.app.platform.actions

import com.shortcutalter.core.engine.ShortcutException
import java.util.Calendar

/**
 * Parses a user-typed, comma/space-separated list of weekday names — English (full or
 * a common abbreviation) or Arabic (with or without the "ال" definite article) — into
 * `Calendar.SUNDAY..SATURDAY` ints for `AlarmClock.EXTRA_DAYS`. Pure logic, no Context,
 * same "unit-testable without Android" reasoning as `QuickRunMatcher`.
 */
object AlarmDays {
    /** Blank input means "one-time alarm" (no recurrence), same as leaving the field
     * empty in the Clock app itself — returns an empty list rather than throwing. */
    fun parse(text: String): List<Int> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        return trimmed.split(Regex("[,\\s]+")).filter { it.isNotBlank() }.map { token ->
            NAMES[normalize(token)] ?: throw ShortcutException("\"$token\" isn't a day of the week")
        }
    }

    private fun normalize(token: String): String {
        var t = token.trim().lowercase()
        if (t.startsWith("ال")) t = t.removePrefix("ال")
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        return t
    }

    private val NAMES: Map<String, Int> = buildMap {
        fun day(value: Int, vararg names: String) = names.forEach { put(normalize(it), value) }
        day(Calendar.SUNDAY, "sunday", "sun", "الأحد", "أحد")
        day(Calendar.MONDAY, "monday", "mon", "الإثنين", "الاثنين", "إثنين", "اثنين")
        day(Calendar.TUESDAY, "tuesday", "tue", "tues", "الثلاثاء", "ثلاثاء")
        day(Calendar.WEDNESDAY, "wednesday", "wed", "الأربعاء", "أربعاء")
        day(Calendar.THURSDAY, "thursday", "thu", "thur", "thurs", "الخميس", "خميس")
        day(Calendar.FRIDAY, "friday", "fri", "الجمعة", "جمعة")
        day(Calendar.SATURDAY, "saturday", "sat", "السبت", "سبت")
    }
}
