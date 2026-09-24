package com.shortcutalter.app.voice

import com.shortcutalter.core.voice.VoiceLanguagePack

/**
 * Informal English (`en-slang`) — Phase 7 of docs/SMART_AI_PLAN.md. Adds casual synonyms
 * for [EnglishPack]'s formal run/start/open verbs; day names, language names, and
 * normalization are shared with [EnglishPack] since slang doesn't change those. Only
 * single-word slang is listed — `QuickRunMatcher.stripCommandWords` drops whole whitespace-
 * split tokens, so a multi-word phrase (e.g. "kick off") would never match as one token;
 * supporting those would need `stripCommandWords` itself to learn phrase-stripping first,
 * out of scope for this pack.
 */
object EnglishSlangPack {
    val pack: VoiceLanguagePack = VoiceLanguagePack(
        code = "en-slang",
        displayName = "English (informal)",
        commandWords = setOf("yo", "gimme", "lemme"),
        dayNames = emptyMap(),
        languageNames = emptyMap(),
        normalize = EnglishPack.pack.normalize,
    )
}
