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
    /**
     * The recordings' own cohort ratio (each against the others forwards vs backwards). A word
     * whose sounds read the same both ways sits near 1 and gets little help from the cohort
     * test; most names sit well below it.
     */
    val selfCohort: Float = 0.85f,
    /**
     * Learned on the phone: times the name was heard and the user then spoke to the assistant
     * (a real call, kept as extra examples so it keeps up with how the user really says it,
     * across rooms and moods). Newest last, at most [MAX_LEARNED].
     */
    val learned: List<Array<FloatArray>> = emptyList(),
    /**
     * Learned on the phone: sounds that woke it by mistake (the user said nothing after). A
     * sound closer to one of these than to the name is refused. Newest last, at most [MAX_NEGATIVES].
     */
    val negatives: List<Array<FloatArray>> = emptyList(),
) {
    /** The user's own takes plus the calls learned since. */
    private val positives: List<Array<FloatArray>> = templates + learned

    /** The recordings played backwards: same sounds, wrong order. A cheap "impostor". */
    private val reversed: List<Array<FloatArray>> = templates.map { it.reversedArray() }

    /** A copy that also knows [features] as a real call of the name. */
    fun withConfirmed(features: Array<FloatArray>): WakeWordModel =
        WakeWordModel(templates, spread, selfCohort, (learned + listOf(features)).takeLast(MAX_LEARNED), negatives)

    /** A copy that knows [features] as a sound that is not the name. */
    fun withRejected(features: Array<FloatArray>): WakeWordModel =
        WakeWordModel(templates, spread, selfCohort, learned, (negatives + listOf(features)).takeLast(MAX_NEGATIVES))

    /** How far [features] is from the wake word, relative to [spread] (≈1 = like the recordings). */
    fun score(features: Array<FloatArray>): Float = check(features).score

    /**
     * [score]: distance to the user's recordings over their own spread.
     * [cohort]: distance to the recordings over distance to the same recordings reversed.
     * Noise, a knock or music is about as close to both (≈1); the real word, said in the
     * right order, is much closer to the recordings (well below 1). This is what stops
     * random sounds from waking it.
     */
    data class Check(
        val score: Float,
        val cohort: Float,
        /** Distance to the name over distance to the nearest known mistake (0 when none are known). */
        val mistake: Float = 0f,
        /** Distance to the name over distance to everyday speech heard around it (0 while too little is known). */
        val background: Float = 0f,
    )

    /** [heardAround]: everyday sounds the detector heard recently that were not the name. */
    fun check(features: Array<FloatArray>, heardAround: List<Array<FloatArray>> = emptyList()): Check {
        if (features.isEmpty() || templates.isEmpty() || spread <= 0f) return Check(Float.MAX_VALUE, Float.MAX_VALUE)
        val best = closest(positives.map { Dtw.openEnd(features, it) })
        val impostor = closest(reversed.map { Dtw.openEnd(features, it) })
        fun ratioTo(others: List<Array<FloatArray>>, min: Int): Float {
            if (others.size < min) return 0f
            val near = others.minOf { Dtw.full(features, it) }
            return if (near <= 0f) Float.MAX_VALUE else best / near
        }
        return Check(
            score = best / spread,
            cohort = if (impostor <= 0f) Float.MAX_VALUE else best / impostor,
            mistake = ratioTo(negatives, 1),
            background = ratioTo(heardAround, MIN_BACKGROUND),
        )
    }

    /** Average of the two closest: steadier than the single best. */
    private fun closest(d: List<Float>): Float {
        val s = d.sorted()
        return if (s.size >= 2) (s[0] + s[1]) / 2 else s[0]
    }

    fun matches(features: Array<FloatArray>, sensitivity: Float): Boolean = accepts(check(features), sensitivity)

    /** Accepts a check for a 0..1 sensitivity: close to the recordings, and in the right order. */
    fun accepts(c: Check, sensitivity: Float): Boolean {
        val sens = sensitivity.coerceIn(0f, 1f)
        val cohortMax = min(selfCohort + 0.3f + 0.15f * sens, 0.9f)
        return c.score <= thresholdFor(sens) && c.cohort <= cohortMax &&
            // Closer to the name than to anything that woke it by mistake…
            c.mistake <= MISTAKE_MAX &&
            // …and clearly closer to the name than to the everyday talk around it.
            c.background <= BACKGROUND_MAX + 0.15f * sens
    }

    val maxFrames: Int get() = templates.maxOf { it.size }
    val minFrames: Int get() = templates.minOf { it.size }

    fun toBytes(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun write(list: List<Array<FloatArray>>) {
                out.writeInt(list.size)
                for (t in list) {
                    out.writeInt(t.size)
                    out.writeInt(t.firstOrNull()?.size ?: 0)
                    for (f in t) for (v in f) out.writeFloat(v)
                }
            }
            out.writeInt(VERSION)
            out.writeFloat(spread)
            out.writeFloat(selfCohort)
            write(templates)
            write(learned)
            write(negatives)
        }
        return bytes.toByteArray()
    }

    companion object {
        private const val VERSION = 3
        const val MAX_LEARNED = 6
        const val MAX_NEGATIVES = 12
        /** Background talk needed before it is used to judge. */
        const val MIN_BACKGROUND = 6
        private const val MISTAKE_MAX = 0.92f
        private const val BACKGROUND_MAX = 0.72f

        /** Accepting score for a 0..1 sensitivity (0.5 default): higher wakes more easily. */
        fun thresholdFor(sensitivity: Float): Float = 1.9f + 1.2f * sensitivity.coerceIn(0f, 1f)

        fun fromBytes(bytes: ByteArray): WakeWordModel? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val version = input.readInt()
                require(version in 1..VERSION)
                val spread = input.readFloat()
                val selfCohort = if (version >= 2) input.readFloat() else 0.85f
                fun read(): List<Array<FloatArray>> = List(input.readInt()) {
                    val frames = input.readInt()
                    val dim = input.readInt()
                    Array(frames) { FloatArray(dim) { input.readFloat() } }
                }
                val templates = read()
                // Older files (the user's saved voice) keep working; they just start learning now.
                val learned = if (version >= 3) read() else emptyList()
                val negatives = if (version >= 3) read() else emptyList()
                WakeWordModel(templates, spread, selfCohort, learned, negatives)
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
            // Each take must be a word in a clear order (like the others forwards, unlike them
            // backwards); a take of noise or mumbling would make the model wake on anything.
            val cohorts = feats.indices.map { i ->
                feats.indices.filter { it != i }.map { j ->
                    dist[i][j] / max(Dtw.full(feats[i], feats[j].reversedArray()), 1e-6f)
                }.average().toFloat()
            }
            // A take that is no closer to the others than to them backwards is noise, not the word.
            val noisy = cohorts.indices.maxBy { cohorts[it] }
            if (feats.size >= 3 && cohorts[noisy] > ENROLL_COHORT && cohorts[noisy] > cohorts.sorted()[cohorts.size / 2] + 0.1f) {
                return Enrollment.Redo(noisy)
            }
            val pairs = feats.indices.flatMap { i -> (i + 1 until feats.size).map { dist[i][it] } }
            return Enrollment.Ready(WakeWordModel(feats, max(pairs.average().toFloat(), 1e-3f), cohorts.average().toFloat()))
        }

        /** 0.25 s .. 1.6 s. */
        const val MIN_FRAMES = 23
        const val MAX_FRAMES = 160
        private const val OUTLIER = 1.6f
        private const val ENROLL_COHORT = 0.9f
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
    model: WakeWordModel,
    val sensitivity: Float = 0.5f,
    private val mfcc: Mfcc = Mfcc(),
    /**
     * The name as speech embeddings, with the network that makes them. When both are given
     * they decide (much steadier than [model]'s spectra); [model] then only gates length.
     */
    names: NameEmbeddings? = null,
    private val embedder: SpeechEmbedder? = null,
    /** Loudest part of a call must reach this (dB, see [levelDb]); quieter is far away. */
    val minNameDb: Float? = null,
) {
    /** Loudness of the last checked sound (dB), for the diagnostics diary. */
    var lastLevelDb = 0f
        private set

    /** Swapped in as it learns (see [NameEmbeddings.withConfirmed]). */
    @Volatile var names: NameEmbeddings? = names

    /** The embedding windows of the last wake (the embedding path's counterpart of [lastHeard]). */
    var lastHeardEmbedding: Array<FloatArray>? = null
        private set

    /** Sound from before the current burst, so the embedding windows see the whole name. */
    private val context = ArrayDeque<ShortArray>()
    private var burstContext: List<ShortArray> = emptyList()
    /** Swapped in when the model learns something (see [WakeWordModel.withConfirmed]). */
    @Volatile var model: WakeWordModel = model

    /**
     * Everyday talk heard lately that clearly was not the name: the yardstick that keeps
     * ordinary conversation from waking it. Kept in memory, refilled within minutes of talk.
     */
    private val heardAround = ArrayDeque<Array<FloatArray>>()
    private var aroundTick = 0

    /** The sound of the last wake, so the app can learn from what the user did next. */
    var lastHeard: Array<FloatArray>? = null
        private set

    private val hop = Mfcc.hopSamples()
    private val pending = ShortArray(hop)
    private var pendingCount = 0

    private var noiseDb = 40f
    private var loudFrames = 0
    private var quietFrames = 0

    /** Where in the burst the last sliding check was made. */
    private var slidAt = 0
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
            if (embedder != null) {
                context.addLast(f)
                if (context.size > CONTEXT_FRAMES) context.removeFirst()
            }
            loudFrames = if (db > noiseDb + START_DB) loudFrames + 1 else 0
            if (loudFrames >= START_FRAMES) {
                inSpeech = true
                checked = false
                quietFrames = 0
                speech.clear()
                speech.addAll(preRoll)
                // The context ends with the same frames as the pre-roll: keep only what came before it.
                burstContext = context.toList().dropLast(preRoll.size)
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
            slidAt = speech.size
            if (frames in WakeWordModel.MIN_FRAMES..(WakeWordModel.MAX_FRAMES * 3)) {
                heard = check(speech.subList(0, frames), whole = ended)
            }
        } else if (checked && !ended && speech.size - slidAt >= SLIDE_FRAMES) {
            // Sound that never pauses ("ريان... ريان" in a row, a busy room): the name can be
            // anywhere in it, so the newest stretch is checked again and again instead of once
            // per burst. The owner's calls in a row were missed for minutes before this.
            slidAt = speech.size
            val n = names
            if (n != null && embedder != null) {
                val t0 = System.nanoTime()
                try {
                    val end = burstContext.size * hop + speech.size * hop
                    heard = checkEmbedding(n, embedder, speech, whole = false, range = (end - SLIDE_FRAMES * hop - 1_900) to end)
                } finally {
                    checks++
                    lastCheckMs = (System.nanoTime() - t0) / 1_000_000
                }
            }
        }
        if (ended || speech.size > MAX_BURST_FRAMES) {
            inSpeech = false
            speech.clear()
            loudFrames = 0
        }
        return heard
    }

    /** Bursts judged so far, and how long the last judgement took (for the diagnostics diary). */
    var checks = 0
        private set
    var lastCheckMs = 0L
        private set

    /** [whole]: the burst ended (its length must suit the name); else it is the start of a longer sentence. */
    private fun check(frames: List<ShortArray>, whole: Boolean): Boolean {
        val t0 = System.nanoTime()
        try {
            return judge(frames, whole)
        } finally {
            checks++
            lastCheckMs = (System.nanoTime() - t0) / 1_000_000
        }
    }

    private fun judge(frames: List<ShortArray>, whole: Boolean): Boolean {
        val pcm = ShortArray(frames.size * hop)
        frames.forEachIndexed { k, f -> System.arraycopy(f, 0, pcm, k * hop, hop) }
        val feats = trimSilence(mfcc.features(pcm))
        // A knock, a click or a cough is far shorter than the name; a long burst is not the name alone.
        if (whole && feats.size !in (model.minFrames * 0.6).toInt()..(model.maxFrames * 1.8).toInt()) return false
        val n = names
        if (n != null && embedder != null) return checkEmbedding(n, embedder, frames, whole)
        val m = model
        val c = m.check(feats, heardAround.toList())
        lastScore = c.score
        lastCohort = c.cohort
        val accepted = m.accepts(c, sensitivity)
        if (accepted) {
            lastHeard = feats
        } else if (whole && c.score > WakeWordModel.thresholdFor(sensitivity) * FAR_FROM_NAME && aroundTick++ % 2 == 0) {
            // Clearly not the name (a near miss could be the name said oddly, so it is left out).
            heardAround.addLast(feats)
            if (heardAround.size > MAX_AROUND) heardAround.removeFirst()
        }
        return accepted
    }

    private fun checkEmbedding(n: NameEmbeddings, e: SpeechEmbedder, frames: List<ShortArray>, whole: Boolean, range: Pair<Int, Int>? = null): Boolean {
        // A whole burst keeps its quiet tail too, so the windows can end a little after the name.
        val all = burstContext + (if (whole) speech else frames)
        val start = burstContext.size * hop
        // Only the windows that can end on the name are worked out: from..to are their ends.
        val (from, to) = if (range != null) {
            range
        } else if (whole) {
            val end = start + frames.size * hop
            NameEmbeddings.aroundRange(end)
        } else {
            // "ريان شغل ...": the name ends somewhere in the first part of the burst.
            (start + (model.minFrames * 0.6).toInt() * hop) to (start + (model.maxFrames * 1.4).toInt() * hop)
        }
        // So the network only ever sees ~2 s of sound, however long the burst: it stays quick
        // and the microphone is never left waiting.
        val firstFrame = ((from - WINDOW_SAMPLES) / hop - 2).coerceIn(0, all.size)
        val lastFrame = (to / hop + 2).coerceIn(firstFrame, all.size)
        val part = all.subList(firstFrame, lastFrame)
        val pcm = ShortArray(part.size * hop)
        part.forEachIndexed { k, f -> System.arraycopy(f, 0, pcm, k * hop, hop) }
        val offset = firstFrame * hop
        // The owner talks to the phone; a TV or people far off reach it much quieter.
        lastLevelDb = part.map { levelDb(it) }.sortedDescending().getOrNull(part.size / 20) ?: 0f
        val near = minNameDb == null || lastLevelDb >= minNameDb
        val windows = runCatching { e.embed(pcm) }.getOrNull() ?: return false
        val picked = NameEmbeddings.between(windows, from - offset, to - offset)
        val c = n.check(picked)
        lastScore = c.score
        lastCohort = c.mistake
        val accepted = near && n.accepts(c, sensitivity)
        if (accepted) {
            lastHeardEmbedding = picked
        } else if (whole && c.score < NameEmbeddings.threshold(sensitivity) - 0.25f) {
            // Clearly everyday sound: it teaches what "not the name" sounds like around here.
            names = n.withBackground(picked)
        }
        return accepted
    }

    /** Last checked burst's cohort ratio (see [WakeWordModel.Check]). */
    var lastCohort: Float = Float.NaN
        private set

    companion object {
        private const val START_DB = 10f
        private const val TRIM_DB = 9f
        private const val END_DB = 7f
        private const val START_FRAMES = 3
        private const val END_FRAMES = 30
        private const val PRE_ROLL_FRAMES = 15
        private const val MAX_BURST_FRAMES = 600
        /** How often (10 ms frames) sound that never pauses is checked again: 0.6 s. */
        private const val SLIDE_FRAMES = 60
        private const val MAX_AROUND = 20
        /** 1.2 s of sound kept before a burst for the embedding windows. */
        private const val CONTEXT_FRAMES = 120
        /** Sound one embedding window covers (76 mel frames of 10 ms, 25 ms wide). */
        private const val WINDOW_SAMPLES = 160 * 75 + 480
        private const val FAR_FROM_NAME = 1.3f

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
