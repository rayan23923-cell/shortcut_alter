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

    private companion object {
        const val KEY_ENGINE = "engine_kind"
        const val KEY_VOSK_MODEL_ID = "vosk_model_id"
        const val KEY_WHISPER_MODEL_ID = "whisper_model_id"
    }
}
