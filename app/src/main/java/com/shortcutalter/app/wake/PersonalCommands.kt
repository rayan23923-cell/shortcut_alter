package com.shortcutalter.app.wake

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.shortcutalter.core.wake.CommandTemplates
import com.shortcutalter.core.wake.Mfcc
import com.shortcutalter.core.wake.SpeechEmbedder
import com.shortcutalter.core.wake.WakeWordDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * "أوامري بصوتي" on the phone: the user's recorded commands ([CommandTemplates]), kept in the
 * app's private files (never uploaded, not in backups), and the plain microphone recording
 * both the setup screen and the assistant use. When the assistant opens it first listens
 * itself; a sentence that sounds like a recorded command runs at once, offline; anything else
 * goes to Google's recognizer as before. See docs/VOICE_BRAIN.md ("My commands in my voice").
 */
object PersonalCommands {
    private const val FILE = "personal_commands.bin"
    private const val PREFS = "personal_commands"
    private const val KEY_ON = "on"
    private const val KEY_LEARN = "learn"
    private const val KEY_ALONGSIDE = "alongside"
    private const val PENDING = "personal_pending.bin"

    fun load(context: Context): CommandTemplates =
        File(context.filesDir, FILE).takeIf { it.exists() }?.readBytes()?.let(CommandTemplates::fromBytes) ?: CommandTemplates(emptyList())

    fun save(context: Context, t: CommandTemplates) {
        val f = File(context.filesDir, FILE)
        val tmp = File(context.filesDir, "$FILE.tmp")
        tmp.writeBytes(t.toBytes())
        tmp.renameTo(f)
    }

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ON, true)
    fun setEnabled(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_ON, on).apply()

    /** Whether the assistant should listen for recorded commands before Google. */
    fun active(context: Context): Boolean = enabled(context) && File(context.filesDir, FILE).exists() && load(context).commands.isNotEmpty()

    /** Learn commands by themselves from what Google recognised (the user's idea, 2026-12-26). */
    fun learn(context: Context): Boolean = prefs(context).getBoolean(KEY_LEARN, true)
    fun setLearn(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_LEARN, on).apply()

    /**
     * Whether this phone lets Wamid record while Google's recogniser listens. Unknown until
     * tried; "silent" (Wamid got only zeros) or "breaks" (Google heard nothing while Wamid
     * heard speech) turn the side recording off for good. Read from the diagnostics log.
     */
    fun alongside(context: Context): String = prefs(context).getString(KEY_ALONGSIDE, "unknown") ?: "unknown"
    fun setAlongside(context: Context, state: String) {
        prefs(context).edit().putString(KEY_ALONGSIDE, state).apply()
        WakeLog.add("my commands: side recording $state")
    }
    fun mayRecordAlongside(context: Context): Boolean = learn(context) && alongside(context).let { it == "unknown" || it == "works" }

    /**
     * Offers one heard take of [phrase] (a command that ran, and wasn't undone or corrected).
     * Takes wait in a pending list; once two of the same phrase agree, and the command
     * doesn't sound like another recorded one, it becomes a recorded command. Returns true
     * when a command was added.
     */
    fun offerTake(context: Context, phrase: String, frames: Array<FloatArray>, meaning: String = ""): Boolean {
        val text = phrase.trim()
        if (text.isEmpty() || frames.isEmpty()) return false
        // Takes wait under what the request did, not how Google spelled it this time
        // ("شغل الفلاش" / "شغلي الفلاش" are one command).
        val key = meaning.ifBlank { text }
        val saved = load(context)
        if (saved.commands.any { it.phrase == text }) return false
        val pendingFile = File(context.filesDir, PENDING)
        val pending = pendingFile.takeIf { it.exists() }?.readBytes()?.let(CommandTemplates::fromBytes) ?: CommandTemplates(emptyList())
        val takes = (pending.commands.firstOrNull { it.phrase == key }?.takes.orEmpty() + listOf(frames)).takeLast(3)
        val agreeing = takes.indices.flatMap { i -> (i + 1 until takes.size).map { j -> i to j } }
            .minByOrNull { (i, j) -> CommandTemplates.selfDistance(listOf(takes[i], takes[j])) }
            ?.takeIf { (i, j) -> CommandTemplates.takesAgree(listOf(takes[i], takes[j])) }
        val us = java.util.Locale.US
        if (agreeing == null) {
            // Keep the newest few requests only: this is a waiting room, not a store.
            val kept = (pending.commands.filter { it.phrase != key } + CommandTemplates.Command(key, takes)).takeLast(MAX_PENDING)
            pendingFile.writeBytes(CommandTemplates(kept, pending.mean).toBytes())
            val diff = if (takes.size >= 2) " (closest pair ${"%.3f".format(us, takes.indices.flatMap { i -> (i + 1 until takes.size).map { j -> CommandTemplates.selfDistance(listOf(takes[i], takes[j])) } }.min())})" else ""
            WakeLog.add("my commands: heard \"$text\" [$key] ${takes.size}x$diff, waiting for a matching take")
            return false
        }
        val pair = listOf(takes[agreeing.first], takes[agreeing.second])
        val clash = CommandTemplates.clash(saved, pair)
        pendingFile.writeBytes(CommandTemplates(pending.commands.filter { it.phrase != key }, pending.mean).toBytes())
        if (clash != null) {
            WakeLog.add("my commands: \"$text\" sounds like \"${clash.phrase}\", not learned")
            return false
        }
        save(context, saved.with(CommandTemplates.Command(text, pair)))
        WakeLog.add("my commands: learned \"$text\" (${"%.3f".format(us, CommandTemplates.selfDistance(pair))})")
        return true
    }

    private const val MAX_PENDING = 20

    /** Records until [stop] says so (or 10 s): the side recording while Google listens. Null if the mic can't open. */
    @SuppressLint("MissingPermission")
    suspend fun recordUntil(stop: () -> Boolean): ShortArray? = withContext(Dispatchers.IO) {
        val rate = Mfcc.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, MIC_BUFFER_BYTES))
        }.getOrNull() ?: return@withContext null
        if (rec.state != AudioRecord.STATE_INITIALIZED) return@withContext null.also { rec.release() }
        val all = ShortArray(rate * 10)
        var total = 0
        val buf = ShortArray(Mfcc.hopSamples())
        runCatching { rec.startRecording() }.onFailure { rec.release(); return@withContext null }
        try {
            while (currentCoroutineContext().isActive && !stop() && total + buf.size <= all.size) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                System.arraycopy(buf, 0, all, total, n)
                total += n
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
        }
        all.copyOf(total)
    }

    /** All zeros (or nearly): the phone gave Wamid silence while another app listened. */
    fun isSilent(pcm: ShortArray): Boolean = pcm.isEmpty() || pcm.maxOf { kotlin.math.abs(it.toInt()) } < 40

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The utterance's embeddings, the same way the setup screen made the takes. Null if the network can't load. */
    suspend fun embed(context: Context, pcm: ShortArray): Array<FloatArray>? = withContext(Dispatchers.Default) {
        val e = TfliteSpeechEmbedder.create(context) ?: return@withContext null
        try {
            val padded = ShortArray(SpeechEmbedder.CONTEXT_SAMPLES + pcm.size)
            System.arraycopy(pcm, 0, padded, SpeechEmbedder.CONTEXT_SAMPLES, pcm.size)
            val frames = e.embed(padded)
            if (frames.size <= CommandTemplates.LEAD_FRAMES) null else frames.copyOfRange(CommandTemplates.LEAD_FRAMES, frames.size)
        } finally {
            e.close()
        }
    }

    /**
     * Records one sentence: waits up to [waitMs] for speech, stops 0.7 s after it ends or after
     * [maxMs]. Returns only the speech (trimmed), or null when nothing was said.
     */
    @SuppressLint("MissingPermission")
    suspend fun record(waitMs: Int = 4_000, maxMs: Int = 6_000, onLevel: (Float) -> Unit = {}): ShortArray? = withContext(Dispatchers.IO) {
        val rate = Mfcc.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, MIC_BUFFER_BYTES))
        }.getOrNull() ?: return@withContext null
        if (rec.state != AudioRecord.STATE_INITIALIZED) return@withContext null.also { rec.release() }
        val all = ShortArray(rate * maxMs / 1000)
        var total = 0
        val hop = Mfcc.hopSamples()
        val buf = ShortArray(hop)
        var floor = Float.MAX_VALUE
        var spoke = false
        var quiet = 0
        rec.startRecording()
        try {
            while (currentCoroutineContext().isActive && total + hop <= all.size) {
                val n = rec.read(buf, 0, hop)
                if (n <= 0) continue
                System.arraycopy(buf, 0, all, total, n)
                total += n
                val db = WakeWordDetector.levelDb(buf)
                onLevel(((db - 30f) / 50f).coerceIn(0f, 1f))
                if (total < hop * 12) floor = minOf(floor, db) // first 120 ms: the room
                if (total >= hop * 12 && db > floor + 9f) {
                    spoke = true
                    quiet = 0
                } else if (spoke && ++quiet > 70) {
                    break
                } else if (!spoke && total >= rate * waitMs / 1000) {
                    break
                }
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
            onLevel(0f)
        }
        if (!spoke) null else trimPadded(all.copyOf(total))
    }

    /** The speech plus 80 ms either side: enough room for the first and last sound, little room for background noise (measured with added noise, 2026-12-27). */
    internal fun trimPadded(pcm: ShortArray): ShortArray? {
        val hop = Mfcc.hopSamples()
        val levels = (0 until pcm.size / hop).map { k -> WakeWordDetector.levelDb(pcm.copyOfRange(k * hop, (k + 1) * hop)) }
        if (levels.isEmpty()) return null
        val floor = levels.sorted()[levels.size / 10]
        val loud = levels.indices.filter { levels[it] > floor + 9f }
        if (loud.size < 3) return null
        val from = maxOf(0, loud.first() - PAD_FRAMES) * hop
        val to = minOf(levels.size, loud.last() + PAD_FRAMES) * hop
        return pcm.copyOfRange(from, to)
    }

    private const val PAD_FRAMES = 8
}
