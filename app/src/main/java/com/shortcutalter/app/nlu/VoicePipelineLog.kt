package com.shortcutalter.app.nlu

import android.content.Context
import android.util.Log
import com.shortcutalter.app.trigger.VoiceCommandLogStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/**
 * Makes each stage of a voice/typed command's journey through [IraqiIntentMatcher]/
 * [IraqiIntentActionMapper] visible instead of computed and discarded in memory (raw
 * transcript → normalized text → matched intent + confidence → execution result) — the
 * "always record RAW_TRANSCRIPT, then NORMALIZED_TEXT, then INTENT, then EXECUTION" step
 * of the ASR-calibration effort, so a real accuracy/error analysis is possible once real
 * recordings exist, without waiting on that first. Every call is one `Log.i`/`Log.w` line
 * under the "VoicePipeline" tag (`adb logcat -s VoicePipeline`).
 *
 * On top of that, [logCommand]/[logNoMatch] append one entry per command — only what was
 * actually said/matched/executed, nothing fabricated — to an on-device JSON Lines file
 * (`voice_command_log.jsonl`, in the app's own private files dir, gated by
 * [VoiceCommandLogStore.saveLogEnabled]). This is the log
 * [com.shortcutalter.app.ui.voice.VoiceCommandLogScreen] browses and lets the user mark
 * correct/wrong on, and it never leaves the device on its own — no upload, no network
 * call, nothing but this file. [RETENTION_MAX_ENTRIES]/[RETENTION_MAX_AGE_DAYS] keep it
 * from growing unbounded, and [clearLog] wipes it outright.
 */
object VoicePipelineLog {
    private const val TAG = "VoicePipeline"
    private const val LOG_FILE = "voice_command_log.jsonl"
    private const val RETENTION_MAX_ENTRIES = 500
    private const val RETENTION_MAX_AGE_DAYS = 30

    /** One row of the persisted log — see this object's own doc comment for what's (and
     * isn't) recorded. [correct] is `null` until the user marks it true/false on
     * [com.shortcutalter.app.ui.voice.VoiceCommandLogScreen]. */
    data class Entry(
        val id: String,
        val timestamp: String,
        val rawTranscript: String,
        val normalizedText: String,
        val intentId: String?,
        val confidence: Double?,
        val resultText: String?,
        val correct: Boolean?,
    )

    fun logCommand(context: Context, rawTranscript: String, normalized: String, match: IraqiIntentMatcher.Match, resultText: String?) {
        Log.i(
            TAG,
            "raw=\"$rawTranscript\" normalized=\"$normalized\" intent=${match.intent.id} " +
                "confidence=${"%.2f".format(Locale.US, match.confidence)} remainder=\"${match.remainder}\" " +
                "resultText=${resultText ?: "(none)"}",
        )
        appendEntry(context, rawTranscript, normalized, match.intent.id, match.confidence, resultText)
    }

    fun logNoMatch(context: Context, rawTranscript: String, normalized: String) {
        Log.w(TAG, "raw=\"$rawTranscript\" normalized=\"$normalized\" intent=NO_MATCH")
        appendEntry(context, rawTranscript, normalized, intentId = null, confidence = null, resultText = null)
    }

    private fun appendEntry(
        context: Context,
        rawTranscript: String,
        normalized: String,
        intentId: String?,
        confidence: Double?,
        resultText: String?,
    ) {
        if (!VoiceCommandLogStore(context).saveLogEnabled) return
        try {
            val entry = JSONObject()
                .put("id", UUID.randomUUID().toString())
                .put("timestamp", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
                .put("raw_transcript", rawTranscript)
                .put("normalized_text", normalized)
                .put("intent", intentId)
                .put("confidence", confidence)
                .put("result_text", resultText)
                .put("correct", JSONObject.NULL)

            val file = File(context.filesDir, LOG_FILE)
            val kept = readRaw(file).filter { !isExpired(it) }.takeLast(RETENTION_MAX_ENTRIES - 1)
            file.writeText((kept + entry).joinToString("\n") { it.toString() } + "\n")
        } catch (_: Exception) {
            // Best-effort logging must never break the voice command itself.
        }
    }

    private fun isExpired(entry: JSONObject): Boolean {
        val timestamp = entry.optString("timestamp").ifBlank { return true }
        val parsed = runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(timestamp) }.getOrNull() ?: return true
        val ageMillis = System.currentTimeMillis() - parsed.time
        return ageMillis > TimeUnit.DAYS.toMillis(RETENTION_MAX_AGE_DAYS.toLong())
    }

    private fun readRaw(file: File): List<JSONObject> {
        if (!file.exists()) return emptyList()
        return file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { runCatching { JSONObject(it) }.getOrNull() }
    }

    /** Newest first, for [com.shortcutalter.app.ui.voice.VoiceCommandLogScreen]'s list. */
    fun readEntries(context: Context): List<Entry> =
        readRaw(File(context.filesDir, LOG_FILE)).map { it.toEntry() }.asReversed()

    /** Applies the user's own "صح/غلط" judgment to one entry — the only field this log
     * ever records that the user typed rather than something the pipeline produced. */
    fun setCorrect(context: Context, entryId: String, correct: Boolean) {
        try {
            val file = File(context.filesDir, LOG_FILE)
            val updated = readRaw(file).map { entry ->
                if (entry.optString("id") == entryId) entry.put("correct", correct) else entry
            }
            file.writeText(updated.joinToString("\n") { it.toString() } + "\n")
        } catch (_: Exception) {
            // Best-effort — a failed mark shouldn't crash the screen.
        }
    }

    fun clearLog(context: Context) {
        File(context.filesDir, LOG_FILE).delete()
    }

    private fun JSONObject.toEntry() = Entry(
        id = optString("id"),
        timestamp = optString("timestamp"),
        rawTranscript = optString("raw_transcript"),
        normalizedText = optString("normalized_text"),
        intentId = if (isNull("intent")) null else optString("intent"),
        confidence = if (isNull("confidence")) null else optDouble("confidence"),
        resultText = if (isNull("result_text")) null else optString("result_text"),
        correct = if (isNull("correct")) null else optBoolean("correct"),
    )
}
