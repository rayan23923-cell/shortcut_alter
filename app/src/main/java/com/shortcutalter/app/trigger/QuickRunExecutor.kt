package com.shortcutalter.app.trigger

import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value

/**
 * Shared match-then-run-or-queue logic behind both [QuickRunReceiver] (a notification's
 * RemoteInput reply) and `VoiceRunActivity` (a spoken query) — matches [query] against the
 * whole shortcut library with [QuickRunMatcher], then runs it immediately if the device is
 * unlocked or queues it for [UnlockPendingRunReceiver] if locked, exactly like the app's own
 * "never run anything sight-unseen on a locked screen" rule already required. When nothing
 * in the library matches, [SmartCommand] gets a turn (arithmetic, "call so-and-so"...)
 * before this gives up as [QuickRunOutcome.NoMatch] — same fallback order [QuickRunReceiver]
 * used before this was pulled out of it, so the voice UI can react to the actual
 * [QuickRunOutcome] instead of firing a broadcast and hoping — Siri-style feedback needs to
 * *know* whether it ran.
 */
object QuickRunExecutor {
    suspend fun execute(context: Context, query: String): QuickRunOutcome {
        val container = (context.applicationContext as ShortcutAlterApp).container
        val fuzzySensitivity = QuickRunStore(context).fuzzySensitivity
        val enabledPacks = VoiceLanguageStore(context).enabledCodes
        val shortcut = QuickRunMatcher.match(query, container.repository.shortcuts.value, fuzzySensitivity, enabledPacks)
            ?: return if (SmartCommand.tryHandle(context, query)) QuickRunOutcome.SmartHandled else QuickRunOutcome.NoMatch

        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            QuickRunStore(context).setPending(shortcut.id)
            return QuickRunOutcome.QueuedForUnlock(shortcut)
        }

        container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
        return QuickRunOutcome.Ran(shortcut)
    }
}
