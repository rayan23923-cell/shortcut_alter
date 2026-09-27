package com.shortcutalter.app.platform.actions

import com.shortcutalter.app.voice.VoiceLanguageRegistry
import com.shortcutalter.core.engine.ShortcutException

/**
 * Parses a user-typed, comma/space-separated list of weekday names — English (full or
 * a common abbreviation) or Arabic (with or without the "ال" definite article) — into
 * `Calendar.SUNDAY..SATURDAY` ints for `AlarmClock.EXTRA_DAYS`. Pure logic, no Context,
 * same "unit-testable without Android" reasoning as `QuickRunMatcher`. Day names
 * themselves live in [VoiceLanguageRegistry]'s packs (Phase 6 of docs/SMART_AI_PLAN.md),
 * not here.
 */
object AlarmDays {
    /** Blank input means "one-time alarm" (no recurrence), same as leaving the field
     * empty in the Clock app itself — returns an empty list rather than throwing. */
    fun parse(text: String): List<Int> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        return trimmed.split(Regex("[,\\s]+")).filter { it.isNotBlank() }.map { token ->
            VoiceLanguageRegistry.findDay(token) ?: throw ShortcutException("\"$token\" isn't a day of the week")
        }
    }
}
