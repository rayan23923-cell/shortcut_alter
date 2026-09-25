package com.shortcutalter.app.speech

/** Why a [SpeechSession] stopped without a usable final result — kept as a closed set
 * rather than a raw string so [com.shortcutalter.app.widget.VoiceRunActivity] can keep
 * mapping each case to a localized [com.shortcutalter.app.widget.VoiceMessages] string
 * exactly as it did before this file existed, regardless of which engine produced it. */
enum class SpeechErrorKind { NO_MATCH, NETWORK, AUDIO, PERMISSION, OTHER }

/** Engine-agnostic callback shape both [SpeechEngineKind]s report through, so
 * [com.shortcutalter.app.widget.VoiceRunActivity] only ever deals with one listener shape
 * regardless of which engine is selected in Settings. */
interface SpeechSessionListener {
    fun onPartialText(text: String)
    fun onFinalText(text: String)

    /** 0f (silence) to 1f (loud), for the listening-ring animation. Best-effort — an
     * engine with no real level signal (see [VoskSpeechSession]) may call this once with
     * a fixed "listening" value instead of never calling it at all. */
    fun onLevelChanged(level: Float)
    fun onError(kind: SpeechErrorKind, detail: String? = null)
}

/**
 * One speech-to-text engine's listening session — [SystemSpeechSession] (Android's
 * built-in `SpeechRecognizer`) or [VoskSpeechSession] (local/offline Vosk model), chosen
 * by [SpeechEngineStore.engineKind]. A fresh instance is created per listening attempt,
 * matching how [com.shortcutalter.app.widget.VoiceRunActivity] already treated
 * `SpeechRecognizer` before this abstraction existed.
 */
interface SpeechSession {
    /** Suspends only long enough to get listening started (e.g. while [VoskSpeechSession]
     * loads its model from disk) — results/errors always arrive later via [listener], not
     * as this function's return. */
    suspend fun start(listener: SpeechSessionListener)

    fun stop()

    /** Releases engine resources (native recognizer, loaded model). Always called from
     * `onDestroy()` — safe to call even if [start] was never called or already failed. */
    fun release()
}
