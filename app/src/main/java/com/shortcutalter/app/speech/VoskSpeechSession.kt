package com.shortcutalter.app.speech

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService

/**
 * [SpeechSession] backed by a local [VoskModelInfo] — Phase 10 of docs/SMART_AI_PLAN.md,
 * the offline alternative to [SystemSpeechSession]. Obtains the model through
 * [VoskModelCache] (reused across sessions rather than reloaded from disk every time — see
 * its doc comment) off the calling coroutine's dispatcher, then hands mic capture and
 * recognition to Vosk's own [SpeechService] — this app never touches
 * [android.media.AudioRecord] directly, [SpeechService] owns that internally.
 */
class VoskSpeechSession(
    private val context: Context,
    private val modelInfo: VoskModelInfo,
) : SpeechSession {
    private var voskModel: Model? = null
    private var speechService: SpeechService? = null

    override suspend fun start(listener: SpeechSessionListener) {
        val loaded = try {
            withContext(Dispatchers.IO) { VoskModelCache.obtain(context, modelInfo) }
        } catch (e: Exception) {
            listener.onError(SpeechErrorKind.OTHER, e.message)
            return
        }
        voskModel = loaded

        val service = try {
            SpeechService(Recognizer(loaded, SAMPLE_RATE), SAMPLE_RATE)
        } catch (e: Exception) {
            // Recognizer/SpeechService construction can throw (e.g. SpeechService opens
            // the mic itself and can fail with an IOException) — caught here rather than
            // left to crash the app, same as the model-load failure just above.
            listener.onError(SpeechErrorKind.AUDIO, e.message)
            return
        }
        speechService = service

        // Vosk's SpeechService exposes no RMS/level callback the way SpeechRecognizer
        // does — a single fixed "listening" level is the most honest signal available,
        // rather than faking a waveform with no real audio data behind it.
        listener.onLevelChanged(LISTENING_LEVEL)

        service.startListening(object : org.vosk.android.RecognitionListener {
            override fun onPartialResult(hypothesis: String?) {
                jsonField(hypothesis, "partial")?.takeIf { it.isNotBlank() }?.let(listener::onPartialText)
            }

            override fun onResult(hypothesis: String?) {
                // SpeechService calls onResult() at every pause its own voice-activity
                // detector notices, not only once at the very end the way Android's own
                // SpeechRecognizer does. A pause with nothing recognized yet (silence
                // before the user starts talking) must NOT end the session — only a
                // pause that actually produced text counts as "done", same effective
                // behavior as the system engine's single end-of-speech result.
                jsonField(hypothesis, "text")?.takeIf { it.isNotBlank() }?.let(listener::onFinalText)
            }

            override fun onFinalResult(hypothesis: String?) {}

            override fun onError(exception: Exception?) {
                listener.onError(SpeechErrorKind.AUDIO, exception?.message)
            }

            override fun onTimeout() {
                listener.onError(SpeechErrorKind.NO_MATCH)
            }
        })
    }

    override fun stop() {
        speechService?.stop()
    }

    override fun release() {
        speechService?.shutdown()
        speechService = null
        // The Model itself is owned by VoskModelCache now, not this session — closing it
        // here would break whatever session starts next and expects to reuse it.
        voskModel = null
    }

    /** Vosk's callbacks hand back a JSON string (`{"text": "..."}` / `{"partial": "..."}`),
     * not raw text — malformed/empty JSON (never observed, but the input is a native
     * library's output, not fully under this app's control) is treated as "nothing heard"
     * rather than crashing the listening session. */
    private fun jsonField(json: String?, field: String): String? {
        if (json.isNullOrBlank()) return null
        return try {
            Json.parseToJsonElement(json).jsonObject[field]?.jsonPrimitive?.content
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val SAMPLE_RATE = 16000.0f
        const val LISTENING_LEVEL = 0.4f
    }
}
