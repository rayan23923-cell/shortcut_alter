package com.shortcutalter.app.speech

import android.content.Context

/**
 * Which [SpeechEngineKind] (and, for [SpeechEngineKind.VOSK_OFFLINE], which downloaded
 * language) [com.shortcutalter.app.widget.VoiceRunActivity] uses to turn speech into text.
 * Defaults to [SpeechEngineKind.SYSTEM] — the same "nothing that used to work changes
 * unless the user opts in" rule every other engine/behavior toggle in this app follows.
 */
class SpeechEngineStore(context: Context) {
    private val prefs = context.getSharedPreferences("speech_engine", Context.MODE_PRIVATE)

    var engineKind: SpeechEngineKind
        get() = SpeechEngineKind.entries.find { it.id == prefs.getString(KEY_ENGINE, null) }
            ?: SpeechEngineKind.SYSTEM
        set(value) {
            prefs.edit().putString(KEY_ENGINE, value.id).apply()
        }

    /** Which downloaded [VoskModelCatalog] model to use when [engineKind] is
     * [SpeechEngineKind.VOSK_OFFLINE]. Defaults to the device's own language if that
     * language has a catalog entry, else the first (English). */
    var voskLanguageCode: String
        get() = prefs.getString(KEY_VOSK_LANGUAGE, null)
            ?: defaultLanguageCode()
        set(value) {
            prefs.edit().putString(KEY_VOSK_LANGUAGE, value).apply()
        }

    private fun defaultLanguageCode(): String {
        val deviceLanguage = java.util.Locale.getDefault().language
        return VoskModelCatalog.byLanguageCode(deviceLanguage)?.languageCode
            ?: VoskModelCatalog.models.first().languageCode
    }

    private companion object {
        const val KEY_ENGINE = "engine_kind"
        const val KEY_VOSK_LANGUAGE = "vosk_language_code"
    }
}
