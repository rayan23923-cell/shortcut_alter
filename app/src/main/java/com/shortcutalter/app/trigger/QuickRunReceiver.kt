package com.shortcutalter.app.trigger

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.QuickRunNotification
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles a shortcut name typed into [QuickRunNotification]'s [RemoteInput] (or spoken via
 * [com.shortcutalter.app.widget.VoiceRunActivity], which forwards the recognized text here
 * via [EXTRA_QUERY] the same way). Matches it with [QuickRunMatcher] against the whole
 * library, then: unlocked -> runs it now; locked -> queues it for
 * [UnlockPendingRunReceiver] instead of running anything sight-unseen on a locked screen.
 * Either way the notification is updated to say what happened, since a RemoteInput reply
 * has no other visible result. When nothing in the library matches, [SmartCommand] gets a
 * turn before giving up — a saved shortcut with a colliding name always wins over it, since
 * this only runs once [QuickRunMatcher] has already come back empty.
 */
class QuickRunReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val query = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(QuickRunNotification.REMOTE_INPUT_KEY)?.toString()
            ?: intent.getStringExtra(EXTRA_QUERY)
            ?: return

        val container = (context.applicationContext as ShortcutAlterApp).container
        val shortcut = QuickRunMatcher.match(query, container.repository.shortcuts.value)
        if (shortcut == null) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    if (!SmartCommand.tryHandle(context, query)) {
                        QuickRunNotification.post(context, "No single shortcut matches \"$query\"")
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            QuickRunStore(context).setPending(shortcut.id)
            QuickRunNotification.post(context, "Will run \"${shortcut.name}\" once you unlock")
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
                QuickRunNotification.post(context, "Ran \"${shortcut.name}\"")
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
