package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.trigger.ProfanityFilter
import com.shortcutalter.app.trigger.QuickRunMatcher
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.SmartCommand
import com.shortcutalter.app.trigger.VoiceLanguageStore
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.voice.IntentEngine
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Says what a sentence *means* without running anything, in the same order
 * [com.shortcutalter.app.trigger.QuickRunExecutor] would act on it: app search, a learned
 * phrase or saved shortcut, a smart command (call / alarm / math), then the Iraqi intent
 * catalog through [IntentEngine]. The listening screen shows this live under the words
 * being heard ("منبّه · 7:00 ص"), Siri-style, and uses it to pick the best of the
 * recogniser's alternative transcriptions ([pickBest]).
 */
object VoiceInterpreter {

    data class Interpretation(
        val title: String,
        val detail: String,
        /** 0..1+: how sure the interpretation is (shortcuts and exact commands near 1). */
        val score: Double,
        /** Set for a catalog intent, to run it from a "did you mean" choice. */
        val intentId: String? = null,
        val slot: String = "",
    )

    /** Cached per listening session: the library and settings don't change mid-sentence. */
    class Session(private val context: Context) {
        private val shortcuts: List<Shortcut> =
            (context.applicationContext as ShortcutAlterApp).container.repository.shortcuts.value.filter { it.enabled }
        private val store = QuickRunStore(context)
        private val sensitivity = store.fuzzySensitivity
        private val packs = VoiceLanguageStore(context).enabledCodes
        private val habits = VoiceHabits(context)
        private val matcher by lazy { runCatching { IraqiIntentMatcher.load(context) }.getOrNull() }

        /** Loads the intent catalog ahead of the first words (call off the main thread). */
        fun warmUp() {
            matcher
        }

        /** Shortcut names and voice phrases, to bias the recogniser towards them. */
        val vocabulary: List<String> = shortcuts.flatMap { listOfNotNull(it.name, it.voicePhrase) + it.voicePhrases }
            .filter { it.isNotBlank() }.distinct()

        fun interpret(text: String, partial: Boolean = false): Interpretation? {
            val q = text.trim()
            if (q.isEmpty() || ProfanityFilter.isProfane(q)) return null

            val contextual = ContextualSearchCommand.parse(q)
            if (contextual != null && contextual.query.isNotBlank()) {
                val title = if (contextual.navigate) {
                    context.getString(R.string.voice_understood_navigate)
                } else {
                    context.getString(R.string.voice_understood_search, contextual.app.aliases.first())
                }
                return Interpretation(title, contextual.query, 0.97)
            }

            val learned = store.learnedShortcutId(QuickRunStore.phraseKey(q))?.let { id -> shortcuts.firstOrNull { it.id == id } }
            val shortcut = learned ?: QuickRunMatcher.matchDetailed(q, shortcuts, sensitivity, packs)
                ?.takeIf { f -> f.exact || matcher?.let { !ShortcutMeaningGuard.conflicts(it, q, f.shortcut) } ?: true }
                ?.shortcut
            if (shortcut != null) return Interpretation(context.getString(R.string.voice_understood_shortcut), shortcut.name, if (learned != null) 1.1 else 1.0)

            SmartCommand.parseCallCommand(q)?.let { return Interpretation(context.getString(R.string.voice_understood_call), it, 0.95) }
            SmartCommand.parseAlarmCommand(q)?.let { (h, m) ->
                return Interpretation(context.getString(R.string.voice_understood_alarm), formatTime(h, m), 0.95)
            }
            SmartCommand.extractMathExpression(q)?.let { return Interpretation(context.getString(R.string.voice_understood_math), it, 0.95) }
            if (contextual != null) {
                return Interpretation(context.getString(R.string.voice_understood_search, contextual.app.aliases.first()), "", 0.8)
            }

            val m = matcher ?: return null
            if (!partial) {
                habits.rememberedIntent(q)?.let { id ->
                    m.match(q, remembered = id)?.let { return Interpretation(it.intent.nameAr, it.remainder, 1.05, id, it.remainder) }
                }
            }
            val result = m.understand(q, partial, habits.priorFor(q))
            val pick = result.confident ?: result.best?.takeIf { partial && it.score >= IntentEngine.SUGGEST } ?: run {
                // Not sure enough to act: still worth showing, but scored low.
                return result.best?.takeIf { it.score >= IntentEngine.SUGGEST }?.let { describe(it, 0.6 * it.score) }
                    ?: m.match(q)?.let { Interpretation(it.intent.nameAr, it.remainder, 0.8, it.intent.id, it.remainder) }
            }
            return describe(pick, pick.score.coerceAtMost(1.0))
        }

        /** Runnable "did you mean" choices for a sentence nothing acted on. */
        fun suggestions(text: String): List<Interpretation> {
            val m = matcher ?: return emptyList()
            return m.understand(text, prior = habits.priorFor(text)).suggestions(4)
                .filter { IraqiIntentCommand.canRun(it.id, m.entityText(it.id, it.slot)) }
                .take(3)
                .map { describe(it, it.score) }
        }

        fun remember(phrase: String, intentId: String) = habits.record(phrase, intentId, pin = true)

        /**
         * Choices to offer *before* running anything, when the sentence is in doubt: no
         * shortcut, app search, smart command or remembered phrase claims it, and the
         * intent engine has two or more close readings (or only a weak one). Empty when
         * the meaning is clear, so clear commands never get an extra question.
         */
        fun doubts(text: String): List<Interpretation> {
            val q = text.trim()
            val m = matcher ?: return emptyList()
            if (q.isEmpty() || habits.rememberedIntent(q) != null) return emptyList()
            val meaning = interpret(q) ?: return suggestions(q)
            // Something sure claims it (shortcut, search, call, alarm, a confident intent).
            if (meaning.score >= CLEAR) return emptyList()
            val result = m.understand(q, prior = habits.priorFor(q))
            if (result.confident != null) return emptyList()
            return suggestions(q)
        }

        private fun describe(c: IntentEngine.Candidate, score: Double): Interpretation {
            val m = matcher
            val label = c.label.ifBlank { m?.intent(c.id)?.canonical.orEmpty() }
            val entity = m?.entityText(c.id, c.slot) ?: c.slot
            val detail = when (c.id) {
                "SET_ALARM" -> IraqiEntityParsers.parseAlarmTime(entity)?.let { (h, min) -> formatTime(h, min) } ?: c.slot
                "SET_TIMER" -> IraqiEntityParsers.parseDurationSeconds(entity)?.let(::formatDuration) ?: c.slot
                else -> c.slot
            }
            return Interpretation(label, detail, score, c.id, entity)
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

    /** At or above this, an interpretation runs without asking. */
    private const val CLEAR = 0.74

    private fun formatTime(hour: Int, minute: Int): String =
        LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

    private fun formatDuration(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return if (m > 0) String.format(Locale.getDefault(), "%d:%02d", m, s) else String.format(Locale.getDefault(), "0:%02d", s)
    }
}
