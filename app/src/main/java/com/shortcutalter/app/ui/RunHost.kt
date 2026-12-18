package com.shortcutalter.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.shortcutalter.app.R
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.UserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.channels.Channel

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
        is PendingPrompt.Result -> ResultDialog(
            // :core's "Show Result" step passes the untranslated default title.
            title = prompt.title.takeUnless { it.isBlank() || it == "Result" } ?: stringResource(R.string.run_result),
            value = prompt.value,
            onDismiss = { prompt.ack.trySend(Unit) },
        )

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
private fun ValueContent(value: Value, modifier: Modifier = Modifier) {
    when {
        value is Value.Image -> Image(
            painter = rememberAsyncImagePainter(value.uri),
            contentDescription = null,
            modifier = modifier.fillMaxWidth().heightIn(max = 280.dp),
        )
        value.isBlankResult() -> Text(
            stringResource(R.string.run_result_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        // Selectable and scrollable, so part of a long answer can be picked out and copied.
        else -> SelectionContainer(modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            Text(value.asText(), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The one place a run's result is turned into something to copy, share or open. */
private object ResultActions {
    fun copy(context: Context, value: Value) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.run_result), value.asText()))
        // Android 13+ shows its own "copied" confirmation; a toast on top would say it twice.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.run_result_copied, Toast.LENGTH_SHORT).show()
        }
    }

    fun share(context: Context, value: Value) {
        val send = Intent(Intent.ACTION_SEND).apply {
            if (value is Value.Image) {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, Uri.parse(value.uri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, value.asText())
            }
        }
        runCatching { context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** A link, phone number, map or e-mail address the result can be opened as, if it is just one of those. */
    fun openTarget(value: Value): Uri? {
        if (value !is Value.Text) return null
        val text = value.text.trim()
        if (text.isEmpty() || text.contains('\n')) return null
        return when {
            text.startsWith("http://") || text.startsWith("https://") -> Uri.parse(text)
            text.startsWith("geo:") || text.startsWith("tel:") || text.startsWith("mailto:") -> Uri.parse(text)
            Patterns.EMAIL_ADDRESS.matcher(text).matches() -> Uri.parse("mailto:$text")
            else -> null
        }
    }

    fun open(context: Context, uri: Uri) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(context, R.string.run_result_cant_open, Toast.LENGTH_SHORT).show() }
    }
}

/** Copy / share / open buttons under a result; nothing to act on for a blank one. */
@Composable
private fun ResultActionRow(value: Value, modifier: Modifier = Modifier) {
    if (value.isBlankResult()) return
    val context = LocalContext.current
    val openUri = remember(value) { ResultActions.openTarget(value) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (value !is Value.Image) {
            AssistChip(
                onClick = { ResultActions.copy(context, value) },
                label = { Text(stringResource(R.string.run_result_copy)) },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp)) },
            )
        }
        AssistChip(
            onClick = { ResultActions.share(context, value) },
            label = { Text(stringResource(R.string.common_share)) },
            leadingIcon = { Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)) },
        )
        if (openUri != null) {
            AssistChip(
                onClick = { ResultActions.open(context, openUri) },
                label = { Text(stringResource(R.string.run_result_open)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp)) },
            )
        }
    }
}

/** The result card used both by a "Show Result" step mid-run and after a run ends. */
@Composable
private fun ResultDialog(title: String, value: Value, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                ValueContent(value)
                ResultActionRow(value, Modifier.padding(top = 16.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.run_result_done)) } },
    )
}

/**
 * Shown automatically after a shortcut finishes running with something worth showing —
 * iOS Shortcuts always surfaces the last action's result this way when you run a
 * shortcut from its list, not only when the shortcut itself has an explicit "Show
 * Result" step; without this, a successful run of (say) just "Get Current Weather"
 * looked indistinguishable from nothing having happened at all.
 */
@Composable
fun RunResultDialog(value: Value, onDismiss: () -> Unit) {
    ResultDialog(stringResource(R.string.run_result), value, onDismiss)
}

/**
 * Everything a screen shows once a run ends, in one place so every screen behaves the same:
 * - a result worth showing gets the result dialog (copy / share / open);
 * - a result the run's own "Show Result" step already showed is not shown a second time;
 * - a blank result gets a short "done" toast instead of an empty dialog;
 * - a failure gets the error dialog; a cancelled run gets nothing.
 */
@Composable
fun RunOutcomeHost(outcome: RunResult, onDismiss: () -> Unit) {
    val context = LocalContext.current
    when (outcome) {
        is RunResult.Success -> {
            val shown = outcome.presentableOutput
            if (shown != null) {
                RunResultDialog(shown, onDismiss)
            } else {
                LaunchedEffect(outcome) {
                    if (!outcome.alreadyShown) Toast.makeText(context, R.string.run_result_done_toast, Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }
        }
        is RunResult.Failure -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.home_shortcut_failed)) },
            text = { Text(outcome.message) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_ok)) } },
        )
        RunResult.Cancelled -> LaunchedEffect(outcome) { onDismiss() }
    }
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
                ValueContent(value, Modifier.heightIn(max = 200.dp))
                ResultActionRow(value, Modifier.padding(top = 8.dp))
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, stringResource(R.string.run_dismiss)) }
        }
    }
}
