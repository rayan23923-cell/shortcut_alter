package com.shortcutalter.app.platform.actions

import com.google.mlkit.nl.translate.TranslateLanguage
import com.shortcutalter.core.engine.ShortcutException

/**
 * Resolves a user-typed language — an ISO code ("en"), a BCP-47 tag, or a common English/
 * Arabic language name — to the ML Kit Translate language code [TranslateActions] needs.
 * Most people type "English"/"الإنجليزية", not "en", so [TranslateLanguage.fromLanguageTag]
 * alone (which only understands codes/tags) isn't enough on its own.
 */
object LanguageCodes {
    fun resolve(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw ShortcutException("No target language given")
        TranslateLanguage.fromLanguageTag(trimmed.lowercase().replace('_', '-'))?.let { return it }
        NAMES[trimmed.lowercase()]?.let { code -> TranslateLanguage.fromLanguageTag(code)?.let { return it } }
        throw ShortcutException("\"$text\" isn't a supported language")
    }

    private val NAMES: Map<String, String> = mapOf(
        "english" to "en", "الإنجليزية" to "en", "انجليزي" to "en",
        "arabic" to "ar", "العربية" to "ar", "عربي" to "ar",
        "french" to "fr", "الفرنسية" to "fr", "فرنسي" to "fr",
        "spanish" to "es", "الإسبانية" to "es", "اسباني" to "es",
        "german" to "de", "الألمانية" to "de", "الماني" to "de",
        "turkish" to "tr", "التركية" to "tr", "تركي" to "tr",
        "russian" to "ru", "الروسية" to "ru", "روسي" to "ru",
        "chinese" to "zh", "الصينية" to "zh", "صيني" to "zh",
        "japanese" to "ja", "اليابانية" to "ja", "ياباني" to "ja",
        "korean" to "ko", "الكورية" to "ko", "كوري" to "ko",
        "italian" to "it", "الإيطالية" to "it", "ايطالي" to "it",
        "portuguese" to "pt", "البرتغالية" to "pt", "برتغالي" to "pt",
        "hindi" to "hi", "الهندية" to "hi", "هندي" to "hi",
        "urdu" to "ur", "الأردية" to "ur", "اردو" to "ur",
    )
}
