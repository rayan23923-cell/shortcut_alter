package com.shortcutalter.app.trigger

import android.content.Context
import com.shortcutalter.app.voice.VoiceLanguageRegistry

/**
 * Which registered voice-language/dialect packs (Phase 7 of docs/SMART_AI_PLAN.md — see
 * [VoiceLanguageRegistry]) are actively considered when matching a spoken/typed command.
 * Everything is on by default, the same "nothing that used to work starts disabled" rule
 * every other opt-out toggle in this app follows — a screen to turn a pack off only makes
 * sense once more than one real pack exists to choose between.
 */
class VoiceLanguageStore(context: Context) {
    private val prefs = context.getSharedPreferences("voice_language_packs", Context.MODE_PRIVATE)

    var enabledCodes: Set<String>
        get() = prefs.getStringSet(KEY_ENABLED, null) ?: VoiceLanguageRegistry.allCodes
        set(value) {
            prefs.edit().putStringSet(KEY_ENABLED, value).apply()
        }

    private companion object {
        const val KEY_ENABLED = "enabled_codes"
    }
}
