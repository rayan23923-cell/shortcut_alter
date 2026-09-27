package com.shortcutalter.app.nlu

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
 * [logNoMatch] additionally appends one JSON line to a small on-device file
 * (`voice_pipeline_failures.jsonl`, in the app's own private files dir) — the seed of an
 * error dictionary. It only ever records what was actually said and how it normalized; it
 * never invents an "expected" transcript or an error type, since only a human who heard
 * the original recording can label those honestly.
 */
object VoicePipelineLog {
    private const val TAG = "VoicePipeline"
    private const val FAILURES_FILE = "voice_pipeline_failures.jsonl"

    fun logMatch(rawTranscript: String, normalized: String, match: IraqiIntentMatcher.Match) {
        Log.i(
            TAG,
            "raw=\"$rawTranscript\" normalized=\"$normalized\" intent=${match.intent.id} " +
                "confidence=${"%.2f".format(Locale.US, match.confidence)} remainder=\"${match.remainder}\"",
        )
    }

    fun logExecution(intentId: String, resultText: String?) {
        Log.i(TAG, "intent=$intentId executed resultText=${resultText ?: "(none)"}")
    }

    fun logNoMatch(context: Context, rawTranscript: String, normalized: String) {
        Log.w(TAG, "raw=\"$rawTranscript\" normalized=\"$normalized\" intent=NO_MATCH")
        appendFailure(context, rawTranscript, normalized)
    }

    private fun appendFailure(context: Context, rawTranscript: String, normalized: String) {
        try {
            val entry = JSONObject()
                .put("timestamp", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
                .put("raw_transcript", rawTranscript)
                .put("normalized_text", normalized)
            File(context.filesDir, FAILURES_FILE).appendText(entry.toString() + "\n")
        } catch (_: Exception) {
            // Best-effort logging must never break the voice command itself.
        }
    }
}
