package com.shortcutalter.app.ui.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.nlu.VoicePipelineLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Browses [VoicePipelineLog]'s on-device command log (text only — see its own doc comment)
 * and lets the user mark each entry صح/غلط, so a week of normal use turns into the same
 * "which commands actually fail, and how" signal the ASR-calibration effort needs, without
 * a dedicated recording session. Purely a viewer/editor over that log — it doesn't change
 * whether logging happens (see [com.shortcutalter.app.ui.settings.SettingsScreen]'s own
 * toggle for that).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCommandLogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<VoicePipelineLog.Entry>>(emptyList()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    suspend fun reload() {
        entries = withContext(Dispatchers.IO) { VoicePipelineLog.readEntries(context) }
    }
    LaunchedEffect(Unit) { reload() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.voice_command_log_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    IconButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Default.Delete, stringResource(R.string.voice_command_log_clear))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                stringResource(R.string.voice_command_log_count, entries.size),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (entries.isEmpty()) {
                Text(
                    stringResource(R.string.voice_command_log_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(entries, key = { it.id }) { entry ->
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(entry.rawTranscript, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.voice_command_log_normalized, entry.normalizedText),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                entry.intentId?.let {
                                    stringResource(R.string.voice_command_log_intent, it, entry.confidence ?: 0.0)
                                } ?: stringResource(R.string.voice_command_log_no_match),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            entry.resultText?.let {
                                Text(
                                    stringResource(R.string.voice_command_log_result, it),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                IconButton(onClick = {
                                    VoicePipelineLog.setCorrect(context, entry.id, true)
                                    entries = entries.map { if (it.id == entry.id) it.copy(correct = true) else it }
                                }) {
                                    Icon(
                                        Icons.Default.Check,
                                        stringResource(R.string.voice_command_log_mark_correct),
                                        tint = if (entry.correct == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = {
                                    VoicePipelineLog.setCorrect(context, entry.id, false)
                                    entries = entries.map { if (it.id == entry.id) it.copy(correct = false) else it }
                                }) {
                                    Icon(
                                        Icons.Default.Close,
                                        stringResource(R.string.voice_command_log_mark_wrong),
                                        tint = if (entry.correct == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.voice_command_log_clear)) },
            text = { Text(stringResource(R.string.voice_command_log_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    VoicePipelineLog.clearLog(context)
                    entries = emptyList()
                    showClearConfirm = false
                }) { Text(stringResource(R.string.voice_command_log_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}
