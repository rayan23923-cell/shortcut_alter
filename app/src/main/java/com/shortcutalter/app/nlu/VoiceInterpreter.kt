package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.app.brain.Arbiter
import com.shortcutalter.app.brain.Brain
import com.shortcutalter.app.brain.BrainContext
import com.shortcutalter.app.brain.Decision
import com.shortcutalter.app.brain.DesignKind
import com.shortcutalter.app.brain.Proposal
import com.shortcutalter.app.brain.Target
import com.shortcutalter.app.brain.Utterance
import com.shortcutalter.core.voice.SearchApp
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The listening screen's view of the [Brain]: turns brain [Proposal]s into the words shown
 * live under what is being heard ("منبّه · 7:00 ص"), Siri-style, and picks the best of the
 * recogniser's alternative transcriptions ([Session.pickBest]). It decides nothing of its
 * own: every reading comes from [Brain.local], so what is shown is what would run.
 */
object VoiceInterpreter {

    data class Interpretation(
        val title: String,
        val detail: String,
        /** On the brain's confidence scale (see [Arbiter]). */
        val score: Double,
        /** The brain reading behind it; run it with [com.shortcutalter.app.brain.Actuator]. */
        val proposal: Proposal,
    )

    /** One listening session. Call [prepare] off the main thread before the first words. */
    class Session(private val context: Context) {
        @Volatile private var ctx: BrainContext? = null

        /** Loads the library, habits and intent catalog once for the whole session. */
        suspend fun prepare(): BrainContext = ctx ?: Brain.contextFor(context).also { ctx = it }

        /** Shortcut names and voice phrases, to bias the recogniser towards them. */
        fun vocabulary(): List<String> =
            (context.applicationContext as com.shortcutalter.app.ShortcutAlterApp).container.repository.shortcuts.value
                .filter { it.enabled }
                .flatMap { listOfNotNull(it.name, it.voicePhrase) + it.voicePhrases }
                .filter { it.isNotBlank() }.distinct()

        /** What [text] would do, on-device only (no AI call): the run pick, else the best offer. */
        fun interpret(text: String, partial: Boolean = false): Interpretation? {
            val c = ctx ?: return null
            if (text.isBlank()) return null
            val trace = Brain.decideLocally(Utterance(text.trim(), partial = partial), c)
            val p = when (val d = trace.decision) {
                is Decision.Run -> d.proposal
                is Decision.Ask -> if (partial) d.options.first() else d.options.first().let { it.copy(confidence = minOf(it.confidence, Arbiter.SURE - 0.01)) }
                else -> return null
            }
            return describe(p)
        }

        fun describe(p: Proposal): Interpretation {
            val (title, detail) = when (val t = p.target) {
                is Target.Shortcut -> context.getString(R.string.voice_understood_shortcut) to t.name
                is Target.AppSearch -> if (t.navigate) {
                    context.getString(R.string.voice_understood_navigate) to t.query
                } else {
                    val app = runCatching { SearchApp.valueOf(t.app).aliases.first() }.getOrDefault(t.app)
                    context.getString(R.string.voice_understood_search, app) to t.query
                }
                is Target.Smart -> when (t.kind) {
                    "call" -> context.getString(R.string.voice_understood_call) to t.detail
                    "alarm" -> context.getString(R.string.voice_understood_alarm) to
                        (t.detail.split(':').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { formatTime(it[0], it[1]) } ?: t.detail)
                    else -> context.getString(R.string.voice_understood_math) to t.detail
                }
                is Target.Design -> context.getString(
                    when (t.kind) {
                        DesignKind.SHORTCUT -> R.string.gemini_understood_shortcut
                        DesignKind.WIDGET -> R.string.gemini_understood_widget
                        DesignKind.AUTOMATION -> R.string.speak_understood_rule
                        DesignKind.EDIT -> R.string.speak_understood_edit
                        DesignKind.DELETE -> R.string.speak_understood_delete
                    },
                ) to t.request
                is Target.Intent -> t.label to intentDetail(t)
            }
            return Interpretation(title, detail, p.confidence, p)
        }

        private fun intentDetail(t: Target.Intent): String = when (t.id) {
            "SET_ALARM" -> IraqiEntityParsers.parseAlarmTime(t.entity)?.let { (h, m) -> formatTime(h, m) } ?: t.entity
            "SET_TIMER" -> IraqiEntityParsers.parseDurationSeconds(t.entity)?.let(::formatDuration) ?: t.entity
            else -> t.entity
        }

        /**
         * The best of the recogniser's alternative transcriptions: the one that *means*
         * something gets picked over a slightly more likely-sounding one that doesn't.
         * [confidences] may be empty or hold -1 when the recogniser gives none; rank order
         * then stands in for it.
         */
        fun pickBest(alternatives: List<String>, confidences: List<Float>): String {
            if (alternatives.size <= 1) return alternatives.firstOrNull().orEmpty()
            var best = alternatives.first()
            var bestScore = Double.NEGATIVE_INFINITY
            alternatives.take(5).forEachIndexed { i, alt ->
                val asr = confidences.getOrNull(i)?.takeIf { it >= 0f }?.toDouble() ?: (1.0 - 0.15 * i)
                val meaning = interpret(alt)?.score ?: 0.0
                val total = meaning + 0.25 * asr
                if (total > bestScore + 1e-6) {
                    bestScore = total
                    best = alt
                }
            }
            return best
        }
    }

    private fun formatTime(hour: Int, minute: Int): String =
        LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

    private fun formatDuration(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return if (m > 0) String.format(Locale.getDefault(), "%d:%02d", m, s) else String.format(Locale.getDefault(), "0:%02d", s)
    }
}
