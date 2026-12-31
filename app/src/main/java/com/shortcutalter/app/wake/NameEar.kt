package com.shortcutalter.app.wake

import android.content.Context
import android.os.SystemClock
import com.shortcutalter.app.speech.TinyAsrEngine
import com.shortcutalter.app.speech.TinyAsrModel
import com.shortcutalter.app.speech.TinyAsrNative
import com.shortcutalter.app.speech.TinyAsrUpdate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Hears the assistant's name with TinyASR, on the phone: no recordings of the user, nothing
 * learned. To spare the battery, the model only gets sound while someone is speaking: a
 * loudness check against the room's own noise floor opens a take (with the 0.4 s before it,
 * so the start of the word isn't lost), and 1.2 s of quiet closes it. Inside a take the text
 * is checked after every piece of sound; once the name is there, a 0.6 s pause or the end of
 * the sentence wakes the assistant, with any command said in the same breath.
 *
 * Runs on the wake word's own thread; native calls go through [TinyAsrEngine.thread].
 */
internal class NameEar(private val context: Context, name: String) {
    private val spotter = NameSpotter(name)
    // No expected phrase: biased toward the name, TinyASR wrote it over side talk (owner's recording).
    private val phrases = emptyList<String>()
    private val preroll = ArrayDeque<ShortArray>()
    private var prerollSamples = 0
    private var take = 0L
    private var takeSamples = 0
    private var quietSamples = 0
    private var floorDb = 60f
    /** The name was heard in this take: what follows is listened to until a short pause. */
    private var named = false

    /** What it cost, for the diagnostics log (the battery question). */
    var speechMs = 0L
        private set
    var cpuMs = 0L
        private set
    var takes = 0
        private set

    /** The words said after the name, when the name was just heard ("" for the name alone). */
    fun feed(pcm: ShortArray, n: Int): String? {
        val chunk = pcm.copyOf(n)
        val db = levelDb(chunk)
        // The room's floor follows quiet at once and noise slowly, so a fan or a TV left on
        // doesn't keep the model running, and speech stands out above whatever is there.
        floorDb = if (db < floorDb) db else floorDb + (db - floorDb) * FLOOR_RISE
        val loud = db > floorDb + SPEECH_DB && db > MIN_SPEECH_DB
        if (take == 0L) {
            remember(chunk)
            if (!loud) return null
            if (!begin()) return null
            val before = preroll.toList()
            preroll.clear()
            prerollSamples = 0
            for (c in before) push(c)?.let { return it }
            return null
        }
        quietSamples = if (loud) 0 else quietSamples + n
        push(chunk)?.let { return it }
        val pause = if (named) AFTER_NAME_MS else QUIET_MS
        if (quietSamples >= RATE * pause / 1000 || takeSamples >= RATE * MAX_TAKE_MS / 1000) return close()
        return null
    }

    /** Drops a take in progress (the assistant took the mic). */
    fun reset() {
        if (take != 0L) end()
        preroll.clear()
        prerollSamples = 0
    }

    private fun remember(chunk: ShortArray) {
        preroll.addLast(chunk)
        prerollSamples += chunk.size
        while (prerollSamples - preroll.first().size >= RATE * PREROLL_MS / 1000) prerollSamples -= preroll.removeFirst().size
    }

    private fun begin(): Boolean {
        val code = TinyAsrModel.codeFor(context, null) ?: return false
        return runCatching {
            onEngine { take = TinyAsrEngine.begin(context, code, phrases, lowCpu = true) }
            takeSamples = 0
            quietSamples = 0
            takes++
            true
        }.getOrElse {
            WakeLog.add("ear: model failed to load: ${it.message}")
            false
        }
    }

    private fun push(chunk: ShortArray): String? {
        takeSamples += chunk.size
        speechMs += chunk.size * 1000L / RATE
        val report = runCatching { onEngine { TinyAsrNative.push(take, chunk, chunk.size) } }.getOrNull() ?: return close()
        val u = TinyAsrUpdate.read(report)
        if (!named) named = spotter.find("${u.settled} ${u.open}") != null
        // "ريان" alone, or "ريان شغل الفلاش" in one breath: the sentence end or a short pause
        // after the name says which, so a command said with the name isn't cut off.
        return if (named && u.ended) close() else null
    }

    /** The take is over: one more, full-context look at it. */
    private fun close(): String? {
        if (take == 0L) return null
        val report = runCatching { onEngine { TinyAsrNative.finish(take) } }.getOrNull()
        end()
        return report?.let { spotter.find(TinyAsrUpdate.read(it).settled) }
    }

    private fun end() {
        val t = take
        take = 0L
        named = false
        if (t != 0L) runCatching { onEngine { TinyAsrEngine.end(t) } }
    }

    private fun <T> onEngine(block: () -> T): T {
        val start = SystemClock.elapsedRealtime()
        try {
            return runBlocking { withContext(TinyAsrEngine.thread) { block() } }
        } finally {
            cpuMs += SystemClock.elapsedRealtime() - start
        }
    }

    companion object {
        const val RATE = 16_000
        private const val PREROLL_MS = 400
        private const val QUIET_MS = 1_200
        /** After the name, a pause this long means the user is waiting for the assistant. */
        private const val AFTER_NAME_MS = 600
        /** A long stretch of talk (TV, a call nearby) is looked at in pieces. */
        private const val MAX_TAKE_MS = 10_000
        private const val SPEECH_DB = 9f
        /** About a voice across a quiet room: below it nothing is worth the model's time. */
        private const val MIN_SPEECH_DB = 38f
        private const val FLOOR_RISE = 0.002f

        fun levelDb(f: ShortArray): Float {
            var s = 0.0
            for (v in f) s += v.toDouble() * v
            return (20 * log10(maxOf(sqrt(s / maxOf(f.size, 1)), 1.0))).toFloat()
        }
    }
}
