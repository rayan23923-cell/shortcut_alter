package com.shortcutalter.app.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.shortcutalter.app.widget.QuickRunNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles a shortcut name typed into [QuickRunNotification]'s [RemoteInput] (or spoken via
 * [com.shortcutalter.app.widget.VoiceRunActivity], which forwards the recognized text here
 * via [EXTRA_QUERY] the same way) — delegates the actual matching, [SmartCommand] fallback,
 * and running to [QuickRunExecutor] (shared with the voice UI) and posts the outcome to the
 * notification, since a RemoteInput reply has no other visible result.
 */
class QuickRunReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val query = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(QuickRunNotification.REMOTE_INPUT_KEY)?.toString()
            ?: intent.getStringExtra(EXTRA_QUERY)
            ?: return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (val outcome = QuickRunExecutor.execute(context, query)) {
                    is QuickRunOutcome.Ran -> QuickRunNotification.post(context, "Ran \"${outcome.shortcut.name}\"")
                    is QuickRunOutcome.QueuedForUnlock ->
                        QuickRunNotification.post(context, "Will run \"${outcome.shortcut.name}\" once you unlock")
                    // SmartCommand already gave its own feedback (the ephemeral shortcut's
                    // "Show Result" step, or its own "unlock first" notice) — nothing more to post.
                    QuickRunOutcome.SmartHandled -> {}
                    QuickRunOutcome.NoMatch -> QuickRunNotification.post(context, "No single shortcut matches \"$query\"")
                    is QuickRunOutcome.Blocked -> QuickRunNotification.post(context, outcome.message)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        /** Used by [com.shortcutalter.app.widget.VoiceRunActivity] to hand off recognized speech. */
        const val EXTRA_QUERY = "query"
    }
}
