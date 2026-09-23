package com.shortcutalter.app.platform.actions

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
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
            "media.speak_text", "Speak Text", ActionCategory.DEVICE,
            "Reads text aloud, optionally in a specific installed voice (see media.list_voices for names) and rate/pitch.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("voice", "Voice Name", default = ""),
                ParamSpec("rate", "Rate", ParamKind.NUMBER, "1.0"),
                ParamSpec("pitch", "Pitch", ParamKind.NUMBER, "1.0"),
            ),
        ),
    ) { input, ctx ->
        val text = input.text("text")
        if (text.isBlank()) throw ShortcutException("No text to speak")
        val tts = ensureEngine()
        val voiceName = input.text("voice")
        if (voiceName.isNotBlank()) {
            val voice = tts.voices?.find { it.name == voiceName }
                ?: throw ShortcutException("No installed voice named \"$voiceName\" — see media.list_voices")
            tts.voice = voice
        }
        tts.setSpeechRate(input.number("rate").toFloat())
        tts.setPitch(input.number("pitch").toFloat())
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

    val listVoices = actionHandler(
        ActionDefinition(
            "media.list_voices", "List Speaker Voices", ActionCategory.DEVICE,
            "Lists the names of every voice installed for text-to-speech, for picking one in media.speak_text's Voice Name field.",
            emptyList(),
        ),
    ) { _, _ ->
        val tts = ensureEngine()
        Value.ListValue(tts.voices.orEmpty().map { Value.Text(it.name) })
    }

    val all = listOf(speak, listVoices)
}
