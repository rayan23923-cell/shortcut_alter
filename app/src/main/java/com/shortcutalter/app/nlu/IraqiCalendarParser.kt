package com.shortcutalter.app.nlu

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Best-effort split of `CREATE_CALENDAR_EVENT`'s free-form remainder text into the three
 * slots `calendar.add_event` needs (title/start/end).
 *
 * Deliberately conservative on the date: it only auto-maps a query where a *relative* day
 * is actually said (اليوم/امس... no — today/tomorrow/day-after-tomorrow), never defaulting
 * a bare "سوي موعد اجتماع الساعة خمسة" (no day mentioned at all) to today — silently picking
 * a day the user didn't say risks creating the appointment on the wrong date, which is worse
 * than not auto-running it (same "decline rather than guess wrong" rule as
 * [IraqiEntityParsers]). Explicit calendar dates ("15 نيسان") are **not** handled yet — a
 * real gap, called out here rather than silently pretending otherwise.
 *
 * The time is optional: a recognized time (via [IraqiEntityParsers.parseAlarmTime]) is used
 * if present, otherwise the event defaults to [DEFAULT_HOUR]:00 for [DEFAULT_DURATION_HOURS]
 * — an explicit, documented default rather than declining outright, since a same-day/next-day
 * appointment with no stated time is still a real, useful event to have created.
 */
internal object IraqiCalendarParser {
    data class Fields(val title: String, val start: String, val end: String)

    private val FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private val DAY_AFTER_TOMORROW = listOf("بعد بكره", "بعد بكرة", "بعد باچر", "بعد غدا", "بعد غد")
    private val TOMORROW = listOf("بكره", "بكرة", "باچر", "غدا", "غداً", "غد")
    private val TODAY = listOf("اليوم")

    private const val DEFAULT_HOUR = 9
    private const val DEFAULT_DURATION_HOURS = 1L
    private const val DEFAULT_TITLE = "موعد"

    fun parse(remainder: String): Fields? {
        var tokens = remainder.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        val date = when {
            containsPhrase(tokens, DAY_AFTER_TOMORROW) -> { tokens = removePhrase(tokens, DAY_AFTER_TOMORROW); LocalDate.now().plusDays(2) }
            containsPhrase(tokens, TOMORROW) -> { tokens = removePhrase(tokens, TOMORROW); LocalDate.now().plusDays(1) }
            containsPhrase(tokens, TODAY) -> { tokens = removePhrase(tokens, TODAY); LocalDate.now() }
            else -> return null // no recognizable date — decline rather than guess a day
        }

        val timeText = tokens.joinToString(" ")
        val time = IraqiEntityParsers.parseAlarmTime(timeText)
        if (time != null) tokens = tokens.filterNot { IraqiEntityParsers.isTimeVocabularyToken(it) }
        val (hour, minute) = time ?: (DEFAULT_HOUR to 0)

        val title = tokens.joinToString(" ").trim().ifBlank { DEFAULT_TITLE }
        val start = LocalDateTime.of(date, java.time.LocalTime.of(hour, minute))
        val end = start.plusHours(DEFAULT_DURATION_HOURS)
        return Fields(title, FORMATTER.format(start), FORMATTER.format(end))
    }

    /** [phrases] are checked longest-first by the caller's ordering (day-after-tomorrow
     * before tomorrow before today) so e.g. "بعد بكره" is matched whole rather than only
     * its "بكره" suffix — [containsPhrase]/[removePhrase] work on the token *sequence*
     * (each phrase split into its own words) rather than a substring search, since a
     * multi-word phrase's words are separate tokens after [remainder]'s own tokenizing. */
    private fun containsPhrase(tokens: List<String>, phrases: List<String>): Boolean =
        phrases.any { phrase -> tokens.windowedMatches(phrase.split(" ")) }

    private fun removePhrase(tokens: List<String>, phrases: List<String>): List<String> {
        for (phrase in phrases) {
            val words = phrase.split(" ")
            val index = tokens.indexOfWindow(words)
            if (index >= 0) return tokens.subList(0, index) + tokens.subList(index + words.size, tokens.size)
        }
        return tokens
    }

    private fun List<String>.windowedMatches(words: List<String>): Boolean = indexOfWindow(words) >= 0

    private fun List<String>.indexOfWindow(words: List<String>): Int {
        if (words.size > size) return -1
        for (start in 0..(size - words.size)) {
            if (subList(start, start + words.size) == words) return start
        }
        return -1
    }
}
