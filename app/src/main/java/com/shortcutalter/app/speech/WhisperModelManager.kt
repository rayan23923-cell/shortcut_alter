package com.shortcutalter.app.speech

import android.content.Context
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperModel
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Downloads and loads the offline [WhisperModelInfo] models Settings lets the user pick
 * between (Phase 12 of docs/SMART_AI_PLAN.md) — the same idea as [VoskModelManager], but
 * simpler: a Whisper model is a single `ggml-*.bin` file, not a `.zip` to extract. Models
 * live under `filesDir/whisper_models/<fileName>` — app-private storage, same `INTERNET`
 * permission this app already declares.
 *
 * Blocking throughout, same convention as [VoskModelManager] — callers run this on
 * `Dispatchers.IO` themselves.
 */
object WhisperModelManager {
    class WhisperModelException(message: String) : Exception(message)

    private fun modelsRoot(context: Context) = File(context.filesDir, "whisper_models")

    private fun modelFile(context: Context, model: WhisperModelInfo) = File(modelsRoot(context), model.fileName)

    fun isDownloaded(context: Context, model: WhisperModelInfo): Boolean {
        val file = modelFile(context, model)
        return file.isFile && file.length() > 0
    }

    /** Loads an already-downloaded model. Throws [WhisperModelException] if [isDownloaded]
     * would return false — callers must check/download first. The whisper-android AAR ships
     * arm64-v8a native code only, so [android.os.Build.SUPPORTED_ABIS] without that ABI (or
     * any other native-load failure) also surfaces here as a [WhisperModelException] rather
     * than an uncaught [UnsatisfiedLinkError] crashing the app. */
    suspend fun loadModel(context: Context, model: WhisperModelInfo): WhisperModel {
        if (!isDownloaded(context, model)) {
            throw WhisperModelException("Model ${model.displayName} isn't downloaded yet")
        }
        return try {
            Whisper.loadModel(context, modelFile(context, model).absolutePath)
        } catch (e: UnsatisfiedLinkError) {
            throw WhisperModelException("This device isn't supported by the offline Whisper engine (${e.message})")
        } catch (e: Exception) {
            throw WhisperModelException("Couldn't load ${model.displayName}: ${e.message}")
        }
    }

    fun delete(context: Context, model: WhisperModelInfo) {
        modelFile(context, model).delete()
    }

    /**
     * Downloads [model]'s `.bin` file directly into place (reporting 0f..1f progress via
     * [onProgress] as bytes arrive) via a temp file, so a failed/cancelled download never
     * leaves [isDownloaded] wrongly reporting true from a partial file.
     */
    fun download(context: Context, model: WhisperModelInfo, onProgress: (Float) -> Unit) {
        modelsRoot(context).mkdirs()
        val dest = modelFile(context, model)
        val tempFile = File(modelsRoot(context), "${model.fileName}.download")
        try {
            downloadTo(model.downloadUrl, tempFile, onProgress)
            dest.delete()
            if (!tempFile.renameTo(dest)) {
                throw WhisperModelException("Couldn't save the downloaded ${model.displayName} model")
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun downloadTo(url: String, dest: File, onProgress: (Float) -> Unit) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 30_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            val ok = connection.responseCode in 200..299
            if (!ok) {
                throw WhisperModelException("Model download failed (HTTP ${connection.responseCode})")
            }
            val total = connection.contentLengthLong
            var readSoFar = 0L
            connection.inputStream.use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readSoFar += read
                        if (total > 0) onProgress((readSoFar.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } catch (e: UnknownHostException) {
            throw WhisperModelException("No internet connection")
        } catch (e: SocketTimeoutException) {
            throw WhisperModelException("Model download timed out")
        } catch (e: IOException) {
            throw WhisperModelException("Couldn't download the model: ${e.message}")
        } finally {
            connection.disconnect()
        }
    }
}
