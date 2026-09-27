package com.shortcutalter.app.platform.actions

import com.google.mlkit.nl.translate.TranslateLanguage
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import com.shortcutalter.core.engine.ShortcutException

/**
 * Resolves a user-typed language — an ISO code ("en"), a BCP-47 tag, or a common English/
 * Arabic language name — to the ML Kit Translate language code [TranslateActions] needs.
 * Most people type "English"/"الإنجليزية", not "en", so [TranslateLanguage.fromLanguageTag]
 * alone (which only understands codes/tags) isn't enough on its own. Language names
 * themselves live in [VoiceLanguageRegistry]'s packs (Phase 6 of docs/SMART_AI_PLAN.md),
 * not here.
 */
object LanguageCodes {
    fun resolve(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw ShortcutException("No target language given")
        TranslateLanguage.fromLanguageTag(trimmed.lowercase().replace('_', '-'))?.let { return it }
        VoiceLanguageRegistry.findLanguageCode(trimmed)?.let { code -> TranslateLanguage.fromLanguageTag(code)?.let { return it } }
        throw ShortcutException("\"$text\" isn't a supported language")
    }
}
