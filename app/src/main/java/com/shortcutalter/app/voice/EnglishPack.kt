package com.shortcutalter.app.voice

import com.shortcutalter.core.voice.VoiceLanguagePack
import java.util.Calendar

/**
 * English. Moved verbatim from the old `QuickRunMatcher`/`AlarmDays`/`LanguageCodes` word
 * lists (Phase 6 of docs/SMART_AI_PLAN.md) — no behavior change, just one shared home
 * instead of three.
 */
object EnglishPack {
    val pack: VoiceLanguagePack = VoiceLanguagePack(
        code = "en",
        displayName = "English",
        commandWords = setOf("run", "start", "open", "execute", "launch", "shortcut", "the"),
        dayNames = buildMap {
            fun day(value: Int, vararg names: String) = names.forEach { put(normalize(it), value) }
            day(Calendar.SUNDAY, "sunday", "sun")
            day(Calendar.MONDAY, "monday", "mon")
            day(Calendar.TUESDAY, "tuesday", "tue", "tues")
            day(Calendar.WEDNESDAY, "wednesday", "wed")
            day(Calendar.THURSDAY, "thursday", "thu", "thur", "thurs")
            day(Calendar.FRIDAY, "friday", "fri")
            day(Calendar.SATURDAY, "saturday", "sat")
        },
        languageNames = mapOf(
            "english" to "en",
            "arabic" to "ar",
            "french" to "fr",
            "spanish" to "es",
            "german" to "de",
            "turkish" to "tr",
            "russian" to "ru",
            "chinese" to "zh",
            "japanese" to "ja",
            "korean" to "ko",
            "italian" to "it",
            "portuguese" to "pt",
            "hindi" to "hi",
            "urdu" to "ur",
        ),
        normalize = ::normalize,
    )

    private fun normalize(text: String): String = text.trim().lowercase()
}
