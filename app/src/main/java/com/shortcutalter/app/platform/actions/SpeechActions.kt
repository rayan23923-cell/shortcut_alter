package com.shortcutalter.app.platform.actions

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Speaks text aloud via the platform's [TextToSpeech] engine — no permission, no
 * extra dependency. Initialization is itself asynchronous, so the engine is
 * created lazily on first use and the whole thing is bridged to one suspend fun.
 */
class SpeechActions(private val context: Context) {
    private var engine: TextToSpeech? = null

    private suspend fun ensureEngine(): TextToSpeech = engine ?: suspendCancellableCoroutine { continuation ->
        lateinit var tts: TextToSpeech
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine = tts
                continuation.resume(tts)
            } else {
                continuation.resumeWithException(ShortcutException("Couldn't start text-to-speech (status $status)"))
            }
        }
    }

    val speak = actionHandler(
        ActionDefinition(
            "media.speak_text", "Speak Text", ActionCategory.DEVICE, "Reads text aloud.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, ctx ->
        val text = input.text("text")
        if (text.isBlank()) throw ShortcutException("No text to speak")
        val tts = ensureEngine()
        val utteranceId = UUID.randomUUID().toString()
        suspendCancellableCoroutine<Unit> { continuation ->
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    if (id == utteranceId) continuation.resume(Unit)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId) continuation.resumeWithException(ShortcutException("Text-to-speech failed"))
                }
            })
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
        ctx.lastResult
    }

    val all = listOf(speak)
}
