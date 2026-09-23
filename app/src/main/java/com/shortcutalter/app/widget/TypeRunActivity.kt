package com.shortcutalter.app.widget

import android.content.Intent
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
import com.shortcutalter.app.trigger.QuickRunReceiver
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme

/**
 * The "Type" half of [FloatingButtonService]'s bubble (the "Say" half goes straight to
 * [VoiceRunActivity]) — a small dialog over whatever was on screen (translucent window
 * theme in the manifest) rather than a full page, since the bubble that opened it is
 * meant to feel like a system overlay, not a trip into the app itself. Submits exactly
 * like [QuickRunNotification]'s RemoteInput reply does, through the same
 * [QuickRunReceiver], so match/run/queue-for-unlock behaves identically either way.
 */
class TypeRunActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShortcutAlterTheme {
                var text by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { finish() },
                    title = { Text("Run a shortcut") },
                    text = {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            singleLine = true,
                            label = { Text("Shortcut name") },
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (text.isNotBlank()) {
                                sendBroadcast(Intent(this, QuickRunReceiver::class.java).putExtra(QuickRunReceiver.EXTRA_QUERY, text))
                            }
                            finish()
                        }) { Text("Run") }
                    },
                    dismissButton = { TextButton(onClick = { finish() }) { Text("Cancel") } },
                )
            }
        }
    }
}
