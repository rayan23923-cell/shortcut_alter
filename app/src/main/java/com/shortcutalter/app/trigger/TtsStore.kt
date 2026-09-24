package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Text-to-speech feedback settings (see `com.shortcutalter.app.widget.VoiceFeedback`) — the
 * Siri-style "here's what happened" spoken after a voice command resolves. Kept separate
 * from [VoiceBorderStore] since one is about how the listening indicator *looks* and this
 * is about how the result *sounds*.
 */
class TtsStore(context: Context) {
    private val prefs = context.getSharedPreferences("tts", Context.MODE_PRIVATE)

    var voiceGender: TtsVoiceGender
        get() = TtsVoiceGender.entries.find { it.name == prefs.getString(KEY_GENDER, null) } ?: TtsVoiceGender.DEFAULT
        set(value) {
            prefs.edit().putString(KEY_GENDER, value.name).apply()
        }

    var speechRate: Float
        get() = prefs.getFloat(KEY_RATE, DEFAULT_RATE)
        set(value) {
            prefs.edit().putFloat(KEY_RATE, value).apply()
        }

    var pitch: Float
        get() = prefs.getFloat(KEY_PITCH, DEFAULT_PITCH)
        set(value) {
            prefs.edit().putFloat(KEY_PITCH, value).apply()
        }

    companion object {
        const val MIN_RATE = 0.5f
        const val MAX_RATE = 2f
        const val DEFAULT_RATE = 1f

        const val MIN_PITCH = 0.5f
        const val MAX_PITCH = 2f
        const val DEFAULT_PITCH = 1f

        private const val KEY_GENDER = "voice_gender"
        private const val KEY_RATE = "speech_rate"
        private const val KEY_PITCH = "pitch"
    }
}

enum class TtsVoiceGender(val label: String) {
    DEFAULT("Default"),
    MALE("Male"),
    FEMALE("Female"),
}
