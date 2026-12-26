package com.shortcutalter.core.wake

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Turns 16 kHz mono PCM into speech embeddings: one 96-value vector per 80 ms, each
 * describing the 775 ms of sound that ends there. The app's implementation runs Google's
 * pre-trained `speech_embedding` network on the phone (see app/wake/SpeechEmbedder); tests
 * use recorded vectors. Window i ends at sample [windowEnd] (i).
 */
interface SpeechEmbedder {
    fun embed(pcm: ShortArray): Array<FloatArray>

    companion object {
        /** The last sample covered by embedding window [i] (mel frames of 10 ms, 25 ms wide, 76 per window, step 8). */
        fun windowEnd(i: Int): Int = 160 * (8 * i + 75) + 480

        /** Sound needed before a word so its windows see all of it. */
        const val CONTEXT_SAMPLES = 12_000
    }
}

/**
 * The name, learned as speech embeddings: a trained neural "ear" (Google's speech_embedding,
 * trained on a very large amount of speech) describes each sound, and the user's own takes
 * say what the name sounds like in their voice. Much steadier than comparing raw spectra
 * ([WakeWordModel]): the same name in another room, mood or speed stays close, other words
 * (even similar ones) stay far.
 *
 * Every vector is compared after taking away [mean], the average of everyday sound heard
 * around the phone (refined on the phone as it listens), so what all speech shares doesn't
 * count, only what makes the name the name. See docs/VOICE_BRAIN.md ("Wake word").
 */
class NameEmbeddings(
    /** The user's takes: per take, the embeddings of the windows that end on the name. */
    val templates: List<Array<FloatArray>>,
    val mean: FloatArray = DEFAULT_MEAN,
    /** Real calls heard since (the user then spoke to the assistant). Newest last. */
    val learned: List<Array<FloatArray>> = emptyList(),
    /** Sounds that woke it by mistake (the user said nothing after). Newest last. */
    val negatives: List<Array<FloatArray>> = emptyList(),
) {
    private val positives = (templates + learned).map(::center)
    private val wrong = negatives.map(::center)

    private fun center(frames: Array<FloatArray>): Array<FloatArray> = Array(frames.size) { k ->
        val v = FloatArray(DIM) { frames[k][it] - mean[it] }
        val n = sqrt(v.fold(0f) { a, x -> a + x * x }).coerceAtLeast(1e-6f)
        for (i in v.indices) v[i] /= n
        v
    }

    private fun bestPair(a: Array<FloatArray>, b: Array<FloatArray>): Float {
        var best = -1f
        for (x in a) for (y in b) {
            var d = 0f
            for (i in 0 until DIM) d += x[i] * y[i]
            if (d > best) best = d
        }
        return best
    }

    /** -1..1, how much [frames] sounds like the name (the two closest takes, averaged). */
    fun score(frames: Array<FloatArray>): Float {
        if (frames.isEmpty() || positives.isEmpty()) return -1f
        val q = center(frames)
        val s = positives.map { bestPair(q, it) }.sortedDescending()
        return if (s.size >= 2) (s[0] + s[1]) / 2 else s[0]
    }

    /** How much [frames] sounds like the closest sound that woke it by mistake (-1 when none). */
    fun mistake(frames: Array<FloatArray>): Float {
        if (frames.isEmpty() || wrong.isEmpty()) return -1f
        val q = center(frames)
        return wrong.maxOf { bestPair(q, it) }
    }

    data class Check(val score: Float, val mistake: Float)

    fun check(frames: Array<FloatArray>) = Check(score(frames), mistake(frames))

    /** Like the name, and more like the name than like any known mistake. */
    fun accepts(c: Check, sensitivity: Float): Boolean =
        c.score >= threshold(sensitivity) && c.mistake < c.score - MISTAKE_MARGIN

    fun withConfirmed(frames: Array<FloatArray>) =
        NameEmbeddings(templates, mean, (learned + listOf(frames)).takeLast(MAX_LEARNED), negatives)

    fun withRejected(frames: Array<FloatArray>) =
        NameEmbeddings(templates, mean, learned, (negatives + listOf(frames)).takeLast(MAX_NEGATIVES))

    /** Moves [mean] a little towards everyday sound just heard ([frames] were not the name). */
    fun withBackground(frames: Array<FloatArray>): NameEmbeddings {
        if (frames.isEmpty()) return this
        val m = mean.copyOf()
        for (f in frames) for (i in 0 until DIM) m[i] += BACKGROUND_RATE / frames.size * (f[i] - m[i])
        return NameEmbeddings(templates, m, learned, negatives)
    }

    fun toBytes(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun write(list: List<Array<FloatArray>>) {
                out.writeInt(list.size)
                for (t in list) {
                    out.writeInt(t.size)
                    for (f in t) for (v in f) out.writeFloat(v)
                }
            }
            out.writeInt(VERSION)
            for (v in mean) out.writeFloat(v)
            write(templates)
            write(learned)
            write(negatives)
        }
        return bytes.toByteArray()
    }

    companion object {
        const val DIM = 96
        private const val VERSION = 1
        const val MAX_LEARNED = 8
        const val MAX_NEGATIVES = 16
        private const val MISTAKE_MARGIN = 0.03f
        private const val BACKGROUND_RATE = 0.02f

        /**
         * Accepting score for a 0..1 sensitivity (0.5 default). Measured on recorded speech:
         * the user's own name ≈ 0.94, the name in other voices 0.6–0.9, other words ≈ 0.1
         * (the closest look-alikes ≈ 0.65). On the owner's phone (Tecno, 2026-12-26) the
         * name itself scored 0.70-0.85 (no learning) and other sound mostly under 0.62; far-off
         * voices are refused by loudness instead, so the default sits at 0.71.
         */
        fun threshold(sensitivity: Float): Float = 0.77f - 0.12f * sensitivity.coerceIn(0f, 1f)

        /** Above this the wake was a clear match of the name. */
        fun strong(sensitivity: Float): Float = threshold(sensitivity) + 0.12f

        /**
         * The windows that end on a word that ends at sample [speechEnd] of the embedded PCM
         * (from just before its end to a little after, so a slightly early or late cut still
         * covers the whole name).
         */
        fun around(frames: Array<FloatArray>, speechEnd: Int): Array<FloatArray> {
            val (from, to) = aroundRange(speechEnd)
            return between(frames, from, to)
        }

        /** The window ends [around] keeps for a word ending at [speechEnd]. */
        fun aroundRange(speechEnd: Int): Pair<Int, Int> = (speechEnd - 1_900) to (speechEnd + 4_000)

        /** The windows that end between samples [from] and [to]. */
        fun between(frames: Array<FloatArray>, from: Int, to: Int): Array<FloatArray> {
            val picked = frames.indices.filter { SpeechEmbedder.windowEnd(it) in from..to }
            return if (picked.isEmpty()) frames.takeLast(2).toTypedArray() else Array(picked.size) { frames[picked[it]] }
        }

        sealed interface Enrollment {
            data class Ready(val model: NameEmbeddings) : Enrollment
            /** Take [index] (0-based) doesn't sound like the others: say it again. */
            data class Redo(val index: Int) : Enrollment
        }

        /** [takes]: per take, its windows around the name (see [around]). */
        fun enroll(takes: List<Array<FloatArray>>, mean: FloatArray = DEFAULT_MEAN): Enrollment {
            if (takes.size < 2) return Enrollment.Redo(takes.size)
            val probe = NameEmbeddings(takes, mean)
            // Each take against the others: one that matches none of them was noise or another word.
            val agree = takes.indices.map { i ->
                NameEmbeddings(takes.filterIndexed { j, _ -> j != i }, mean).score(takes[i])
            }
            val worst = agree.indices.minBy { agree[it] }
            if (agree[worst] < ENROLL_AGREE) return Enrollment.Redo(worst)
            return Enrollment.Ready(probe)
        }

        private const val ENROLL_AGREE = 0.55f

        fun fromBytes(bytes: ByteArray): NameEmbeddings? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                require(input.readInt() == VERSION)
                val mean = FloatArray(DIM) { input.readFloat() }
                fun read(): List<Array<FloatArray>> = List(input.readInt()) {
                    Array(input.readInt()) { FloatArray(DIM) { input.readFloat() } }
                }
                NameEmbeddings(read(), mean, read(), read())
            }
        }.getOrNull()

        /** Average embedding of everyday speech and room sound, the starting [mean] before the phone has heard its own. */
        val DEFAULT_MEAN: FloatArray = DefaultSpeechMean.VALUES

    }
}
