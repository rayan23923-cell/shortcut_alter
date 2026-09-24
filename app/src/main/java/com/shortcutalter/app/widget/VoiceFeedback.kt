package com.shortcutalter.app.widget

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.TtsVoiceGender
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Spoken feedback for a voice command's outcome (see [VoiceRunActivity]) — the Siri-style
 * "here's what happened" a purely visual result can't give if the user has already looked
 * away. A fresh [TextToSpeech] per instance, created once per voice session and torn down
 * with it, rather than a process-wide singleton — this only ever speaks one short sentence
 * per session, so "one engine per utterance" is simpler than managing a shared instance's
 * readiness across unrelated callers.
 */
class VoiceFeedback(private val context: Context) {
    private var tts: TextToSpeech? = null

    /** Speaks [text] in [locale] and suspends until playback finishes, or up to [timeoutMs]
     * in case the engine never calls back — [VoiceRunActivity] waits on this before
     * dismissing itself, so the result isn't spoken into a screen that's already gone.
     * [locale] is per-utterance (see [VoiceMessages.detectLanguage]) rather than a fixed
     * app setting, so a command spoken in Arabic is answered in Arabic and one spoken in
     * English is answered in English, regardless of the device's own configured language. */
    suspend fun speakAndAwait(text: String, locale: Locale = Locale.getDefault(), timeoutMs: Long = 6000) {
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                lateinit var engine: TextToSpeech
                engine = TextToSpeech(context) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        if (continuation.isActive) continuation.resume(Unit)
                        return@TextToSpeech
                    }
                    val store = TtsStore(context)
                    engine.setSpeechRate(store.speechRate)
                    engine.setPitch(store.pitch)
                    // Falls back to whatever the engine already had loaded if this locale's
                    // voice data isn't installed — better a mispronounced-but-audible
                    // fallback voice than silence.
                    engine.setLanguage(locale)
                    applyVoiceGender(engine, store.voiceGender, locale)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            if (continuation.isActive) continuation.resume(Unit)
                        }
                        override fun onError(utteranceId: String?) {
                            if (continuation.isActive) continuation.resume(Unit)
                        }
                    })
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voice_feedback")
                }
                tts = engine
                continuation.invokeOnCancellation { engine.stop() }
            }
        }
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    /** There is no standard cross-engine "gender" field on `Voice` — this is a best-effort
     * heuristic on the voice's own name, which Google's TTS engine (by far the most common
     * on Android) encodes gender into (e.g. "en-us-x-sfg#female_1-local"). Falls back to
     * the engine's default voice on any other engine, or if nothing matches [locale]. */
    private fun applyVoiceGender(engine: TextToSpeech, gender: TtsVoiceGender, locale: Locale) {
        if (gender == TtsVoiceGender.DEFAULT) return
        val keyword = if (gender == TtsVoiceGender.FEMALE) "female" else "male"
        val match = runCatching {
            engine.voices?.firstOrNull { voice ->
                voice.locale.language == locale.language && voice.name.lowercase().contains(keyword)
            }
        }.getOrNull()
        if (match != null) engine.voice = match
    }
}
