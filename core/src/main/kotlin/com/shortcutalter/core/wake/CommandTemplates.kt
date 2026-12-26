package com.shortcutalter.core.wake

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.min
import kotlin.math.sqrt

/**
 * "أوامري بصوتي": commands the user recorded in their own voice, matched sound against sound
 * (the way old Nokia voice dialling worked), so they run without the internet and without
 * any speech-to-text. Each command is a phrase (what the brain runs, e.g. "شغل الفلاش") and
 * two or more takes, each the whole utterance as speech embeddings (see [SpeechEmbedder]).
 *
 * Matching is dynamic time warping over the embeddings, cost 1 − cosine after taking away
 * the everyday-speech [mean]. Measured on the owner's voice (2026-12-26, quiet room, 7 repeated
 * commands, 29 sentences not recorded): the right command 0.13–0.20, anything else ≥ 0.21
 * (closest pair "طفي الفلاش" / "طفي البلوتوث"), so [ACCEPT] is 0.20. Below that and clearly
 * ahead of the next command it runs; otherwise the sentence goes to Google as before.
 */
class CommandTemplates(val commands: List<Command>, val mean: FloatArray = NameEmbeddings.DEFAULT_MEAN) {
    class Command(val phrase: String, val takes: List<Array<FloatArray>>)

    private val prepared: List<Pair<Command, List<Array<FloatArray>>>> = commands.map { c -> c to c.takes.map { center(it, mean) } }

    data class Match(val phrase: String, val distance: Float, val nextDistance: Float)

    /** The closest recorded command to [frames] (raw embeddings of one utterance), if any. */
    fun closest(frames: Array<FloatArray>): Match? {
        if (frames.isEmpty() || prepared.isEmpty()) return null
        val q = center(frames, mean)
        val ranked = prepared.map { (c, takes) -> c.phrase to takes.minOf { distance(q, it) } }.sortedBy { it.second }
        val next = ranked.drop(1).firstOrNull { it.first != ranked[0].first }?.second ?: 1f
        return Match(ranked[0].first, ranked[0].second, next)
    }

    /** The command to run for [frames], or null when nothing recorded is close enough. */
    fun match(frames: Array<FloatArray>): Match? = closest(frames)?.takeIf { accepts(it) }

    fun with(command: Command) = CommandTemplates(commands.filter { it.phrase != command.phrase } + command, mean)

    fun without(phrase: String) = CommandTemplates(commands.filter { it.phrase != phrase }, mean)

    fun toBytes(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(VERSION)
            for (v in mean) out.writeFloat(v)
            out.writeInt(commands.size)
            for (c in commands) {
                out.writeUTF(c.phrase)
                out.writeInt(c.takes.size)
                for (t in c.takes) {
                    out.writeInt(t.size)
                    for (f in t) for (v in f) out.writeFloat(v)
                }
            }
        }
        return bytes.toByteArray()
    }

    companion object {
        private const val VERSION = 1
        /** Accepting distance (see the class comment for the measurements). */
        const val ACCEPT = 0.20f
        /** The match must also beat the next command by this much. */
        const val MARGIN = 0.02f
        /** Two takes of one command further apart than this: one of them was noise or another sentence. */
        const val TAKES_AGREE = 0.27f
        /** Frames of a recording made with [SpeechEmbedder.CONTEXT_SAMPLES] of silence in front that still see only that silence. */
        const val LEAD_FRAMES = 3

        fun accepts(m: Match): Boolean = m.distance < ACCEPT && m.nextDistance - m.distance >= MARGIN

        /** Normalised DTW distance (path cost / (n + m)) between two centred sequences. */
        fun distance(a: Array<FloatArray>, b: Array<FloatArray>): Float {
            val n = a.size
            val m = b.size
            if (n == 0 || m == 0) return 1f
            val inf = Float.MAX_VALUE / 4
            var prev = FloatArray(m + 1) { inf }.also { it[0] = 0f }
            for (i in 1..n) {
                val cur = FloatArray(m + 1) { inf }
                for (j in 1..m) {
                    var dot = 0f
                    val x = a[i - 1]
                    val y = b[j - 1]
                    for (k in x.indices) dot += x[k] * y[k]
                    cur[j] = (1f - dot) + min(prev[j], min(cur[j - 1], prev[j - 1]))
                }
                prev = cur
            }
            return prev[m] / (n + m)
        }

        fun center(frames: Array<FloatArray>, mean: FloatArray): Array<FloatArray> = Array(frames.size) { k ->
            val v = FloatArray(NameEmbeddings.DIM) { frames[k][it] - mean[it] }
            val norm = sqrt(v.fold(0f) { acc, x -> acc + x * x }).coerceAtLeast(1e-6f)
            for (i in v.indices) v[i] /= norm
            v
        }

        /** Whether the takes of one new command agree with each other (else ask for them again). */
        fun takesAgree(takes: List<Array<FloatArray>>, mean: FloatArray = NameEmbeddings.DEFAULT_MEAN): Boolean {
            val c = takes.map { center(it, mean) }
            for (i in c.indices) for (j in i + 1 until c.size) if (distance(c[i], c[j]) > TAKES_AGREE) return false
            return true
        }

        fun fromBytes(bytes: ByteArray): CommandTemplates? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                require(input.readInt() == VERSION)
                val mean = FloatArray(NameEmbeddings.DIM) { input.readFloat() }
                val commands = List(input.readInt()) {
                    val phrase = input.readUTF()
                    Command(phrase, List(input.readInt()) { Array(input.readInt()) { FloatArray(NameEmbeddings.DIM) { input.readFloat() } } })
                }
                CommandTemplates(commands, mean)
            }
        }.getOrNull()
    }
}
