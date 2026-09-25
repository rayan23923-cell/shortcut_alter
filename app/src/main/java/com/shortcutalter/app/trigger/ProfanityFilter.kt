package com.shortcutalter.app.trigger

/**
 * Draft from docs/VOICE_VOCABULARY.md's "مرشّح الكلمات الخادشة/النابية" section, wired into
 * [QuickRunExecutor]: when a typed/spoken query contains profanity, the matcher never even
 * attempts a fuzzy match against the library (the exact scenario that could run the wrong
 * shortcut by accident) — it's rejected up front with a random generic apology instead of
 * the normal "no shortcut matches" message.
 *
 * Deliberately a small, restrained sample — ordinary profanity/insults only, no slurs
 * (racial, religious, sectarian, or orientation-based) — that's a different content-moderation
 * problem entirely, out of scope here. A real deployment should swap this for a maintained
 * community word list per language (e.g. LDNOOBW) rather than hand-writing full coverage.
 */
object ProfanityFilter {
    private val arabicWords = setOf(
        "كسمك", "كس اختك", "احمق", "غبي", "حيوان", "يا كلب", "خرا",
    )
    private val englishWords = setOf(
        "fuck", "shit", "bitch", "asshole", "damn", "idiot", "stupid",
    )

    private val arabicExcuses = listOf(
        "عذراً، لم أفهم قصدك — ممكن تعيد الطلب بصيغة ثانية؟",
        "ما قدرت أفهم هذا الأمر، جرّب تصيغه بطريقة مختلفة.",
        "لم أستطع التعرف على أي اختصار أو أمر بهذا الطلب.",
    )
    private val englishExcuses = listOf(
        "Sorry, I didn't understand that — could you rephrase?",
        "I couldn't quite catch what you meant. Try saying it differently?",
        "I couldn't match that to any shortcut or command.",
    )

    /** Word-level for English (so "class" doesn't match "ass"); substring for Arabic since
     * several entries are themselves multi-word phrases (e.g. "كس اختك"). */
    fun isProfane(query: String): Boolean {
        val normalized = query.lowercase()
        val englishTokens = normalized.split(Regex("\\s+")).toSet()
        return englishWords.any { it in englishTokens } || arabicWords.any { normalized.contains(it) }
    }

    /** Same Arabic-script detection [com.shortcutalter.app.widget.VoiceMessages.detectLanguage]
     * uses, reimplemented locally rather than depending on it — `trigger` is a lower-level
     * package than `widget` and shouldn't reach upward into it. */
    fun randomExcuse(query: String): String {
        val isArabic = query.any { it in '؀'..'ۿ' || it in 'ݐ'..'ݿ' }
        return (if (isArabic) arabicExcuses else englishExcuses).random()
    }
}
