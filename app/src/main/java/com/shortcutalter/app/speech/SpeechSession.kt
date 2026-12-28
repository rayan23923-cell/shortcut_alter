package com.shortcutalter.app.speech

/** Why a [SpeechSession] stopped without a usable final result — kept as a closed set
 * rather than a raw string so [com.shortcutalter.app.widget.VoiceRunActivity] can keep
 * mapping each case to a localized [com.shortcutalter.app.widget.VoiceMessages] string
 * exactly as it did before this file existed, regardless of which engine produced it. */
enum class SpeechErrorKind { NO_MATCH, NETWORK, AUDIO, PERMISSION, OTHER }

/** Callback shape the Google recognizer ([SystemSpeechSession]) reports through, so
 * [com.shortcutalter.app.widget.VoiceRunActivity] only ever deals with one listener shape
 * whatever the recognizer. */
interface SpeechSessionListener {
    fun onPartialText(text: String)
    fun onFinalText(text: String)

    /** Live text split into the part the recogniser has settled on and the part it may
     * still revise (Google sends the latter separately), for showing words as they are
     * spoken. Defaults to one plain partial. */
    fun onPartial(stable: String, unstable: String) = onPartialText(joinWords(stable, unstable))

    /** Every alternative transcription, best first, with the recogniser's confidence for
     * each when it gives one (-1 otherwise). Defaults to the first one only. */
    fun onFinalResults(alternatives: List<String>, confidences: List<Float>) = onFinalText(alternatives.first())

    /** 0f (silence) to 1f (loud), for the listening-ring animation. Best-effort — an
     * engine with no real level signal may call this once with a fixed "listening" value. */
    fun onLevelChanged(level: Float)
    fun onError(kind: SpeechErrorKind, detail: String? = null)
}

/**
 * One speech-to-text listening session — [SystemSpeechSession], Android's built-in
 * (Google) `SpeechRecognizer`. A fresh instance is created per listening attempt,
 * matching how [com.shortcutalter.app.widget.VoiceRunActivity] already treated
 * `SpeechRecognizer` before this abstraction existed.
 */
interface SpeechSession {
    /** Suspends only long enough to get listening started — results/errors always arrive later via [listener], not
     * as this function's return. */
    suspend fun start(listener: SpeechSessionListener)

    fun stop()

    /** Releases engine resources (native recognizer, loaded model). Always called from
     * `onDestroy()` — safe to call even if [start] was never called or already failed. */
    fun release()
}

internal fun joinWords(a: String, b: String): String = when {
    b.isBlank() -> a
    a.isBlank() -> b
    else -> "${a.trimEnd()} ${b.trimStart()}"
}
