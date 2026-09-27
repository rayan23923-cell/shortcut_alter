package com.shortcutalter.app.trigger

import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.nlu.IraqiIntentCommand
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value

/**
 * Shared match-then-run-or-queue logic behind both [QuickRunReceiver] (a notification's
 * RemoteInput reply) and `VoiceRunActivity` (a spoken query) — matches [query] against the
 * whole shortcut library with [QuickRunMatcher], then runs it immediately if the device is
 * unlocked or queues it for [UnlockPendingRunReceiver] if locked, exactly like the app's own
 * "never run anything sight-unseen on a locked screen" rule already required. When nothing
 * in the library matches, [SmartCommand] gets a turn (arithmetic, "call so-and-so"...), then
 * [com.shortcutalter.app.nlu.IraqiIntentCommand] (Phase 11 of docs/SMART_AI_PLAN.md — the
 * ~94-intent Iraqi Arabic catalog built in `data/iraqi_normalizer/`, e.g. "افتح الكاميرا"/
 * "سويلي منبه الساعة تسعة الصبح") gets the next turn, then — only if that also finds nothing
 * — [com.shortcutalter.app.ai.AiCommandFallback] (Phase 8 of docs/SMART_AI_PLAN.md) gets a
 * last try at resolving dialect speech no registered
 * [com.shortcutalter.app.voice.VoiceLanguagePack] covers, before this gives up as
 * [QuickRunOutcome.NoMatch] — same fallback order [QuickRunReceiver] used before this was
 * pulled out of it, so the voice UI can react to the actual [QuickRunOutcome] instead of
 * firing a broadcast and hoping — Siri-style feedback needs to *know* whether it ran.
 *
 * Before any of that, [ProfanityFilter] gets first look at [query] — profanity never even
 * reaches the fuzzy matcher, since that's exactly the kind of input that could accidentally
 * fuzzy-match some unrelated shortcut.
 */
object QuickRunExecutor {
    suspend fun execute(context: Context, query: String): QuickRunOutcome {
        if (ProfanityFilter.isProfane(query)) return QuickRunOutcome.Blocked(ProfanityFilter.randomExcuse(query))

        val container = (context.applicationContext as ShortcutAlterApp).container
        val fuzzySensitivity = QuickRunStore(context).fuzzySensitivity
        val enabledPacks = VoiceLanguageStore(context).enabledCodes
        // A disabled shortcut stays in the library (editable, still shown) but is treated
        // as if it didn't exist for voice/typed matching — same "no match" a misspoken
        // name gets, rather than a confusing "found it but it's disabled" run failure.
        val shortcuts = container.repository.shortcuts.value.filter { it.enabled }

        val shortcut = QuickRunMatcher.match(query, shortcuts, fuzzySensitivity, enabledPacks) ?: run {
            val smart = SmartCommand.tryHandle(context, query)
            if (smart is QuickCommandResult.Matched) return QuickRunOutcome.SmartHandled(smart.resultText)
            val iraqi = IraqiIntentCommand.tryHandle(context, query)
            if (iraqi is QuickCommandResult.Matched) return QuickRunOutcome.SmartHandled(iraqi.resultText)
            val aiMatchedName = container.aiCommandFallback.resolve(query, shortcuts.map { it.name })
            shortcuts.firstOrNull { it.name.equals(aiMatchedName, ignoreCase = true) }
        } ?: return QuickRunOutcome.NoMatch

        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            QuickRunStore(context).setPending(shortcut.id)
            return QuickRunOutcome.QueuedForUnlock(shortcut)
        }

        container.recentRunsStore.recordRun(shortcut.id)
        val result = container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
        // Same "a non-empty result is worth surfacing even with no explicit Show Result
        // step" rule the editor's RunResultDialog already applies — otherwise a shortcut
        // like "Get Current Weather" run by voice reads as nothing happened at all.
        val resultText = (result as? RunResult.Success)?.output?.takeIf { !it.isEmpty() }?.asText()?.takeIf { it.isNotBlank() }
        return QuickRunOutcome.Ran(shortcut, resultText)
    }
}
