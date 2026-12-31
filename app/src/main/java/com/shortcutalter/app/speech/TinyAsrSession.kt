package com.shortcutalter.app.speech

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.shortcutalter.app.wake.WakeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * [SpeechSession] on Telegram's TinyASR: the user's language (Iraqi Arabic by default)
 * recognised inside the phone, with no internet and no Google service. The mic opens first and its sound waits in a queue while
 * the model loads, so the first word isn't lost.
 *
 * [longPauses] is for dictation, as in [SystemSpeechSession]: sentence marks are kept and
 * the take goes on through short pauses. [biasing]: the user's shortcut names.
 */
class TinyAsrSession(
    private val context: Context,
    private val longPauses: Boolean = false,
    private val biasing: List<String> = emptyList(),
    /** The model's language code; null: the user's chosen language. */
    private val code: String? = null,
) : SpeechSession {
    private class Take {
        val sound = Channel<ShortArray>(Channel.UNLIMITED)
        @Volatile var recording = true
        @Volatile var dropped = false
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var take: Take? = null

    override suspend fun start(listener: SpeechSessionListener) {
        release()
        val t = Take()
        take = t
        val mic = withContext(Dispatchers.IO) { openMic() }
        if (mic == null) {
            if (!t.dropped) listener.onError(SpeechErrorKind.AUDIO)
            return
        }
        if (t.dropped) {
            mic.release()
            return
        }
        scope.launch(Dispatchers.IO) { record(mic, t, listener) }
        scope.launch(TinyAsrEngine.thread) {
            val result = runCatching { recognise(t, listener) }
            t.recording = false
            val text = result.getOrNull().orEmpty()
            result.exceptionOrNull()?.let { WakeLog.add("tinyasr: ${it.message}") }
            tell(t, listener) {
                onLevelChanged(0f)
                when {
                    result.isFailure -> onError(SpeechErrorKind.OTHER, "tinyasr")
                    text.isBlank() -> onError(SpeechErrorKind.NO_MATCH)
                    else -> onFinalResults(listOf(text), emptyList())
                }
            }
        }
    }

    /** On the engine's thread, until the take is over; the whole text. */
    private suspend fun recognise(t: Take, listener: SpeechSessionListener): String {
        val native = TinyAsrEngine.begin(context, code ?: TinyAsrModel.codeFor(context, null) ?: error("no model"), biasing)
        try {
            val end = TinyAsrTakeEnd(longPauses)
            var shown = TinyAsrUpdate(false, "", "")
            for (pcm in t.sound) {
                if (t.dropped) return ""
                val u = TinyAsrUpdate.read(TinyAsrNative.push(native, pcm, pcm.size))
                if (u.settled != shown.settled || u.open != shown.open) {
                    shown = u
                    if (!u.isBlank) tell(t, listener) { onPartial(clean(u.settled), clean(u.open)) }
                }
                if (end.isOver(u, pcm.size * 1000L / RATE)) break
            }
            t.recording = false
            if (t.dropped) return ""
            return clean(TinyAsrUpdate.read(TinyAsrNative.finish(native)).settled)
        } finally {
            TinyAsrEngine.end(native)
        }
    }

    private fun clean(text: String) = if (longPauses) text.trim() else TinyAsrText.command(text)

    /** A callback on the main thread, dropped once the session was released. */
    private fun tell(t: Take, listener: SpeechSessionListener, what: SpeechSessionListener.() -> Unit) {
        scope.launch { if (!t.dropped) listener.what() }
    }

    private fun record(mic: AudioRecord, t: Take, listener: SpeechSessionListener) {
        try {
            val buf = ShortArray(RATE / 10)
            while (t.recording) {
                val n = mic.read(buf, 0, buf.size)
                if (n < 0) break
                if (n == 0) continue
                t.sound.trySend(buf.copyOf(n))
                val level = level(buf, n)
                tell(t, listener) { onLevelChanged(level) }
            }
        } finally {
            runCatching { mic.stop() }
            mic.release()
            t.sound.close()
        }
    }

    @SuppressLint("MissingPermission")
    private fun openMic(): AudioRecord? {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val mic = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE))
        }.getOrNull() ?: return null
        val started = mic.state == AudioRecord.STATE_INITIALIZED &&
            runCatching { mic.startRecording() }.isSuccess && mic.recordingState == AudioRecord.RECORDSTATE_RECORDING
        return if (started) mic else null.also { mic.release() }
    }

    /** Stops listening; what was said so far is still recognised and reported. */
    override fun stop() {
        take?.recording = false
    }

    override fun release() {
        take?.let {
            it.dropped = true
            it.recording = false
        }
        take = null
    }

    private companion object {
        const val RATE = 16_000

        /** 0 at about -60 dBFS (a quiet room), 1 at about -15 (speech close to the phone). */
        fun level(pcm: ShortArray, n: Int): Float {
            var sum = 0.0
            for (i in 0 until n) sum += pcm[i].toDouble() * pcm[i]
            val db = 20 * log10(maxOf(sqrt(sum / n), 1.0) / 32768)
            return ((db + 60) / 45).toFloat().coerceIn(0f, 1f)
        }
    }
}
