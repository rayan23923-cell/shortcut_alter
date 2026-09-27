package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Whether [com.shortcutalter.app.nlu.VoicePipelineLog] persists a record of each spoken/typed
 * command to on-device storage (see its own doc comment for exactly what's kept — text only,
 * never audio, never uploaded). Defaults to `true`, same convention as every other opt-in
 * background-logging toggle in this app (e.g. [EmergencySettingsStore]'s toggles) — the user
 * can turn it off any time from Settings, and [com.shortcutalter.app.nlu.VoicePipelineLog.clearLog]
 * wipes what's already stored.
 */
class VoiceCommandLogStore(context: Context) {
    private val prefs = context.getSharedPreferences("voice_command_log", Context.MODE_PRIVATE)

    var saveLogEnabled: Boolean
        get() = prefs.getBoolean(KEY_SAVE_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SAVE_ENABLED, value).apply()
        }

    private companion object {
        const val KEY_SAVE_ENABLED = "save_enabled"
    }
}
