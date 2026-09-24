package com.shortcutalter.core.voice

/**
 * Everything a single language or dialect's voice-command support needs, gathered in one
 * place instead of three separately-scattered word lists (Phase 6 of docs/SMART_AI_PLAN.md
 * — see `QuickRunMatcher`/`AlarmDays`/`LanguageCodes` in `:app`, this pack's consumers).
 * Adding a new language/dialect becomes "implement one pack + register it", not "hunt down
 * every file that keeps its own list".
 */
data class VoiceLanguagePack(
    val code: String,
    val displayName: String,
    /** Words stripped from a spoken/typed run-command sentence before matching a shortcut's
     * name — compared case-insensitively, as literal tokens (no folding). */
    val commandWords: Set<String>,
    /** Day-of-week names (`java.util.Calendar.SUNDAY`..`SATURDAY`), keyed by [normalize]'s
     * output — a lookup must normalize its query the same way before indexing this map. */
    val dayNames: Map<String, Int>,
    /** Language names (for the translate action), keyed by the raw lowercased name —
     * deliberately NOT run through [normalize], since folding would collapse distinct
     * spellings this pack lists on purpose (e.g. Arabic's hamza variants). */
    val languageNames: Map<String, String>,
    /** Folds this language's own spelling variants (diacritics, letter variants, casing)
     * so imperfect speech-recognizer transcriptions or fast typing still match. */
    val normalize: (String) -> String,
)
