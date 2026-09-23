package com.shortcutalter.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.shortcutalter.core.engine.UserInteraction
import kotlinx.coroutines.channels.Channel

/** What [ComposeUserInteraction] is currently waiting on; null means no dialog is shown. */
sealed interface PendingPrompt {
    data class Result(val title: String, val text: String, val ack: Channel<Unit>) : PendingPrompt
    data class Ask(val prompt: String, val default: String, val reply: Channel<String?>) : PendingPrompt
    data class Choose(val prompt: String, val items: List<String>, val reply: Channel<Int?>) : PendingPrompt
}

/**
 * Bridges the suspending [UserInteraction] port to Compose state: each call posts a
 * [PendingPrompt] and suspends on a [Channel] until [RunPromptHost] resolves it from the UI thread.
 */
class ComposeUserInteraction : UserInteraction {
    var pending by mutableStateOf<PendingPrompt?>(null)
        private set

    override suspend fun showResult(title: String, text: String) {
        val ack = Channel<Unit>()
        pending = PendingPrompt.Result(title, text, ack)
        ack.receive()
        pending = null
    }

    override suspend fun askForInput(prompt: String, defaultValue: String): String? {
        val reply = Channel<String?>()
        pending = PendingPrompt.Ask(prompt, defaultValue, reply)
        return reply.receive().also { pending = null }
    }

    override suspend fun chooseFromList(prompt: String, items: List<String>): Int? {
        val reply = Channel<Int?>()
        pending = PendingPrompt.Choose(prompt, items, reply)
        return reply.receive().also { pending = null }
    }
}

/** Renders whatever [interaction] is currently waiting on, if anything. */
@Composable
fun RunPromptHost(interaction: ComposeUserInteraction) {
    when (val prompt = interaction.pending) {
        null -> Unit
        is PendingPrompt.Result -> Dialog(onDismissRequest = {}) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(24.dp)) {
                    Text(prompt.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(prompt.text)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { prompt.ack.trySend(Unit) }, modifier = Modifier.align(Alignment.End)) { Text("OK") }
                }
            }
        }

        is PendingPrompt.Ask -> {
            var text by remember(prompt) { mutableStateOf(prompt.default) }
            AlertDialog(
                onDismissRequest = { prompt.reply.trySend(null) },
                title = { Text(prompt.prompt) },
                text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = { prompt.reply.trySend(text) }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { prompt.reply.trySend(null) }) { Text("Cancel") } },
            )
        }

        is PendingPrompt.Choose -> AlertDialog(
            onDismissRequest = { prompt.reply.trySend(null) },
            title = { Text(prompt.prompt.ifBlank { "Choose" }) },
            text = {
                Column {
                    prompt.items.forEachIndexed { i, item ->
                        TextButton(onClick = { prompt.reply.trySend(i) }) { Text(item) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { prompt.reply.trySend(null) }) { Text("Cancel") } },
        )
    }
}
