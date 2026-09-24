package com.shortcutalter.app.voice

import com.shortcutalter.core.voice.VoiceLanguagePack
import java.util.Calendar

/**
 * Standard/formal Arabic (فصحى). Moved verbatim from the old `QuickRunMatcher`/`AlarmDays`/
 * `LanguageCodes` word lists (Phase 6 of docs/SMART_AI_PLAN.md) — no behavior change, just
 * one shared home instead of three.
 */
object ArabicPack {
    val pack: VoiceLanguagePack = VoiceLanguagePack(
        code = "ar",
        displayName = "العربية (فصحى)",
        commandWords = setOf("شغل", "شغّل", "افتح", "نفذ", "نفّذ", "ابدأ", "ابدء", "اختصار"),
        dayNames = buildMap {
            fun day(value: Int, vararg names: String) = names.forEach { put(normalize(it), value) }
            day(Calendar.SUNDAY, "الأحد", "أحد")
            day(Calendar.MONDAY, "الإثنين", "الاثنين", "إثنين", "اثنين")
            day(Calendar.TUESDAY, "الثلاثاء", "ثلاثاء")
            day(Calendar.WEDNESDAY, "الأربعاء", "أربعاء")
            day(Calendar.THURSDAY, "الخميس", "خميس")
            day(Calendar.FRIDAY, "الجمعة", "جمعة")
            day(Calendar.SATURDAY, "السبت", "سبت")
        },
        languageNames = mapOf(
            "الإنجليزية" to "en", "انجليزي" to "en",
            "العربية" to "ar", "عربي" to "ar",
            "الفرنسية" to "fr", "فرنسي" to "fr",
            "الإسبانية" to "es", "اسباني" to "es",
            "الألمانية" to "de", "الماني" to "de",
            "التركية" to "tr", "تركي" to "tr",
            "الروسية" to "ru", "روسي" to "ru",
            "الصينية" to "zh", "صيني" to "zh",
            "اليابانية" to "ja", "ياباني" to "ja",
            "الكورية" to "ko", "كوري" to "ko",
            "الإيطالية" to "it", "ايطالي" to "it",
            "البرتغالية" to "pt", "برتغالي" to "pt",
            "الهندية" to "hi", "هندي" to "hi",
            "الأردية" to "ur", "اردو" to "ur",
        ),
        normalize = ::normalize,
    )

    /** Folds tashkeel/tatweel/hamza-alef/ى/ة spelling variants a speech recognizer (or a
     * fast typist) routinely introduces — the same fold the old `QuickRunMatcher.
     * normalizeArabic` did, verbatim, now shared for fuzzy voice-command matching and to
     * build [pack]'s day-name keys. Harmless (a no-op beyond lowercasing/whitespace-
     * stripping) on plain ASCII text, which is what lets [VoiceLanguageRegistry] apply it
     * universally regardless of which pack's alias/query it's actually normalizing. */
    private fun normalize(text: String): String {
        val sb = StringBuilder(text.length)
        for (c in text.lowercase()) {
            when (c) {
                'ً', 'ٌ', 'ٍ', 'َ', 'ُ', 'ِ', 'ّ', 'ْ', 'ـ' -> {} // tashkeel/tatweel: drop
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا') // أ إ آ ٱ -> ا
                'ى' -> sb.append('ي') // ى -> ي
                'ة' -> sb.append('ه') // ة -> ه
                ' ', '\t', '\n' -> {} // ignore whitespace differences entirely
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }
}
