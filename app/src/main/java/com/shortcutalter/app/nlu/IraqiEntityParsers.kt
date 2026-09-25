package com.shortcutalter.app.nlu

import java.net.URLEncoder

/**
 * Turns the raw leftover text [IraqiIntentMatcher.Match.remainder] hands back into the plain
 * numbers/seconds a platform action actually needs. Input here has already gone through
 * [IraqiIntentMatcher.normalize] — including the attached-time/period token_rules added for
 * `SET_ALARM` support (see `data/iraqi_normalizer/`'s `NORMALIZER_REPORT.md` §9/§10) — so
 * every phrasing of "9am" (بتسعة الصبح / الساعة تسعة الصبح / تسعة الصبح) has already collapsed
 * to the same canonical "الساعة تسعة الصبح" form by the time it reaches [parseAlarmTime].
 */
internal object IraqiEntityParsers {
    // Written in the post-unicode_normalize spelling (ة already folded to ه) for the same
    // reason data/iraqi_normalizer/gen.py's HOUR_NUMBER_WORDS is — matching on "تسعة" here
    // would never fire since normalize() has already turned it into "تسعه".
    private val HOUR_WORDS = listOf(
        "اثنا عشر" to 12, "احد عشر" to 11, "واحد" to 1, "اثنين" to 2, "ثلاثه" to 3,
        "اربعه" to 4, "خمسه" to 5, "سته" to 6, "سبعه" to 7, "ثمانيه" to 8,
        "تسعه" to 9, "عشره" to 10,
    ).sortedByDescending { it.first.length }

    private val TENS_WORDS = mapOf(
        "عشره" to 10, "عشرين" to 20, "ثلاثين" to 30, "اربعين" to 40, "خمسين" to 50,
        "ستين" to 60, "سبعين" to 70, "ثمانين" to 80, "تسعين" to 90, "مية" to 100, "مئة" to 100,
    )

    private val PM_PERIODS = listOf("العصر", "المسا", "بالليل")
    private val MORNING_PERIODS = listOf("الصبح", "الفجر", "الضحى")
    private val NOON = "الظهر"

    /** "الساعة تسعة الصبح" / "الساعة سبعة والنص الصبح" / "الساعة ثلاثة الا ربع الظهر" -> a
     * 24-hour (hour, minute) pair, or null if no recognizable hour word is present. A
     * trailing " خاص <label>" (an optional alarm label — see the `optional_label` entity in
     * `SET_ALARM`'s dataset generation) is stripped first, since it isn't part of the time. */
    fun parseAlarmTime(rawText: String): Pair<Int, Int>? {
        val text = rawText.substringBefore(" خاص ").trim()
        if (text.isBlank()) return null
        var (_, hour) = HOUR_WORDS.firstOrNull { (word, _) -> text.contains(word) } ?: return null

        val minute = when {
            text.contains("الا ربع") -> { hour = previousHour(hour); 45 }
            text.contains("الا خمس دقايق") -> { hour = previousHour(hour); 55 }
            text.contains("والربع") -> 15
            text.contains("والنص") -> 30
            text.contains("وعشرين دقيقة") -> 20
            else -> 0
        }

        // "hour != 12" here matters: "الساعة اثنا عشر الظهر" (12 noon) must NOT get treated
        // as a PM hour to shift (12+12=24 would be wrong) — only 1-11 o'clock said with
        // "الظهر" (early afternoon) counts as this kind of PM.
        val isPm = PM_PERIODS.any { text.contains(it) } || (text.contains(NOON) && hour != 12)
        val isMorning = MORNING_PERIODS.any { text.contains(it) }
        var hour24 = hour
        if (isPm && hour24 in 1..11) hour24 += 12
        // Only an *explicit* morning marker zeroes a bare "12" to midnight — matching
        // SmartCommand.applyMeridiem's own convention elsewhere in this app. Without that
        // check, "الساعة اثنا عشر الظهر" (noon) would wrongly fall through to 0 here too,
        // since isPm is deliberately false for exactly that case (see the comment above).
        if (isMorning && hour24 == 12) hour24 = 0
        return hour24 to minute
    }

    private fun previousHour(hour: Int) = if (hour == 1) 12 else hour - 1

    /** "20%" / "70%" / "عشرين بالمية" / bare "خمسين" -> 0..100, or null if nothing
     * recognizable is present. Used by `SET_VOLUME`/`SET_BRIGHTNESS`. */
    fun parsePercent(text: String): Int? {
        Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { return it.coerceIn(0, 100) }
        for ((word, value) in TENS_WORDS) if (text.contains(word)) return value
        return null
    }

    /** "خمس دقايق" / "ربع ساعة" / "نص ساعة" / "ساعتين" / "ساعة" -> whole seconds, or null.
     * Used by `SET_TIMER`. Deliberately narrow (the handful of phrasings the dataset itself
     * generates) rather than a general duration parser — a phrase this doesn't recognize
     * just means `SET_TIMER` isn't auto-run, not a wrong timer being set. */
    fun parseDurationSeconds(text: String): Int? {
        return when {
            text.contains("ربع ساعة") -> 15 * 60
            text.contains("نص ساعة") || text.contains("نصف ساعة") -> 30 * 60
            text.contains("ساعتين") -> 2 * 3600
            text.contains("ساعة") -> 3600
            else -> {
                // "دق" (not "دقيق") on purpose: the plural "دقايق"/"دقائق" doesn't contain
                // "دقيق" as a substring (different internal vowel pattern from "دقيقة"),
                // only "دقيقة" itself does — "دق" is the one prefix both share.
                val minutes = Regex("(\\d+)\\s*دق").find(text)?.groupValues?.get(1)?.toIntOrNull()
                    ?: DIGIT_WORDS.entries.firstOrNull { (word, _) -> text.contains(word) }
                        ?.takeIf { text.contains("دق") }?.value
                minutes?.times(60)
            }
        }
    }

    // Small (1-10) cardinal words only — the dataset's duration values never spell out a
    // larger minute count in words ("خمس دقايق", not "خمسطعش دقيقة").
    private val DIGIT_WORDS = mapOf(
        "خمس" to 5, "عشر" to 10, "ثلاث" to 3, "اربع" to 4, "ست" to 6, "سبع" to 7, "ثمان" to 8, "تسع" to 9,
    )

    /** "صامت"/"الوضع الصامت" -> "Silent", "اهتزاز"/"وضع الاهتزاز" -> "Vibrate", else
     * "Normal" — the three [ParamKind.CHOICE][com.shortcutalter.core.model.ParamKind.CHOICE]
     * values `device.set_ringer_mode` accepts. */
    fun mapRingerMode(text: String): String = when {
        text.contains("صامت") -> "Silent"
        text.contains("اهتزاز") -> "Vibrate"
        else -> "Normal"
    }

    fun googleSearchUrl(query: String): String =
        "https://www.google.com/search?q=${URLEncoder.encode(query, "UTF-8")}"

    fun urlEncode(text: String): String = URLEncoder.encode(text, "UTF-8")

    // Post-unicode_normalize spelling again, same reason as HOUR_WORDS above.
    private val UNIT_WORDS = mapOf(
        "واحد" to 1, "اثنين" to 2, "ثلاثه" to 3, "اربعه" to 4, "خمسه" to 5,
        "سته" to 6, "سبعه" to 7, "ثمانيه" to 8, "تسعه" to 9,
    )

    private val OPERATOR_WORDS = listOf("زائد" to "+", "ناقص" to "-", "ضرب" to "*", "تقسيم" to "/", "على" to "/")

    /** "خمسة زائد ثلاثة" -> "5+3" (fed to `MathEvaluator` by `CALCULATE_MATH`'s mapping).
     * Narrow on purpose, same reasoning as [parseDurationSeconds] — a single
     * "<number> <operator word> <number>" phrase, not a general expression parser; anything
     * more complex just means `CALCULATE_MATH` isn't auto-run for that phrasing. Digits are
     * tried first so a query that's already numeric ("12 + 5") still works without going
     * through the word lookup at all. */
    fun parseArabicMathExpression(text: String): String? {
        Regex("[0-9]+\\s*[+\\-*/]\\s*[0-9]+").find(text)?.let { return it.value.replace(" ", "") }
        for ((word, symbol) in OPERATOR_WORDS) {
            val index = text.indexOf(word)
            if (index < 0) continue
            val left = parseNumberWord(text.substring(0, index).trim()) ?: continue
            val right = parseNumberWord(text.substring(index + word.length).trim()) ?: continue
            return "$left$symbol$right"
        }
        return null
    }

    private fun parseNumberWord(text: String): Int? {
        Regex("^(\\d+)$").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        TENS_WORDS[text]?.let { return it }
        UNIT_WORDS[text]?.let { return it }
        return null
    }
}
