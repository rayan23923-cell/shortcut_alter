package com.shortcutalter.app.speech

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import dev.ffmpegkit.whisper.WhisperModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * [SpeechSession] backed by a local [WhisperModelInfo] — Phase 12 of docs/SMART_AI_PLAN.md,
 * the second offline alternative to [SystemSpeechSession] (alongside [VoskSpeechSession]).
 *
 * Whisper's own API ([Whisper.transcribe]) is file-based, not streaming — it transcribes one
 * finished audio file, unlike Vosk's [org.vosk.android.SpeechService] which hands back partial
 * results as the user speaks. So unlike [VoskSpeechSession], this class owns mic capture
 * itself: record raw PCM via [AudioRecord] into a temporary WAV file, apply a simple
 * amplitude-based "stopped talking" heuristic to decide when the utterance is over, then run
 * that one file through Whisper. No [SpeechSessionListener.onPartialText] calls happen at all
 * for this reason — there is nothing partial to report until transcription (of the whole
 * clip) finishes.
 */
class WhisperSpeechSession(
    private val context: Context,
    private val modelInfo: WhisperModelInfo,
    /** [SpeechEngineStore.whisperLanguage]: "auto", or a code Whisper takes as-is. */
    private val language: String = SpeechEngineStore.WHISPER_LANGUAGE_AUTO,
) : SpeechSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioRecord: AudioRecord? = null
    private var whisperModel: WhisperModel? = null

    @Volatile
    private var stopRequested = false

    override suspend fun start(listener: SpeechSessionListener) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            listener.onError(SpeechErrorKind.PERMISSION)
            return
        }

        val model = try {
            // WhisperModelManager.loadModel is documented "blocking, run on Dispatchers.IO
            // yourself" (the same contract VoskModelManager.loadModel has, which
            // VoskSpeechSession honors) — calling it straight from this suspend fun ran it
            // on the caller's dispatcher, lifecycleScope's Main.immediate. That blocked the
            // main thread for as long as the native model took to load, freezing the
            // listening UI and, on a slow enough device/model, risking an ANR kill mid-load
            // — exactly the "slow, sometimes just exits" symptom this fixes.
            //
            // Deliberately loaded fresh every session, not cached the way VoskModelCache
            // caches Vosk's Model — confirmed live on-device that reusing one WhisperModel
            // across a second Whisper.transcribe() call fails (the first session's
            // transcription succeeds, the second throws), so this native model isn't safe
            // to reuse the way Vosk's is until that's understood, and it's not worth
            // trading a confirmed crash for the extra speed.
            withContext(Dispatchers.IO) { WhisperModelManager.loadModel(context, modelInfo) }
        } catch (e: Exception) {
            listener.onError(SpeechErrorKind.OTHER, e.message)
            return
        }
        whisperModel = model

        val minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufferSize <= 0) {
            listener.onError(SpeechErrorKind.AUDIO, "Unsupported audio configuration")
            return
        }
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 2,
            )
        } catch (e: Exception) {
            listener.onError(SpeechErrorKind.AUDIO, e.message)
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            listener.onError(SpeechErrorKind.AUDIO, "Microphone couldn't be initialized")
            record.release()
            return
        }
        audioRecord = record

        scope.launch {
            try {
                recordAndTranscribe(record, model, listener)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                listener.onError(SpeechErrorKind.OTHER, e.message)
            } finally {
                runCatching { record.stop() }
                record.release()
            }
        }
    }

    /** Records into a temp WAV file until either silence follows detected speech for
     * [SILENCE_TIMEOUT_MS], [MAX_DURATION_MS] total is reached, or [stop]/[release] is called
     * — checked every ~100ms chunk so cancellation is responsive rather than blocking until
     * the max duration. Runs Whisper only once a real recording exists; a clip with no
     * detected speech at all is reported as [SpeechErrorKind.NO_MATCH] without ever invoking
     * Whisper on it. */
    private suspend fun recordAndTranscribe(
        record: AudioRecord,
        model: WhisperModel,
        listener: SpeechSessionListener,
    ) {
        val wavFile = File(context.cacheDir, "whisper_capture_${System.currentTimeMillis()}.wav")
        var hasSpeech = false
        var totalSamplesWritten = 0L
        try {
            RandomAccessFile(wavFile, "rw").use { raf ->
                raf.setLength(0)
                raf.seek(WAV_HEADER_SIZE.toLong()) // filled in with real sizes once recording ends
                record.startRecording()

                val chunkSamples = SAMPLE_RATE / 10 // ~100ms per chunk
                val shortBuffer = ShortArray(chunkSamples)
                val byteBuffer = ByteBuffer.allocate(chunkSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
                var silenceMs = 0L

                while (scope.isActive && !stopRequested) {
                    val read = record.read(shortBuffer, 0, shortBuffer.size)
                    if (read <= 0) continue

                    var sumSquares = 0.0
                    byteBuffer.clear()
                    for (i in 0 until read) {
                        val sample = shortBuffer[i]
                        sumSquares += sample.toDouble() * sample.toDouble()
                        byteBuffer.putShort(sample)
                    }
                    raf.write(byteBuffer.array(), 0, read * 2)
                    totalSamplesWritten += read

                    val rms = sqrt(sumSquares / read)
                    listener.onLevelChanged((rms / LEVEL_NORMALIZER_RMS).toFloat().coerceIn(0f, 1f))

                    val chunkMs = (read * 1000L) / SAMPLE_RATE
                    if (rms > SPEECH_RMS_THRESHOLD) {
                        hasSpeech = true
                        silenceMs = 0
                    } else {
                        silenceMs += chunkMs
                    }
                    val totalMs = (totalSamplesWritten * 1000L) / SAMPLE_RATE
                    if (hasSpeech && silenceMs >= SILENCE_TIMEOUT_MS) break
                    if (totalMs >= MAX_DURATION_MS) break
                }
                runCatching { record.stop() }
                writeWavHeader(raf, totalSamplesWritten * 2, SAMPLE_RATE)
            }

            if (!hasSpeech) {
                // Also covers a stop()/release() that landed before any audio was even
                // captured (e.g. right after start()) — totalSamplesWritten stays 0 and
                // hasSpeech stays false in that case too, so no separate check is needed.
                listener.onError(SpeechErrorKind.NO_MATCH)
                return
            }

            val result = Whisper.transcribe(model, wavFile.absolutePath, WhisperConfig(language = language))
            val text = result.text.trim()
            if (text.isBlank()) listener.onError(SpeechErrorKind.NO_MATCH) else listener.onFinalText(text)
        } finally {
            wavFile.delete()
        }
    }

    /** Canonical 44-byte PCM WAV header, written after recording ends once the real data
     * length is known (started as a zeroed placeholder so the data itself lands at the
     * correct fixed offset from the very first write). */
    private fun writeWavHeader(raf: RandomAccessFile, pcmDataLen: Long, sampleRate: Int) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val header = ByteBuffer.allocate(WAV_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt((36 + pcmDataLen).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // fmt chunk size for PCM
            putShort(1) // AudioFormat = PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataLen.toInt())
        }
        raf.seek(0)
        raf.write(header.array())
    }

    override fun stop() {
        stopRequested = true
    }

    override fun release() {
        stopRequested = true
        scope.cancel()
        runCatching { audioRecord?.stop() }
        audioRecord?.release()
        audioRecord = null
        whisperModel?.let { runCatching { Whisper.releaseModel(it) } }
        whisperModel = null
    }

    private companion object {
        const val SAMPLE_RATE = 16000
        const val WAV_HEADER_SIZE = 44

        // Heuristic thresholds on raw 16-bit PCM RMS, not calibrated against a specific
        // device/mic — good enough to tell "someone is talking" from "background noise/
        // silence" without pulling in a real VAD library for this.
        const val SPEECH_RMS_THRESHOLD = 350.0
        const val LEVEL_NORMALIZER_RMS = 4000.0
        const val SILENCE_TIMEOUT_MS = 1200L
        const val MAX_DURATION_MS = 20_000L
    }
}
