package com.shortcutalter.app.voice

import com.shortcutalter.core.voice.VoiceLanguagePack

/**
 * Iraqi Arabic (`ar-IQ`) — Phase 7 of docs/SMART_AI_PLAN.md, the first real dialect pack
 * built on the registry Phase 6 extracted. Only adds colloquial command verbs on top of
 * [ArabicPack]'s day names, language names, and spelling-fold (reused directly via
 * [ArabicPack.pack]'s own `normalize`, not duplicated) — a dialect speaker still says the
 * same day names and the same language names when translating text, just different verbs
 * for "run"/"start"/"send". This starter list is illustrative, meant to grow from real
 * usage rather than be a claim of completeness (see docs/SMART_AI_PLAN.md's own note).
 */
object IraqiPack {
    val pack: VoiceLanguagePack = VoiceLanguagePack(
        code = "ar-IQ",
        displayName = "العراقية",
        commandWords = setOf("سوّي", "سوي", "خل", "دز", "دزّ", "شغّلي", "شغلي"),
        dayNames = emptyMap(),
        languageNames = emptyMap(),
        normalize = ArabicPack.pack.normalize,
    )
}
