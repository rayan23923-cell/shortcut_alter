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
    internal val HOUR_WORDS = listOf(
        "اثنا عشر" to 12, "احد عشر" to 11, "واحد" to 1, "اثنين" to 2, "ثلاثه" to 3,
        "اربعه" to 4, "خمسه" to 5, "سته" to 6, "سبعه" to 7, "ثمانيه" to 8,
        "تسعه" to 9, "عشره" to 10,
    ).sortedByDescending { it.first.length }

    private val TENS_WORDS = mapOf(
        "عشره" to 10, "عشرين" to 20, "ثلاثين" to 30, "اربعين" to 40, "خمسين" to 50,
        "ستين" to 60, "سبعين" to 70, "ثمانين" to 80, "تسعين" to 90, "مية" to 100, "مئة" to 100, "ميه" to 100, "مئه" to 100, "ميت" to 100,
    )

    // 11-19, both formal ("ثلاثه عشر") and the informal Iraqi "-طعش" forms ("ثلطعش") — a
    // 2-token map key like HOUR_WORDS' own "اثنا عشر" matches fine against the trimmed
    // multi-word substring parseNumberWord receives from parseArabicMathExpression.
    private val TEENS_WORDS = mapOf(
        "احد عشر" to 11, "اثنا عشر" to 12, "ثلاثه عشر" to 13, "اربعه عشر" to 14,
        "خمسه عشر" to 15, "سته عشر" to 16, "سبعه عشر" to 17, "ثمانيه عشر" to 18, "تسعه عشر" to 19,
        "حدعشر" to 11, "اثنعشر" to 12, "ثلطعش" to 13, "اربعطعش" to 14, "خمسطعش" to 15,
        "سطعش" to 16, "سبعطعش" to 17, "ثمنطعش" to 18, "تسعطعش" to 19,
    )

    internal val PM_PERIODS = listOf("العصر", "المسا", "بالليل")
    internal val MORNING_PERIODS = listOf("الصبح", "الفجر", "الضحى")
    internal const val NOON = "الظهر"

    // Every individual word that can appear as part of a time phrase [parseAlarmTime]
    // recognizes — used by IraqiCalendarParser to strip the time portion out of a
    // CREATE_CALENDAR_EVENT remainder before treating whatever's left as the event title,
    // without duplicating the word lists above.
    private val TIME_GLUE_WORDS = setOf("الساعه", "والربع", "والنص", "الا", "ربع", "خمس", "دقايق", "وعشرين", "دقيقه")
    private val TIME_VOCABULARY_TOKENS: Set<String> by lazy {
        TIME_GLUE_WORDS + PM_PERIODS + MORNING_PERIODS + NOON +
            HOUR_WORDS.flatMap { it.first.split(" ") } + TEENS_WORDS.keys.flatMap { it.split(" ") }
    }

    /** Whether [token] is part of the time-phrase vocabulary [parseAlarmTime] recognizes —
     * see [TIME_VOCABULARY_TOKENS]. */
    internal fun isTimeVocabularyToken(token: String): Boolean = token in TIME_VOCABULARY_TOKENS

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
            // "دقيقة" (ة) here was a second real bug found alongside parseDurationSeconds'
            // own — post-normalize() this is always "دقيقه" (ه), so this branch could never
            // actually match in production either.
            text.contains("وعشرين دقيقه") -> 20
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
        // "الصوت صفر" (owner's log, 2026-12-28): zero as a whole word only (not "اصفر").
        if (text.split(' ').any { it == "صفر" || it == "zero" }) return 0
        return null
    }

    /** "خمس دقايق" / "ربع ساعه" / "نص ساعه" / "ساعتين" / "ساعه" -> whole seconds, or null.
     * Used by `SET_TIMER`. Deliberately narrow (the handful of phrasings the dataset itself
     * generates) rather than a general duration parser — a phrase this doesn't recognize
     * just means `SET_TIMER` isn't auto-run, not a wrong timer being set.
     *
     * Spelled with ه, not ة (post-`normalize()` again, same reason as [HOUR_WORDS]) — this
     * was a real, live bug found while adding [IraqiCalendarParser]: every branch below used
     * to check for "ساعة" (ة), which [IraqiIntentMatcher.normalize] always folds to "ساعه"
     * (ه) before this function ever sees it, so "ربع ساعة"/"نص ساعة"/bare "ساعة" could never
     * actually match in production — only the unaffected "ساعتين" (no ة in it) ever worked. */
    fun parseDurationSeconds(text: String): Int? {
        Regex("(\\d+)\\s*ساع").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { return it * 3600 }
        Regex("(\\d+)\\s*ثاني").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        return when {
            text.contains("ساعه ونص") || text.contains("ساعه ونصف") -> 90 * 60
            text.contains("ربع ساعه") -> 15 * 60
            text.contains("نص ساعه") || text.contains("نصف ساعه") -> 30 * 60
            text.contains("ساعتين") -> 2 * 3600
            text.contains("ساعه") -> 3600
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

    /**
     * What to be reminded of: the reminder's words without the time phrase ("بعد ربع ساعة اطفي
     * الطباخ" -> "اطفي الطباخ").
     */
    fun reminderLabel(text: String): String {
        val drop = setOf("بعد", "خلال", "ب", "على", "عله", "الساعه", "ساعه", "ساعتين", "ساعات", "دقيقه", "دقايق", "دقائق", "دقيقتين", "ثانيه", "ثواني",
            "ربع", "نص", "نصف", "الا", "و", "الصبح", "الصباح", "الظهر", "العصر", "المغرب", "بالليل", "الليل", "المسا", "المساء", "حتى", "اني", "ان", "عن", "تذكير")
        return text.split(' ').filter { t ->
            t.isNotBlank() && t !in drop && !isTimeVocabularyToken(t) && !t.all { it.isDigit() } && DIGIT_WORDS.keys.none { t == it || t == it + "ه" || t == it + "ة" }
        }.joinToString(" ").trim()
    }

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

    // Longer/more specific phrases first, so e.g. "مقسوم على" (divide) is matched whole
    // rather than accidentally splitting on the bare "على" inside it first.
    private val OPERATOR_WORDS = listOf(
        "مضروب في" to "*", "مقسوم على" to "/",
        "زائد" to "+", "جمع" to "+",
        "ناقص" to "-", "طرح" to "-",
        "ضرب" to "*", "في" to "*",
        "تقسيم" to "/", "قسمة" to "/", "على" to "/",
    )

    /** "خمسة زائد ثلاثة" -> "5+3", "عشرين ضرب خمسة" -> "20*5" (fed to `MathEvaluator` by
     * `CALCULATE_MATH`'s mapping) — covers all four operators, not just addition. Narrow on
     * purpose, same reasoning as [parseDurationSeconds]: a single "<number> <operator word>
     * <number>" phrase, not a general expression parser; anything more complex just means
     * `CALCULATE_MATH` isn't auto-run for that phrasing. Digits are tried first so a query
     * that's already numeric ("12 + 5") still works without going through the word lookup
     * at all. A wrong operator-word split (e.g. matching "على" inside a longer, unrelated
     * word) is self-correcting: [parseNumberWord] only accepts its exact narrow vocabulary,
     * so a bad split just fails to parse as two numbers and the next candidate is tried,
     * rather than silently computing a wrong result. */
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

    /** A single number word/phrase — digits, units (1-9), teens (11-19, formal and the
     * informal Iraqi "-طعش" forms), tens/hundred (10, 20..90, 100), or a two-word compound
     * ("خمسه وعشرين" = 25, "unit و tens"). Anything else (larger compounds, ordinals, ...)
     * isn't recognized — same "decline rather than guess wrong" rule as the rest of this
     * object. */
    private fun parseNumberWord(text: String): Int? {
        Regex("^(\\d+)$").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        TEENS_WORDS[text]?.let { return it }
        TENS_WORDS[text]?.let { return it }
        UNIT_WORDS[text]?.let { return it }
        // "خمسه وعشرين" (25) — Arabic's "و" (and) is normally written attached to the
        // following word ("وعشرين"), not as its own token, so the tens word is looked up
        // both as-is and with a leading "و" stripped (a bare "و" token, if present anyway,
        // is filtered out first so either spelling ends up as exactly two parts).
        val parts = text.split(Regex("\\s+")).filter { it.isNotBlank() && it != "و" }
        if (parts.size == 2) {
            val unit = UNIT_WORDS[parts[0]]
            val tens = TENS_WORDS[parts[1]] ?: TENS_WORDS[parts[1].removePrefix("و")]
            if (unit != null && tens != null && tens >= 20) return unit + tens
        }
        return null
    }
}
