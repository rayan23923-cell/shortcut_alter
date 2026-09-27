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

    /** Which [VoskModelCatalog] model ([VoskModelInfo.id], not just a language — Arabic has
     * more than one) to use when [engineKind] is [SpeechEngineKind.VOSK_OFFLINE]. Defaults to
     * the device's own language's first catalog entry if one exists, else English. */
    var voskModelId: String
        get() = prefs.getString(KEY_VOSK_MODEL_ID, null)
            ?: defaultModelId()
        set(value) {
            prefs.edit().putString(KEY_VOSK_MODEL_ID, value).apply()
        }

    private fun defaultModelId(): String {
        val deviceLanguage = java.util.Locale.getDefault().language
        return VoskModelCatalog.defaultForLanguageCode(deviceLanguage)?.id
            ?: VoskModelCatalog.models.first().id
    }

    /** Which [WhisperModelCatalog] model ([WhisperModelInfo.id]) to use when [engineKind] is
     * [SpeechEngineKind.WHISPER_OFFLINE]. Unlike [voskModelId] this has no language to key a
     * default off of — Whisper's models are multilingual — so it just defaults to the
     * smallest/fastest one. */
    var whisperModelId: String
        get() = prefs.getString(KEY_WHISPER_MODEL_ID, null) ?: WhisperModelCatalog.models.first().id
        set(value) {
            prefs.edit().putString(KEY_WHISPER_MODEL_ID, value).apply()
        }

    /** Language code handed to Whisper for [SpeechEngineKind.WHISPER_OFFLINE] — one of
     * [WHISPER_LANGUAGES]. "auto" (the default, and the only behavior before this setting
     * existed) lets Whisper guess from the clip itself, which is least reliable on exactly the
     * short 1–3 second commands this app records; pinning "ar" or "en" skips that guess. */
    var whisperLanguage: String
        get() = prefs.getString(KEY_WHISPER_LANGUAGE, null)?.takeIf { it in WHISPER_LANGUAGES }
            ?: WHISPER_LANGUAGE_AUTO
        set(value) {
            prefs.edit().putString(KEY_WHISPER_LANGUAGE, value).apply()
        }

    companion object {
        const val WHISPER_LANGUAGE_AUTO = "auto"
        val WHISPER_LANGUAGES = listOf(WHISPER_LANGUAGE_AUTO, "ar", "en")

        private const val KEY_ENGINE = "engine_kind"
        private const val KEY_VOSK_MODEL_ID = "vosk_model_id"
        private const val KEY_WHISPER_MODEL_ID = "whisper_model_id"
        private const val KEY_WHISPER_LANGUAGE = "whisper_language"
    }
}
