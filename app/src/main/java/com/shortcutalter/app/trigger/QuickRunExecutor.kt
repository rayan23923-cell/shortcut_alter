package com.shortcutalter.app.trigger

import kotlinx.coroutines.flow.first
import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.nlu.ContextualSearchCommand
import com.shortcutalter.app.nlu.IraqiIntentCommand
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.nlu.ShortcutMeaningGuard
import com.shortcutalter.app.widget.HeadlessUserInteraction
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
        val shortcuts = container.repository.shortcuts.value.filter { it.enabled }

        // "افتح يوتيوب على الصيصان": an app plus what to find in it goes straight to that
        // app's search, before fuzzy shortcut matching could grab just the app name.
        val contextual = ContextualSearchCommand.parse(query)
        if (contextual != null && contextual.query.isNotBlank() &&
            ContextualSearchCommand.launch(context, contextual)
        ) return QuickRunOutcome.SmartHandled

        val store = QuickRunStore(context)
        val phraseKey = QuickRunStore.phraseKey(query)
        val usage = runCatching { container.recentRunsStore.runCounts.first() }.getOrDefault(emptyMap())
        // A phrase said before that ran a shortcut goes straight to it.
        val learned = store.learnedShortcutId(phraseKey)?.let { id -> shortcuts.firstOrNull { it.id == id } }
        // A shortcut found only loosely (spelling, part of a name) must not override a
        // sentence that clearly means another command ("نزل الصوت" vs "ارفع الصوت").
        val found = QuickRunMatcher.matchDetailed(query, shortcuts, fuzzySensitivity, enabledPacks, usage)
            ?.takeIf { f ->
                f.exact || runCatching {
                    !ShortcutMeaningGuard.conflicts(IraqiIntentMatcher.load(context), query, f.shortcut)
                }.getOrDefault(true)
            }?.shortcut
        val shortcut = learned ?: found ?: run {
            if (SmartCommand.tryHandle(context, query)) return QuickRunOutcome.SmartHandled
            if (contextual != null && ContextualSearchCommand.launch(context, contextual)) return QuickRunOutcome.SmartHandled
            if (IraqiIntentCommand.tryHandle(context, query)) return QuickRunOutcome.SmartHandled
            val aiMatchedName = container.aiCommandFallback.resolve(query, shortcuts.map { it.name })
            shortcuts.firstOrNull { it.name.equals(aiMatchedName, ignoreCase = true) }
        } ?: return QuickRunOutcome.NoMatch

        store.learn(phraseKey, shortcut.id)

        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            QuickRunStore(context).setPending(shortcut.id)
            return QuickRunOutcome.QueuedForUnlock(shortcut)
        }

        container.recentRunsStore.recordRun(shortcut.id)
        container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
        return QuickRunOutcome.Ran(shortcut)
    }
}
