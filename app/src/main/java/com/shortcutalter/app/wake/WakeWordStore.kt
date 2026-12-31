package com.shortcutalter.app.wake

import android.content.Context
import java.io.File

/**
 * The wake word's settings. Nothing of the user's voice is kept: TinyASR hears the name as a
 * word, so there is nothing to record or learn (the owner's choice, 2026-12-31).
 */
class WakeWordStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("wake_word", Context.MODE_PRIVATE)

    init {
        // Builds before 2026-12-31 kept the user's six takes of the name and «أوامري بصوتي»
        // recordings. Neither is used any more: delete them once, they are the user's voice.
        if (!prefs.getBoolean(VOICE_DELETED, false)) {
            File(app.filesDir, "wake").deleteRecursively()
            File(app.filesDir, "personal_commands.bin").delete()
            File(app.filesDir, "personal_pending.bin").delete()
            app.deleteSharedPreferences("personal_commands")
            prefs.edit().putBoolean(VOICE_DELETED, true).apply()
        }
    }

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) = prefs.edit().putBoolean("enabled", v).apply()

    /** The assistant's name: the word the listener waits for. */
    var assistantName: String
        get() = prefs.getString("name", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_NAME
        set(v) = prefs.edit().putString("name", v.trim()).apply()

    companion object {
        const val DEFAULT_NAME = "ريان"
        private const val VOICE_DELETED = "old_voice_deleted"
    }
}

/** Two seconds of microphone buffer, so sound waits while TinyASR works instead of being dropped. */
internal const val MIC_BUFFER_BYTES = 16_000 * 2 * 2
