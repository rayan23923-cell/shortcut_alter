package com.shortcutalter.app.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shortcutalter.app.R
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
                // A RemoteInput reply keeps spinning until the notification is posted again,
                // so always re-post: first right away, then with the outcome (or a plain
                // "done" when the command gave its own feedback, e.g. the torch).
                QuickRunNotification.post(context, context.getString(R.string.quickrun_running, query))
                val outcome = kotlinx.coroutines.withTimeoutOrNull(9_000) { QuickRunExecutor.execute(context, query) }
                val text = outcome?.notificationText(context, query) ?: context.getString(R.string.quickrun_done, query)
                QuickRunNotification.post(context, text)
            } catch (e: Exception) {
                QuickRunNotification.post(context, context.getString(R.string.quickrun_done, query))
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
