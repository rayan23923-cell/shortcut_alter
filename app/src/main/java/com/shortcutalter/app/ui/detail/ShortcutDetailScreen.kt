package com.shortcutalter.app.ui.detail

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.RunResultDialog
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.widget.TileSlotActivity
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.app.ui.theme.Icon

/**
 * UI Redesign Phase و (docs/UI_REDESIGN_PLAN.md) — the "view/run" screen a shortcut card
 * opens now, separate from the editor: icon, name, voice phrase, its action list (read-only,
 * by title — chaining into the editor for actual edits), a Run button, and Delete/Edit/Share.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutDetailScreen(
    viewModel: ShortcutDetailViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val shortcut by viewModel.shortcut.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        val current = shortcut
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.detail_deleted), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(24.dp))
                ShortcutGlyphBadge(current, size = 88.dp)
                Spacer(Modifier.height(16.dp))
                Text(current.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                current.voicePhrase?.let { phrase ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "\"$phrase\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(24.dp))

                if (current.voicePhrases.isNotEmpty() || viewModel.canGeneratePhrases) {
                    VoicePhrasesCard(
                        phrases = current.voicePhrases,
                        canGenerate = viewModel.canGeneratePhrases,
                        generating = viewModel.generatingPhrases,
                        onGenerate = viewModel::generatePhrases,
                    )
                    Spacer(Modifier.height(16.dp))
                }

                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.detail_actions_header), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    if (current.actions.isEmpty()) {
                        Text(stringResource(R.string.detail_no_actions), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        val context = LocalContext.current
                        current.actions.forEachIndexed { index, step ->
                            val title = viewModel.actionRegistry.definition(step.type)?.localizedTitle(context) ?: step.type
                            ListItem(
                                leadingContent = { Text("${index + 1}", style = MaterialTheme.typography.titleSmall) },
                                headlineContent = { Text(title) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = viewModel::run,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(52.dp),
                    enabled = current.actions.isNotEmpty(),
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.detail_run))
                }
                Spacer(Modifier.height(8.dp))
                val context = LocalContext.current
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(context, TileSlotActivity::class.java)
                                .putExtra(TileSlotActivity.EXTRA_SHORTCUT_ID, current.id),
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.detail_add_quick_settings))
                }
                Spacer(Modifier.height(16.dp))

                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { viewModel.delete(onBack) }) {
                        Icon(Icons.Default.Delete, null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.common_delete))
                    }
                    TextButton(onClick = { onEdit(current.id) }) {
                        Icon(Icons.Default.Edit, null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.common_edit))
                    }
                    TextButton(onClick = viewModel::share) {
                        Icon(Icons.Default.Share, null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.common_share))
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    viewModel.runningInteraction?.let { RunPromptHost(it) }
    if (viewModel.phrasesFailed) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPhrasesFailed,
            text = { Text(stringResource(R.string.detail_voice_phrases_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissPhrasesFailed) { Text(stringResource(R.string.common_ok)) } },
        )
    }
    viewModel.lastRunOutcome?.let { outcome ->
        when {
            outcome is RunResult.Success && outcome.output != Value.Empty ->
                RunResultDialog(outcome.output, onDismiss = viewModel::dismissOutcome)
            outcome is RunResult.Failure ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissOutcome,
                    title = { Text(stringResource(R.string.home_shortcut_failed)) },
                    text = { Text(outcome.message) },
                    confirmButton = { TextButton(onClick = viewModel::dismissOutcome) { Text(stringResource(R.string.common_ok)) } },
                )
            else -> viewModel.dismissOutcome()
        }
    }
}

/** Every spoken variant (Iraqi and other Arabic dialects, English) that runs this shortcut
 * by voice — collapsed to the first few so a 40-phrase list doesn't push Run off screen. */
@Composable
private fun VoicePhrasesCard(phrases: List<String>, canGenerate: Boolean, generating: Boolean, onGenerate: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) phrases else phrases.take(COLLAPSED_PHRASES)
    OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                stringResource(R.string.detail_voice_phrases_header, phrases.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.detail_voice_phrases_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            shown.forEach { phrase ->
                Text("• $phrase", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
            }
            if (phrases.isEmpty() && !generating) {
                Text(stringResource(R.string.detail_voice_phrases_none), style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (phrases.size > COLLAPSED_PHRASES) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(stringResource(if (expanded) R.string.detail_voice_phrases_less else R.string.detail_voice_phrases_more))
                    }
                }
                Spacer(Modifier.weight(1f))
                if (generating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                } else if (canGenerate) {
                    TextButton(onClick = onGenerate) {
                        Text(stringResource(if (phrases.isEmpty()) R.string.detail_voice_phrases_generate else R.string.detail_voice_phrases_regenerate))
                    }
                }
            }
        }
    }
}

private const val COLLAPSED_PHRASES = 6
