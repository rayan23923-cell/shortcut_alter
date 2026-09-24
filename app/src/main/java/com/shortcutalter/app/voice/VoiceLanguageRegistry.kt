package com.shortcutalter.app.voice

import com.shortcutalter.core.voice.VoiceLanguagePack

/**
 * Every registered language/dialect pack (Phase 6 of docs/SMART_AI_PLAN.md) — adding a new
 * one is "implement a [VoiceLanguagePack] + add one line to [packs]", not "hunt down every
 * file that keeps its own word list" the way `QuickRunMatcher`/`AlarmDays`/`LanguageCodes`
 * used to before this registry existed. Phase 7's Iraqi/English-slang packs plug in here.
 */
object VoiceLanguageRegistry {
    val packs: List<VoiceLanguagePack> = listOf(ArabicPack.pack, EnglishPack.pack, IraqiPack.pack, EnglishSlangPack.pack)

    /** Every registered pack's code — the default "everything on" set for
     * [com.shortcutalter.app.trigger.VoiceLanguageStore] and [commandWords]. */
    val allCodes: Set<String> = packs.map { it.code }.toSet()

    /** The union of the *enabled* packs' command words — used by `QuickRunMatcher` to
     * strip a spoken run-command sentence down to just the shortcut name/phrase. Defaults
     * to every pack, so existing callers that don't care about the Phase 7 on/off toggle
     * (and every pre-Phase-7 test) see the same behavior as before this parameter existed. */
    fun commandWords(enabledCodes: Set<String> = allCodes): Set<String> =
        packs.filter { it.code in enabledCodes }.flatMap { it.commandWords }.toSet()

    /** Tries each pack's own [VoiceLanguagePack.normalize] against its own [VoiceLanguagePack.dayNames] —
     * a token only matches under the normalization the pack that owns it actually built its
     * keys with (see `AlarmDays`). */
    fun findDay(token: String): Int? {
        for (pack in packs) {
            pack.dayNames[pack.normalize(token)]?.let { return it }
        }
        return null
    }

    /** [VoiceLanguagePack.languageNames] keys are deliberately unnormalized (see its doc
     * comment), so this only lowercases/trims — the same lookup `LanguageCodes` always did. */
    fun findLanguageCode(text: String): String? {
        val lower = text.trim().lowercase()
        for (pack in packs) {
            pack.languageNames[lower]?.let { return it }
        }
        return null
    }

    /** [ArabicPack]'s fold is applied universally for fuzzy voice-command matching,
     * regardless of which language the alias/query actually is — exactly what the old,
     * single global `QuickRunMatcher.normalizeArabic` did before Phase 6, and still safe
     * for English text (the fold is a no-op there beyond lowercasing/whitespace-stripping). */
    fun normalizeForFuzzyMatch(text: String): String = ArabicPack.pack.normalize(text)
}
