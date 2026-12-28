package com.shortcutalter.app.brain

import android.app.Activity
import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.nlu.ContextualSearchCommand
import com.shortcutalter.app.nlu.IraqiIntentCommand
import com.shortcutalter.app.nlu.VoiceHabits
import com.shortcutalter.app.trigger.QuickRunOutcome
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.SmartCommand
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.voice.AppSearchCommand
import com.shortcutalter.core.voice.SearchApp

/**
 * Carries out a [Decision]. The only place a brain decision touches the phone, so
 * locked-screen rules, learning and habit counting live here once.
 */
object Actuator {
    suspend fun run(context: Context, utterance: String, decision: Decision): QuickRunOutcome = when (decision) {
        is Decision.Blocked -> QuickRunOutcome.Blocked(decision.message)
        is Decision.Ask -> QuickRunOutcome.NoMatch
        // Not a command: a question for the user's AI key, if they set one (see AiAnswer).
        Decision.Nothing -> askAi(context, utterance)?.let { QuickRunOutcome.Answered(it) } ?: QuickRunOutcome.NoMatch
        is Decision.Run -> runProposal(context, utterance, decision.proposal)
    }

    private suspend fun askAi(context: Context, utterance: String): String? {
        if (!com.shortcutalter.app.ai.AiBrainSettings.enabled(context)) return null
        return (context.applicationContext as? ShortcutAlterApp)?.container?.aiAnswer?.answer(utterance)
    }

    suspend fun runProposal(context: Context, utterance: String, p: Proposal): QuickRunOutcome {
        val outcome = carryOut(context, utterance, p)
        if (outcome != QuickRunOutcome.NoMatch && outcome !is QuickRunOutcome.Blocked) ConversationMemory.remember(p)
        return outcome
    }

    private suspend fun carryOut(context: Context, utterance: String, p: Proposal): QuickRunOutcome {
        // A question is answered out loud, nothing to run (and nothing private to unlock for).
        Answers.answer(context, p)?.let { text ->
            if (p.target is Target.Intent) VoiceHabits(context).record(utterance, (p.target as Target.Intent).id, pin = p.source == Source.REMEMBERED)
            return QuickRunOutcome.Answered(text)
        }
        // Locked phone: harmless switches run as they are; the rest asks for the unlock
        // first, on screen, and goes on once it's given (see LockScreenPolicy).
        if (LockScreenPolicy.isLocked(context) && !LockScreenPolicy.allowedLocked(p) { savedSteps(context, it) }) {
            val activity = context as? Activity
            if (activity != null && !LockScreenPolicy.requestUnlock(activity)) {
                return QuickRunOutcome.Blocked(context.getString(R.string.voice_unlock_needed))
            }
        }
        return when (val t = p.target) {
            is Target.Shortcut -> runShortcut(context, utterance, t.id, learn = p.source != Source.SHORTCUT_LOOSE)
            is Target.Intent -> {
                val ok = if (t.fromAi) IraqiIntentCommand.runFromAi(context, t.id, t.entity) else IraqiIntentCommand.run(context, t.id, t.entity)
                if (ok) {
                    VoiceHabits(context).record(utterance, t.id, pin = p.source == Source.REMEMBERED)
                    QuickRunOutcome.SmartHandled
                } else {
                    QuickRunOutcome.NoMatch
                }
            }
            is Target.AppSearch -> {
                val app = runCatching { SearchApp.valueOf(t.app) }.getOrNull() ?: return QuickRunOutcome.NoMatch
                if (ContextualSearchCommand.launch(context, AppSearchCommand(app, t.query, t.navigate))) QuickRunOutcome.SmartHandled else QuickRunOutcome.NoMatch
            }
            is Target.Design -> if (t.kind != DesignKind.WIDGET) {
                context.startActivity(com.shortcutalter.app.MainActivity.sayIntent(context, t.request))
                QuickRunOutcome.Answered(context.getString(R.string.speak_opened))
            } else {
                context.startActivity(com.shortcutalter.app.gemini.GeminiActivity.designIntent(context, t.request))
                val hasKey = (context.applicationContext as ShortcutAlterApp).container.aiSettingsStore.geminiApiKey.isNotBlank()
                QuickRunOutcome.Answered(context.getString(if (hasKey) R.string.gemini_voice_designing else R.string.gemini_voice_opened))
            }
            is Target.Smart -> if (SmartCommand.tryHandle(context, utterance)) QuickRunOutcome.SmartHandled else QuickRunOutcome.NoMatch
        }
    }

    /** Runs a saved shortcut (or queues it while locked). [learn]: remember these words for
     * it; never for a loose spelling match, so a wrong guess can't stick. */
    private suspend fun runShortcut(context: Context, utterance: String, id: String, learn: Boolean): QuickRunOutcome {
        val container = (context.applicationContext as ShortcutAlterApp).container
        val shortcut = container.repository.shortcuts.value.firstOrNull { it.id == id } ?: return QuickRunOutcome.NoMatch
        if (learn) QuickRunStore(context).learn(QuickRunStore.phraseKey(utterance), shortcut.id)
        if (LockScreenPolicy.isLocked(context) && !LockScreenPolicy.stepsAllowed(shortcut.actions)) {
            QuickRunStore(context).setPending(shortcut.id)
            return QuickRunOutcome.QueuedForUnlock(shortcut)
        }
        container.recentRunsStore.recordRun(shortcut.id)
        container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
        return QuickRunOutcome.Ran(shortcut)
    }

    private fun savedSteps(context: Context, id: String) =
        (context.applicationContext as ShortcutAlterApp).container.repository.shortcuts.value.firstOrNull { it.id == id }?.actions
}
