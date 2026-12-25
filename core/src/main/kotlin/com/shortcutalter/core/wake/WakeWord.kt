package com.shortcutalter.core.wake

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A personal wake word ("ريان"), learned from a few recordings of the user saying it, the
 * way Siri asks you to say "Hey Siri" a few times. Matching is dynamic time warping over
 * MFCC frames, so it needs no trained model, no network and no third-party library, and
 * works for any name in any language or dialect. See docs/VOICE_BRAIN.md ("Wake word").
 */
class WakeWordModel(
    val templates: List<Array<FloatArray>>,
    /** Typical distance between the user's own recordings; scores are relative to it. */
    val spread: Float,
) {
    /** How far [features] is from the wake word, relative to [spread] (≈1 = like the recordings). */
    fun score(features: Array<FloatArray>): Float {
        if (features.isEmpty() || templates.isEmpty() || spread <= 0f) return Float.MAX_VALUE
        // Average of the two closest recordings: steadier than the single best.
        val d = templates.map { Dtw.openEnd(features, it) }.sorted()
        val best = if (d.size >= 2) (d[0] + d[1]) / 2 else d[0]
        return best / spread
    }

    fun matches(features: Array<FloatArray>, sensitivity: Float): Boolean = score(features) <= thresholdFor(sensitivity)

    val maxFrames: Int get() = templates.maxOf { it.size }
    val minFrames: Int get() = templates.minOf { it.size }

    fun toBytes(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(VERSION)
            out.writeFloat(spread)
            out.writeInt(templates.size)
            for (t in templates) {
                out.writeInt(t.size)
                out.writeInt(t.firstOrNull()?.size ?: 0)
                for (f in t) for (v in f) out.writeFloat(v)
            }
        }
        return bytes.toByteArray()
    }

    companion object {
        private const val VERSION = 1

        /** Accepting score for a 0..1 sensitivity (0.5 default): higher wakes more easily. */
        fun thresholdFor(sensitivity: Float): Float = 1.8f + 1.4f * sensitivity.coerceIn(0f, 1f)

        fun fromBytes(bytes: ByteArray): WakeWordModel? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                require(input.readInt() == VERSION)
                val spread = input.readFloat()
                val n = input.readInt()
                val templates = List(n) {
                    val frames = input.readInt()
                    val dim = input.readInt()
                    Array(frames) { FloatArray(dim) { input.readFloat() } }
                }
                WakeWordModel(templates, spread)
            }
        }.getOrNull()

        sealed interface Enrollment {
            data class Ready(val model: WakeWordModel) : Enrollment
            /** Recording [index] (0-based) doesn't sound like the others: say it again. */
            data class Redo(val index: Int) : Enrollment
            /** Too short or too long to be one word or name. */
            data class BadLength(val index: Int) : Enrollment
        }

        /** Builds a model from 3+ recordings (16 kHz PCM, already trimmed to the speech). */
        fun enroll(recordings: List<ShortArray>, mfcc: Mfcc = Mfcc()): Enrollment {
            val feats = recordings.map { WakeWordDetector.trimSilence(mfcc.features(it)) }
            feats.forEachIndexed { i, f -> if (f.size !in MIN_FRAMES..MAX_FRAMES) return Enrollment.BadLength(i) }
            if (feats.size < 2) return Enrollment.Redo(feats.size)
            val dist = Array(feats.size) { FloatArray(feats.size) }
            for (i in feats.indices) for (j in i + 1 until feats.size) {
                val d = Dtw.full(feats[i], feats[j])
                dist[i][j] = d
                dist[j][i] = d
            }
            val meanTo = feats.indices.map { i -> feats.indices.filter { it != i }.map { dist[i][it] }.average().toFloat() }
            val median = meanTo.sorted()[meanTo.size / 2]
            val worst = meanTo.indices.maxBy { meanTo[it] }
            if (feats.size >= 3 && meanTo[worst] > median * OUTLIER) return Enrollment.Redo(worst)
            val pairs = feats.indices.flatMap { i -> (i + 1 until feats.size).map { dist[i][it] } }
            return Enrollment.Ready(WakeWordModel(feats, max(pairs.average().toFloat(), 1e-3f)))
        }

        /** 0.25 s .. 1.6 s. */
        const val MIN_FRAMES = 23
        const val MAX_FRAMES = 160
        private const val OUTLIER = 1.6f
    }
}

/** Dynamic time warping between MFCC sequences, normalised by path length. */
object Dtw {
    /** Both sequences matched start to end. */
    fun full(a: Array<FloatArray>, b: Array<FloatArray>): Float {
        val d = matrix(a, b, a.size)
        return d[a.size - 1][b.size - 1] / (a.size + b.size)
    }

    /**
     * The start of [query] against the whole [template]: the wake word may be followed by more
     * speech ("ريان شغل الفلاش"), so the match may end anywhere from 0.6x to 1.6x the template.
     */
    fun openEnd(query: Array<FloatArray>, template: Array<FloatArray>): Float {
        val t = template.size
        val lo = (t * 0.6).toInt().coerceAtLeast(1)
        val hi = min(query.size, (t * 1.6).toInt())
        if (hi < lo) return Float.MAX_VALUE
        val d = matrix(query, template, hi)
        var best = Float.MAX_VALUE
        for (i in lo - 1 until hi) best = min(best, d[i][t - 1] / (i + 1 + t))
        return best
    }

    private fun matrix(a: Array<FloatArray>, b: Array<FloatArray>, rows: Int): Array<FloatArray> {
        val inf = Float.MAX_VALUE / 4
        val d = Array(rows) { FloatArray(b.size) { inf } }
        // A band keeps paths plausible (no stretching one sound over the whole word).
        val band = max(8, (max(rows, b.size) * 0.4).toInt())
        for (i in 0 until rows) {
            val center = i.toLong() * b.size / max(1, rows)
            val from = max(0, (center - band).toInt())
            val to = min(b.size - 1, (center + band).toInt())
            for (j in from..to) {
                val cost = Mfcc.distance(a[i], b[j])
                val prev = when {
                    i == 0 && j == 0 -> 0f
                    i == 0 -> d[0][j - 1]
                    j == 0 -> d[i - 1][0]
                    else -> min(d[i - 1][j - 1], min(d[i - 1][j], d[i][j - 1]))
                }
                d[i][j] = cost + prev
            }
        }
        return d
    }
}

/**
 * Streaming wake-word spotting over raw microphone PCM (16 kHz mono). Cheap by design: only
 * an energy check runs on every 10 ms frame; MFCC + DTW run once per burst of speech. A
 * burst is checked when it ends, or (for "ريان شغل ...") as soon as it is long enough to
 * hold the wake word.
 */
class WakeWordDetector(
    private val model: WakeWordModel,
    private val sensitivity: Float = 0.5f,
    private val mfcc: Mfcc = Mfcc(),
) {
    private val hop = Mfcc.hopSamples()
    private val pending = ShortArray(hop)
    private var pendingCount = 0

    private var noiseDb = 40f
    private var loudFrames = 0
    private var quietFrames = 0
    private var inSpeech = false
    private var checked = false
    private val preRoll = ArrayDeque<ShortArray>()
    private val speech = ArrayList<ShortArray>()

    /** Last checked burst's score (for the settings meter); lower is closer. */
    var lastScore: Float = Float.NaN
        private set

    /** Feeds samples; true when the wake word was just heard. */
    fun feed(samples: ShortArray, count: Int = samples.size): Boolean {
        var heard = false
        var i = 0
        while (i < count) {
            val n = min(hop - pendingCount, count - i)
            System.arraycopy(samples, i, pending, pendingCount, n)
            pendingCount += n
            i += n
            if (pendingCount == hop) {
                pendingCount = 0
                if (frame(pending.copyOf())) heard = true
            }
        }
        return heard
    }

    fun reset() {
        inSpeech = false
        checked = false
        speech.clear()
        preRoll.clear()
        loudFrames = 0
        quietFrames = 0
    }

    private fun frame(f: ShortArray): Boolean {
        val db = levelDb(f)
        if (!inSpeech) {
            // Track the room's noise: quickly down, slowly up.
            noiseDb = if (db < noiseDb) 0.7f * noiseDb + 0.3f * db else 0.995f * noiseDb + 0.005f * db
            preRoll.addLast(f)
            if (preRoll.size > PRE_ROLL_FRAMES) preRoll.removeFirst()
            loudFrames = if (db > noiseDb + START_DB) loudFrames + 1 else 0
            if (loudFrames >= START_FRAMES) {
                inSpeech = true
                checked = false
                quietFrames = 0
                speech.clear()
                speech.addAll(preRoll)
                preRoll.clear()
            }
            return false
        }
        speech.add(f)
        quietFrames = if (db < noiseDb + END_DB) quietFrames + 1 else 0
        val ended = quietFrames >= END_FRAMES
        val frames = speech.size - (if (ended) quietFrames else 0)
        var heard = false
        if (!checked && (ended || frames >= (model.maxFrames * 1.6).toInt() + PRE_ROLL_FRAMES)) {
            checked = true
            if (frames in WakeWordModel.MIN_FRAMES..(WakeWordModel.MAX_FRAMES * 3)) {
                heard = check(speech.subList(0, frames))
            }
        }
        if (ended || speech.size > MAX_BURST_FRAMES) {
            inSpeech = false
            speech.clear()
            loudFrames = 0
        }
        return heard
    }

    private fun check(frames: List<ShortArray>): Boolean {
        val pcm = ShortArray(frames.size * hop)
        frames.forEachIndexed { k, f -> System.arraycopy(f, 0, pcm, k * hop, hop) }
        val feats = trimSilence(mfcc.features(pcm))
        lastScore = model.score(feats)
        return lastScore <= WakeWordModel.thresholdFor(sensitivity)
    }

    companion object {
        private const val START_DB = 10f
        private const val TRIM_DB = 9f
        private const val END_DB = 7f
        private const val START_FRAMES = 3
        private const val END_FRAMES = 30
        private const val PRE_ROLL_FRAMES = 15
        private const val MAX_BURST_FRAMES = 600

        fun levelDb(f: ShortArray): Float {
            var s = 0.0
            for (v in f) s += v.toDouble() * v
            return (20 * log10(max(sqrt(s / f.size), 1.0))).toFloat()
        }

        /** Drops leading quiet frames (MFCC energy is the first value, mean-normalised). */
        fun trimSilence(feats: Array<FloatArray>): Array<FloatArray> {
            if (feats.isEmpty()) return feats
            val peak = feats.maxOf { it[0] }
            val first = feats.indexOfFirst { it[0] > peak - 2.5f }.coerceAtLeast(0)
            return feats.copyOfRange(first, feats.size)
        }

        /** Cuts one recording down to its speech (for enrollment). Null if no speech found. */
        fun trimRecording(pcm: ShortArray): ShortArray? {
            val hop = Mfcc.hopSamples()
            val levels = (0 until pcm.size / hop).map { k -> levelDb(pcm.copyOfRange(k * hop, (k + 1) * hop)) }
            if (levels.isEmpty()) return null
            val floor = levels.sorted()[levels.size / 10]
            val loud = levels.indices.filter { levels[it] > floor + TRIM_DB }
            if (loud.size < START_FRAMES) return null
            val from = max(0, loud.first() - 5) * hop
            val to = min(levels.size, loud.last() + 6) * hop
            return pcm.copyOfRange(from, to)
        }
    }
}
