package com.shortcutalter.app.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * [SpeechSession] wrapping Android's built-in [SpeechRecognizer], driven directly (not via
 * the implicit `ACTION_RECOGNIZE_SPEECH` dialog) exactly as
 * [com.shortcutalter.app.widget.VoiceRunActivity] always did before [SpeechSession] existed
 * — this is that same logic, only moved out so [VoskSpeechSession] can sit behind the same
 * interface as an offline alternative.
 *
 * [languageTag] (a BCP-47 tag like "ar-IQ" or "en-US") overrides the device locale when
 * the caller knows which language the user is about to speak — e.g. the "Create with AI"
 * dialog's language toggle. Null keeps the old behavior of listening in the device locale.
 *
 * [longPauses] asks the recognizer to wait longer through silence before ending the take,
 * for dictating a whole request rather than a short command. It's only a hint (many
 * recognizers ignore it), so callers that need listening to continue past pauses must
 * still start a new session when one ends.
 */
class SystemSpeechSession(
    private val context: Context,
    private val languageTag: String? = null,
    private val longPauses: Boolean = false,
) : SpeechSession {
    private var recognizer: SpeechRecognizer? = null

    override suspend fun start(listener: SpeechSessionListener) {
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // SpeechRecognizer's own indicator level, not a calibrated scale — roughly
                // -2 (near-silence) to 10+ (loud) in practice on real devices/mics.
                listener.onLevelChanged((rmsdB / 10f).coerceIn(0f, 1f))
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() = listener.onLevelChanged(0f)

            override fun onError(error: Int) {
                val kind = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechErrorKind.NO_MATCH
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> SpeechErrorKind.NETWORK
                    SpeechRecognizer.ERROR_AUDIO -> SpeechErrorKind.AUDIO
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechErrorKind.PERMISSION
                    else -> SpeechErrorKind.OTHER
                }
                listener.onError(kind)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ?.let { listener.onPartialText(it) }
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) listener.onError(SpeechErrorKind.NO_MATCH) else listener.onFinalText(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag ?: Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                if (longPauses) {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, LONG_PAUSE_MS)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, LONG_PAUSE_MS)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, LONG_PAUSE_MS)
                }
            },
        )
    }

    override fun stop() {
        recognizer?.stopListening()
    }

    override fun release() {
        recognizer?.destroy()
        recognizer = null
    }
}

private const val LONG_PAUSE_MS = 5000L
