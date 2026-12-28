package com.shortcutalter.app.speech

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.SpeechRecognition
import com.google.mlkit.genai.speechrecognition.SpeechRecognizer
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerResponse
import com.google.mlkit.genai.speechrecognition.speechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.speechRecognizerRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Google's on-device speech recognition through ML Kit GenAI (Gemini Nano): Arabic
 * without internet on the phones Google supports (Pixel 10+, recent flagships). Used only
 * when there is no connection, since online Google is more accurate in dialect. Phones
 * without Gemini Nano report UNAVAILABLE and never reach this session.
 *
 * The stream doesn't end by itself, so the take is closed after [SILENCE_MS] without new
 * words (or [MAX_SILENT_START_MS] if nothing at all was said).
 */
class MlKitSpeechSession(private val context: Context) : SpeechSession {
    private var client: SpeechRecognizer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watchdog: Job? = null
    @Volatile private var done = false

    override suspend fun start(listener: SpeechSessionListener) {
        val c = MlKitSpeech.client()
        client = c
        var settled = ""
        var lastWordAt = System.currentTimeMillis()
        val startedAt = lastWordAt

        fun finish() {
            if (done) return
            done = true
            if (settled.isBlank()) listener.onError(SpeechErrorKind.NO_MATCH) else listener.onFinalResults(listOf(settled.trim()), emptyList())
            scope.launch { runCatching { c.stopRecognition() } }
        }

        scope.launch {
            runCatching {
                c.startRecognition(speechRecognizerRequest { audioSource = AudioSource.fromMic() }).collect { r ->
                    when (r) {
                        is SpeechRecognizerResponse.PartialTextResponse -> {
                            lastWordAt = System.currentTimeMillis()
                            listener.onPartial(settled, r.text)
                        }
                        is SpeechRecognizerResponse.FinalTextResponse -> {
                            lastWordAt = System.currentTimeMillis()
                            settled = joinWords(settled, r.text)
                            listener.onPartial(settled, "")
                        }
                        is SpeechRecognizerResponse.AudioLevelResponse -> listener.onLevelChanged((r.audioLevel / 100f).coerceIn(0f, 1f))
                        is SpeechRecognizerResponse.ErrorResponse -> if (!done) {
                            done = true
                            listener.onError(SpeechErrorKind.OTHER, r.e.message)
                        }
                        is SpeechRecognizerResponse.CompletedResponse -> finish()
                        else -> Unit
                    }
                }
            }.onFailure { if (!done) { done = true; listener.onError(SpeechErrorKind.OTHER, it.message) } }
        }
        watchdog = scope.launch {
            while (!done) {
                delay(200)
                val now = System.currentTimeMillis()
                if (settled.isNotBlank() && now - lastWordAt > SILENCE_MS) finish()
                if (settled.isBlank() && now - startedAt > MAX_SILENT_START_MS) finish()
            }
        }
    }

    override fun stop() {
        val c = client ?: return
        scope.launch { runCatching { c.stopRecognition() } }
    }

    override fun release() {
        done = true
        watchdog?.cancel()
        runCatching { client?.close() }
        client = null
        scope.cancel()
    }

    private companion object {
        const val SILENCE_MS = 1300L
        const val MAX_SILENT_START_MS = 8000L
    }
}

/** Availability and download of Google's on-device Arabic model (ML Kit GenAI). */
object MlKitSpeech {
    val LOCALE: Locale = Locale.forLanguageTag("ar-SA")

    fun client(): SpeechRecognizer = SpeechRecognition.getClient(
        speechRecognizerOptions {
            locale = LOCALE
            preferredMode = SpeechRecognizerOptions.Mode.MODE_ADVANCED
        },
    )

    /** One of [FeatureStatus]'s values, UNAVAILABLE on any failure (old phones, no Play services). */
    suspend fun status(): Int = runCatching {
        client().use { it.checkStatus() }
    }.getOrDefault(FeatureStatus.UNAVAILABLE)

    /** Downloads the model; true once complete. */
    suspend fun download(onProgress: (Long) -> Unit = {}): Boolean = runCatching {
        var ok = false
        client().use { c ->
            c.download().collect { s ->
                when (s) {
                    is DownloadStatus.DownloadProgress -> onProgress(s.totalBytesDownloaded)
                    is DownloadStatus.DownloadCompleted -> ok = true
                    is DownloadStatus.DownloadFailed -> ok = false
                    else -> Unit
                }
            }
        }
        ok
    }.getOrDefault(false)

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
