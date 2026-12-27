package com.shortcutalter.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter
import com.shortcutalter.app.R
import com.shortcutalter.core.engine.UserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.channels.Channel
import com.shortcutalter.app.ui.theme.Icon

/** What [ComposeUserInteraction] is currently waiting on; null means no dialog is shown. */
sealed interface PendingPrompt {
    data class Result(val title: String, val value: Value, val ack: Channel<Unit>) : PendingPrompt
    data class Ask(val prompt: String, val default: String, val reply: Channel<String?>) : PendingPrompt
    data class Choose(val prompt: String, val items: List<String>, val reply: Channel<Int?>) : PendingPrompt
    data class Confirm(val title: String, val detail: String, val reply: Channel<Boolean>) : PendingPrompt
}

/**
 * Bridges the suspending [UserInteraction] port to Compose state: each call posts a
 * [PendingPrompt] and suspends on a [Channel] until [RunPromptHost] resolves it from the UI thread.
 */
class ComposeUserInteraction : UserInteraction {
    var pending by mutableStateOf<PendingPrompt?>(null)
        private set

    override suspend fun showResult(title: String, value: Value) {
        val ack = Channel<Unit>()
        pending = PendingPrompt.Result(title, value, ack)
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

    override suspend fun confirm(title: String, detail: String): Boolean {
        val reply = Channel<Boolean>()
        pending = PendingPrompt.Confirm(title, detail, reply)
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
                    ValueContent(prompt.value)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { prompt.ack.trySend(Unit) }, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.common_ok)) }
                }
            }
        }

        is PendingPrompt.Ask -> {
            var text by remember(prompt) { mutableStateOf(prompt.default) }
            AlertDialog(
                onDismissRequest = { prompt.reply.trySend(null) },
                title = { Text(prompt.prompt) },
                text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = { prompt.reply.trySend(text) }) { Text(stringResource(R.string.common_ok)) } },
                dismissButton = { TextButton(onClick = { prompt.reply.trySend(null) }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }

        is PendingPrompt.Choose -> AlertDialog(
            onDismissRequest = { prompt.reply.trySend(null) },
            title = { Text(prompt.prompt.ifBlank { stringResource(R.string.run_choose_default) }) },
            text = {
                Column {
                    prompt.items.forEachIndexed { i, item ->
                        TextButton(onClick = { prompt.reply.trySend(i) }) { Text(item) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { prompt.reply.trySend(null) }) { Text(stringResource(R.string.common_cancel)) } },
        )

        is PendingPrompt.Confirm -> AlertDialog(
            onDismissRequest = { prompt.reply.trySend(false) },
            title = { Text(prompt.title) },
            text = { Text(prompt.detail) },
            confirmButton = { TextButton(onClick = { prompt.reply.trySend(true) }) { Text(stringResource(R.string.run_yes)) } },
            dismissButton = { TextButton(onClick = { prompt.reply.trySend(false) }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun ValueContent(value: Value) {
    when (value) {
        is Value.Image -> Image(
            painter = rememberAsyncImagePainter(value.uri),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(240.dp),
        )
        else -> Text(value.asText())
    }
}

/**
 * Shown automatically after a shortcut finishes running with a non-empty output —
 * iOS Shortcuts always surfaces the last action's result this way when you run a
 * shortcut from its list, not only when the shortcut itself has an explicit "Show
 * Result" step; without this, a successful run of (say) just "Get Current Weather"
 * looked indistinguishable from nothing having happened at all.
 */
@Composable
fun RunResultDialog(value: Value, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.run_result)) },
        text = { ValueContent(value) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_ok)) } },
    )
}

/**
 * The same "show the result" moment as [RunResultDialog], but as a card floating
 * over the screen it's called from instead of a blocking modal dialog — for the
 * editor specifically, where running a shortcut is a quick "try it" while still
 * looking at its steps, the same way tapping play in iOS Shortcuts' own editor
 * drops the result in as a banner over the step list rather than a full dialog.
 */
@Composable
fun ResultBanner(value: Value, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.run_result), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                ValueContent(value)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, stringResource(R.string.run_dismiss)) }
        }
    }
}
