package com.shortcutalter.app.wake

import android.content.Context
import com.shortcutalter.core.wake.NameEmbeddings
import com.shortcutalter.core.wake.SpeechEmbedder
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Google's pre-trained `speech_embedding` network (Apache-2.0, via openWakeWord's TFLite
 * port; assets/wake, licence in docs/licenses) run on the phone with LiteRT: PCM → mel
 * spectrogram → one 96-value embedding per 80 ms. Nothing leaves the phone. One instance per
 * thread (the interpreters are not thread-safe).
 */
class TfliteSpeechEmbedder private constructor(private val mel: Interpreter, private val embedding: Interpreter) : SpeechEmbedder {
    private var melInputSize = -1
    private var embeddingBatch = -1

    override fun embed(pcm: ShortArray): Array<FloatArray> {
        if (pcm.size < MIN_SAMPLES) return emptyArray()
        // 1. Mel spectrogram (32 bands, 10 ms frames), scaled the way the embedding network expects.
        if (melInputSize != pcm.size) {
            mel.resizeInput(0, intArrayOf(1, pcm.size))
            mel.allocateTensors()
            melInputSize = pcm.size
        }
        val input = Array(1) { FloatArray(pcm.size) { pcm[it].toFloat() } }
        val melShape = mel.getOutputTensor(0).shape() // [1, 1, frames, 32]
        val frames = melShape[2]
        val melOut = Array(1) { Array(1) { Array(frames) { FloatArray(MEL_BANDS) } } }
        mel.run(input, melOut)
        val spec = melOut[0][0]
        for (f in spec) for (i in f.indices) f[i] = f[i] / 10f + 2f
        // 2. One embedding per 76-frame window, every 8 frames.
        val windows = if (frames < WINDOW) 0 else (frames - WINDOW) / STEP + 1
        if (windows == 0) return emptyArray()
        if (embeddingBatch != windows) {
            embedding.resizeInput(0, intArrayOf(windows, WINDOW, MEL_BANDS, 1))
            embedding.allocateTensors()
            embeddingBatch = windows
        }
        val batch = Array(windows) { w -> Array(WINDOW) { t -> Array(MEL_BANDS) { b -> FloatArray(1) { spec[w * STEP + t][b] } } } }
        val out = Array(windows) { Array(1) { Array(1) { FloatArray(NameEmbeddings.DIM) } } }
        embedding.run(batch, out)
        return Array(windows) { out[it][0][0] }
    }

    fun close() {
        mel.close()
        embedding.close()
    }

    companion object {
        private const val MEL_BANDS = 32
        private const val WINDOW = 76
        private const val STEP = 8
        private const val MIN_SAMPLES = 400 + 160 * WINDOW

        /** Null when the network can't be loaded on this phone (the spectral matcher is used then). */
        fun create(context: Context): TfliteSpeechEmbedder? = runCatching {
            fun load(name: String): ByteBuffer {
                val bytes = context.assets.open("wake/$name").use { it.readBytes() }
                return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.rewind() }
            }
            val options = Interpreter.Options().setNumThreads(1)
            TfliteSpeechEmbedder(Interpreter(load("melspectrogram.tflite"), options), Interpreter(load("embedding_model.tflite"), options))
        }.getOrNull()
    }
}

/**
 * The user's takes (trimmed to the speech) as name embeddings: each take gets the room-like
 * quiet before and after it that the live detector also sees, then the windows that end on it.
 */
fun SpeechEmbedder.takeWindows(take: ShortArray): Array<FloatArray> {
    val before = SpeechEmbedder.CONTEXT_SAMPLES
    val after = 4_000
    val rnd = java.util.Random(7)
    val pcm = ShortArray(before + take.size + after) { i ->
        if (i in before until before + take.size) take[i - before] else (rnd.nextGaussian() * 30).toInt().toShort()
    }
    return NameEmbeddings.around(embed(pcm), before + take.size)
}

/** Builds the neural matcher from the user's takes. Null if the network isn't available. */
fun enrollNames(context: Context, takes: List<ShortArray>): NameEmbeddings.Companion.Enrollment? {
    val e = TfliteSpeechEmbedder.create(context) ?: return null
    return try {
        NameEmbeddings.enroll(takes.map { e.takeWindows(it) })
    } finally {
        e.close()
    }
}
