package com.shortcutalter.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.RunResultDialog
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut

/**
 * UI Redesign Phase د (docs/UI_REDESIGN_PLAN.md) — the dashboard tab: a "press and talk"
 * hero card, a quick-access grid, and a real "Recent Commands" list backed by
 * [com.shortcutalter.app.data.RecentRunsStore]. "Quick Shortcuts" now ranks by real run
 * count ([com.shortcutalter.app.data.RecentRunsStore.runCounts]) — the most-used shortcuts
 * first, falling back to library order to fill the remaining slots for shortcuts that have
 * never been run yet (so a new user's list isn't empty).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: LibraryViewModel,
    onOpenVoice: () -> Unit,
    onSeeAllShortcuts: () -> Unit,
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val recentRuns by viewModel.recentRuns.collectAsStateWithLifecycle(initialValue = emptyList())
    val runCounts by viewModel.runCounts.collectAsStateWithLifecycle(initialValue = emptyMap())
    val quickAccess = shortcuts
        .sortedByDescending { runCounts[it.id] ?: 0 }
        .take(QUICK_ACCESS_LIMIT)
    val recentEntries = recentRuns.mapNotNull { run ->
        shortcuts.find { it.id == run.shortcutId }?.let { it to run.ranAt }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.home_title)) }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                VoiceHeroCard(onClick = onOpenVoice, modifier = Modifier.padding(16.dp))
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.home_quick_shortcuts),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onSeeAllShortcuts,
                )
            }

            if (quickAccess.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.home_no_shortcuts), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(quickAccess.chunked(3)) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { shortcut -> QuickShortcutTile(shortcut, onClick = { viewModel.run(shortcut) }) }
                        repeat(3 - row.size) { Spacer(Modifier.width(72.dp)) }
                    }
                }
            }

            item {
                SectionHeader(title = stringResource(R.string.home_recent_commands))
            }

            if (recentEntries.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp)) {
                        Text(
                            stringResource(R.string.home_recent_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(recentEntries, key = { (shortcut, ranAt) -> "${shortcut.id}_$ranAt" }) { (shortcut, ranAt) ->
                    RecentCommandRow(shortcut, ranAt, onClick = { viewModel.run(shortcut) })
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    viewModel.runningInteraction?.let { RunPromptHost(it) }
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

@Composable
private fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun VoiceHeroCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Mic, stringResource(R.string.home_press_and_talk), tint = Color.White)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(R.string.home_press_and_talk), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.home_press_and_talk_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun QuickShortcutTile(shortcut: Shortcut, onClick: () -> Unit) {
    Column(
        modifier = Modifier.padding(8.dp).width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShortcutGlyphBadge(shortcut, size = 52.dp, onClick = onClick)
        Spacer(Modifier.height(6.dp))
        Text(shortcut.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentCommandRow(shortcut: Shortcut, ranAt: Long, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { ShortcutGlyphBadge(shortcut, size = 40.dp) },
        headlineContent = { Text(shortcut.name) },
        supportingContent = { Text(relativeTime(ranAt)) },
    )
}

@Composable
private fun relativeTime(timestampMs: Long): String {
    val diffMs = System.currentTimeMillis() - timestampMs
    val minutes = diffMs / 60_000
    return when {
        minutes < 1 -> stringResource(R.string.home_time_now)
        minutes < 60 -> stringResource(R.string.home_time_min_ago, minutes)
        minutes < 60 * 24 -> stringResource(R.string.home_time_hr_ago, minutes / 60)
        else -> stringResource(R.string.home_time_d_ago, minutes / (60 * 24))
    }
}

private const val QUICK_ACCESS_LIMIT = 6
