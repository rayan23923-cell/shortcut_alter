package com.shortcutalter.app.trigger

import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.QuickRunNotification
import com.shortcutalter.core.engine.MathEvaluator
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut

/**
 * A handful of commands answered directly, without needing a saved shortcut at all —
 * "اجمعلي 1+1" (compute an arithmetic expression), "اتصل بأحمد"/"call Ahmed" (look up a
 * contact and place the call), and "سوّي لي منبه الساعة التاسعة"/"set an alarm for 9" (open
 * the Clock app's own alarm-creation screen already filled in) — tried by [QuickRunReceiver]
 * only *after* [QuickRunMatcher] finds no saved shortcut, so a real shortcut whose name
 * happens to look like one of these always wins. Each one is built as a tiny, never-saved
 * [Shortcut] run through the same [com.shortcutalter.core.engine.ShortcutRunner] pipeline as
 * everything else — permission checks, error messages and the headless result notification
 * (for the math case, via the "Show Result" step) all come for free that way, instead of
 * duplicating call/contact/math/alarm logic here.
 */
object SmartCommand {
    private val CALL_PREFIXES = listOf("اتصل على", "اتصل ب", "كلم", "call ", "phone ")

    private val ALARM_KEYWORDS = listOf(
        "منبه", "نبّهني", "نبهني", "ايقظني", "أيقظني",
        "alarm", "wake me up", "wake me",
    )

    /** Feminine ordinals, since Arabic hours are always spoken against the feminine noun
     * "الساعة" — "الساعة التاسعة" ("the ninth hour"), never the masculine "التاسع". Sorted
     * longest-key-first wherever used so "الثانية عشرة" (12) is tried before the "الثانية"
     * (2) it contains as a substring. */
    private val ARABIC_HOUR_WORDS = mapOf(
        "الواحدة" to 1, "الثانية عشرة" to 12, "الثانية" to 2, "الثالثة" to 3, "الرابعة" to 4,
        "الخامسة" to 5, "السادسة" to 6, "السابعة" to 7, "الثامنة" to 8, "التاسعة" to 9,
        "العاشرة" to 10, "الحادية عشرة" to 11,
    )

    private val PM_WORDS = listOf("pm", "م", "مساء", "مساءً", "مساءًً")
    private val AM_WORDS = listOf("am", "ص", "صباحا", "صباحاً")
    private const val PM_PHRASE = "بعد الظهر"

    /** True if this was recognized and handled (successfully or not) — the caller should
     * stop, rather than falling through to "no shortcut matches". */
    suspend fun tryHandle(context: Context, query: String): Boolean {
        val callee = parseCallCommand(query)
        if (callee != null) {
            runEphemeral(
                context,
                listOf(
                    ActionStep("1", "communication.get_contact", mapOf("name" to callee)),
                    ActionStep("2", "communication.call", mapOf("number" to "{{input}}")),
                ),
            )
            return true
        }

        val alarmTime = parseAlarmCommand(query)
        if (alarmTime != null) {
            val (hour, minute) = alarmTime
            runEphemeral(
                context,
                listOf(ActionStep("1", "device.set_alarm", mapOf("hour" to hour.toString(), "minute" to minute.toString()))),
            )
            return true
        }

        val expression = extractMathExpression(query) ?: return false
        runEphemeral(
            context,
            listOf(
                ActionStep("1", "math.calculate", mapOf("expression" to expression)),
                ActionStep("2", "interaction.show_result", mapOf("text" to "{{input}}")),
            ),
        )
        return true
    }

    /** "منبه الساعة 9"/"نبهني الساعة التاسعة"/"set an alarm for 9:30" -> (hour 0-23, minute).
     * Only looks for a time once an alarm keyword is present, so an unrelated sentence with
     * a bare number in it is never mistaken for one. `device.set_alarm`'s own action doesn't
     * skip the Clock app's confirmation UI (see [AlarmActions]), so an AM/PM guess this gets
     * wrong is still just one tap away from being corrected, not silently wrong. */
    internal fun parseAlarmCommand(query: String): Pair<Int, Int>? {
        if (ALARM_KEYWORDS.none { query.contains(it, ignoreCase = true) }) return null
        return extractDigitalTime(query) ?: extractArabicWordTime(query)
    }

    private fun extractDigitalTime(query: String): Pair<Int, Int>? {
        val match = Regex("""(\d{1,2})[:.،](\d{2})|\b(\d{1,2})\b""")
            .findAll(query)
            .mapNotNull { m ->
                val hour = (m.groupValues[1].ifEmpty { null } ?: m.groupValues[3]).toIntOrNull()
                val minute = m.groupValues[2].ifEmpty { "0" }.toIntOrNull()
                if (hour != null && hour in 0..23 && minute != null && minute in 0..59) hour to minute else null
            }
            .firstOrNull() ?: return null
        return applyMeridiem(query, match.first, match.second)
    }

    private fun extractArabicWordTime(query: String): Pair<Int, Int>? {
        val (word, hour) = ARABIC_HOUR_WORDS.entries.sortedByDescending { it.key.length }
            .firstOrNull { query.contains(it.key) } ?: return null
        val afterWord = query.substringAfter(word)
        val minute = when {
            afterWord.contains("الا ربع") || afterWord.contains("إلا ربع") -> 45
            afterWord.contains("الا ثلث") || afterWord.contains("إلا ثلث") -> 40
            afterWord.contains("النصف") -> 30
            afterWord.contains("الربع") -> 15
            else -> 0
        }
        // "quarter/third to" means the *previous* hour, not this one.
        val adjustedHour = if (minute == 45 || minute == 40) (if (hour == 1) 12 else hour - 1) else hour
        return applyMeridiem(query, adjustedHour, minute)
    }

    /** Single-letter markers ("م", "ص") can't use plain substring [String.contains] the way
     * the longer words above do — "منبه" itself starts with "م", so a substring check would
     * misread the *trigger word* as "مساء" and silently flip every alarm to PM. Whole-token
     * comparison (same fix [QuickRunMatcher.stripCommandWords] uses for the same underlying
     * reason: Java's `\b` never finds a boundary around Arabic text at all) sidesteps that —
     * "منبه" is never *equal* to "م", only accidentally contains it. */
    private fun applyMeridiem(query: String, hour12: Int, minute: Int): Pair<Int, Int> {
        var hour = hour12
        val tokens = query.split(Regex("\\s+"))
        val isPm = tokens.any { token -> PM_WORDS.any { token.equals(it, ignoreCase = true) } } || query.contains(PM_PHRASE)
        val isAm = tokens.any { token -> AM_WORDS.any { token.equals(it, ignoreCase = true) } }
        if (isPm && hour in 1..11) hour += 12
        if (isAm && hour == 12) hour = 0
        return hour to minute
    }

    /** "اتصل على أحمد", "اتصل بأحمد" (the "ب" attaches directly, no space, and may carry a
     * trailing tatweel from some keyboards/recognizers — stripped from the extracted name),
     * "كلم أحمد", "call Ahmed"/"phone Ahmed". Internal (not private) so it's unit-testable
     * without a Context, same idea as [QuickRunMatcher]. */
    internal fun parseCallCommand(query: String): String? {
        val trimmed = query.trim()
        for (prefix in CALL_PREFIXES) {
            if (trimmed.startsWith(prefix, ignoreCase = true)) {
                val name = trimmed.substring(prefix.length).replace("ـ", "").trim()
                if (name.isNotEmpty()) return name
            }
        }
        return null
    }

    /** Pulls out the longest run of digits/operators/parentheses in the query and tries to
     * evaluate it — works whichever verb (جمع/اضرب/اقسم/اطرح/add/multiply/…) surrounds it,
     * since by the time it's spoken the actual numbers and symbols are unambiguous. Requires
     * both a digit *and* an operator in the same run, so a bare number (or a code like
     * "12345678") is never mistaken for a computable expression. Internal for the same
     * testability reason as [parseCallCommand]. */
    internal fun extractMathExpression(query: String): String? {
        val candidates = Regex("[0-9+\\-*/x×÷^().,\\s]+").findAll(query).map { it.value.trim() }
        for (candidate in candidates) {
            if (candidate.isBlank()) continue
            if (candidate.none { it.isDigit() }) continue
            if (candidate.none { it in "+-*/x×÷^" }) continue
            val normalized = candidate.replace(',', '.').replace('×', '*').replace('x', '*').replace('X', '*').replace('÷', '/')
            if (runCatching { MathEvaluator.evaluate(normalized) }.isSuccess) return normalized
        }
        return null
    }

    private suspend fun runEphemeral(context: Context, actions: List<ActionStep>) {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            QuickRunNotification.post(context, "Unlock your phone first to run this")
            return
        }
        val shortcut = Shortcut(id = "smart-command", name = "Smart Command", actions = actions)
        val container = (context.applicationContext as ShortcutAlterApp).container
        container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
    }
}
