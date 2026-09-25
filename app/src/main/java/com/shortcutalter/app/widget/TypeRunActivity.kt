package com.shortcutalter.app.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.trigger.QuickRunExecutor
import com.shortcutalter.app.trigger.QuickRunOutcome
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import kotlinx.coroutines.launch

/**
 * The "Type" half of [FloatingButtonService]'s bubble (the "Say" half goes to
 * [VoiceRunActivity]) — a small dialog over whatever was on screen (translucent window
 * theme in the manifest) rather than a full page.
 *
 * Runs the query through the same [QuickRunExecutor] [VoiceRunActivity] uses, and — just as
 * importantly — **stays alive until that finishes**, the same way [VoiceRunActivity] already
 * does. This used to fire a broadcast to [com.shortcutalter.app.trigger.QuickRunReceiver] and
 * call [finish] immediately after, which is exactly what broke any action needing to open
 * another app ("set an alarm" opening the Clock app, "call Ahmed" opening the dialer):
 * `startActivity()` from a process with no visible window of its own gets silently swallowed
 * by Android's background-activity-launch restrictions, and by the time
 * [QuickRunExecutor]'s coroutine actually got there, this activity — the only thing keeping
 * the app "visible" — had already finished. Holding it open until the result is known keeps
 * the app visible for exactly as long as that matters.
 */
class TypeRunActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShortcutAlterTheme {
                var text by remember { mutableStateOf("") }
                var running by remember { mutableStateOf(false) }
                AlertDialog(
                    onDismissRequest = { if (!running) finish() },
                    title = { Text("Run a shortcut") },
                    text = {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            singleLine = true,
                            label = { Text("Shortcut name") },
                            enabled = !running,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !running,
                            onClick = {
                                if (text.isBlank()) {
                                    finish()
                                    return@TextButton
                                }
                                running = true
                                lifecycleScope.launch {
                                    val outcome = QuickRunExecutor.execute(this@TypeRunActivity, text)
                                    // Mirrors QuickRunReceiver's own notification text exactly, so the
                                    // always-on Quick Run notification reads the same regardless of
                                    // whether this run started from typing, voice, or the notification's
                                    // own reply — SmartHandled posts nothing, same as there.
                                    val message = when (outcome) {
                                        is QuickRunOutcome.Ran -> "Ran \"${outcome.shortcut.name}\""
                                        is QuickRunOutcome.QueuedForUnlock ->
                                            "Will run \"${outcome.shortcut.name}\" once you unlock"
                                        QuickRunOutcome.SmartHandled -> null
                                        QuickRunOutcome.NoMatch -> "No single shortcut matches \"$text\""
                                        is QuickRunOutcome.Blocked -> outcome.message
                                    }
                                    if (message != null) QuickRunNotification.post(this@TypeRunActivity, message)
                                    finish()
                                }
                            },
                        ) { Text("Run") }
                    },
                    dismissButton = { TextButton(enabled = !running, onClick = { finish() }) { Text("Cancel") } },
                )
            }
        }
    }
}
