package com.shortcutalter.app.ui.home

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.GraphicEq
import com.shortcutalter.app.audio.SoundFxActivity
import com.shortcutalter.app.player.PlayerActivity
import com.shortcutalter.app.ui.qibla.QiblaActivity
import com.shortcutalter.app.ui.qr.QrScannerActivity
import com.shortcutalter.app.ui.automation.IconTile
import com.shortcutalter.app.ui.settings.TileBlue
import com.shortcutalter.app.ui.settings.TileSage
import com.shortcutalter.app.ui.settings.TileMauve
import com.shortcutalter.app.ui.settings.TileClay
import com.shortcutalter.app.ui.theme.GlassDefaults
import com.shortcutalter.app.widget.drawWamidOrb
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.RunResultDialog
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.glasswidgets.rememberNow
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import java.time.ZoneId
import java.util.Date

/**
 * The first page of the Shortcuts tab, down to three things: talk to the assistant, run a shortcut, open a tool.
 * Shortcuts are ordered by how often they run (long-press opens one's page).
 */
@Composable
fun HomeScreen(
    viewModel: LibraryViewModel,
    onOpenVoice: () -> Unit,
    onSeeAllShortcuts: () -> Unit,
    onOpenDetail: (String) -> Unit = {},
    header: @Composable () -> Unit = {},
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val runCounts by viewModel.runCounts.collectAsStateWithLifecycle(initialValue = emptyMap())
    HomeContent(
        shortcuts = shortcuts.sortedByDescending { runCounts[it.id] ?: 0 }.take(QUICK_ACCESS_LIMIT),
        onOpenVoice = onOpenVoice,
        onSeeAllShortcuts = onSeeAllShortcuts,
        onRun = { viewModel.run(it) },
        onOpenDetail = onOpenDetail,
        header = header,
    )

    RunOutcomes(viewModel)
}

/** The prompts and the result of a shortcut started with [LibraryViewModel.run]. */
@Composable
fun RunOutcomes(viewModel: LibraryViewModel) {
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
internal fun HomeContent(
    shortcuts: List<Shortcut>,
    onOpenVoice: () -> Unit,
    onSeeAllShortcuts: () -> Unit,
    onRun: (Shortcut) -> Unit,
    onOpenDetail: (String) -> Unit,
    header: @Composable () -> Unit = {},
) = Column(Modifier.fillMaxSize()) {
    header()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = com.shortcutalter.app.ui.theme.LocalBarRoom.current)) {
        Greeting()
        TalkOrb(onOpenVoice)
        Section(stringResource(R.string.home_quick_shortcuts), stringResource(R.string.home_see_all), onSeeAllShortcuts)
        GlassCard(Modifier.fillMaxWidth()) {
            if (shortcuts.isEmpty()) {
                Text(
                    stringResource(R.string.home_no_shortcuts),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                )
            } else {
                Column(Modifier.padding(8.dp)) {
                    shortcuts.chunked(COLUMNS).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { shortcut ->
                                Tile(
                                    shortcut.name, Modifier.weight(1f),
                                    onClick = { onRun(shortcut) }, onLongClick = { onOpenDetail(shortcut.id) },
                                ) { ShortcutGlyphBadge(shortcut, size = 50.dp) }
                            }
                            repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        Section(stringResource(R.string.home_tools))
        Tools()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Greeting() {
    val now = rememberNow(60_000)
    val greeting = when (now.hour) {
        in 5..11 -> R.string.home_greeting_morning
        in 12..16 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    val date = Date.from(now.atZone(ZoneId.systemDefault()).toInstant())
    Column(Modifier.padding(top = 16.dp, start = 4.dp, end = 4.dp)) {
        Text(
            DateFormat.format(stringResource(R.string.glass_clock_date_format), date).toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(greeting), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

/** The assistant's own orb as the one big button of the page, held still until it listens. */
@Composable
private fun TalkOrb(onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(GlassDefaults.Shape).clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(176.dp)) { drawWamidOrb(voice = 0f, active = false, spin = 40f, drift = 1f, ripple = 0f, breathe = 1f) }
        Text(stringResource(R.string.home_press_and_talk), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(R.string.home_press_and_talk_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Section(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** Wamid's own small apps. */
@Composable
private fun Tools() {
    val context = LocalContext.current
    fun open(activity: Class<*>) = context.startActivity(Intent(context, activity))
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(8.dp)) {
            Tile(stringResource(R.string.home_tool_scan), Modifier.weight(1f), { open(QrScannerActivity::class.java) }) {
                IconTile(Icons.Default.QrCodeScanner, TileBlue, 50.dp)
            }
            Tile(stringResource(R.string.home_tool_qibla), Modifier.weight(1f), { open(QiblaActivity::class.java) }) {
                IconTile(Icons.Default.Explore, TileSage, 50.dp)
            }
            Tile(stringResource(R.string.home_tool_player), Modifier.weight(1f), { open(PlayerActivity::class.java) }) {
                IconTile(Icons.Default.PlayCircle, TileMauve, 50.dp)
            }
            Tile(stringResource(R.string.home_tool_sound), Modifier.weight(1f), { open(SoundFxActivity::class.java) }) {
                IconTile(Icons.Default.GraphicEq, TileClay, 50.dp)
            }
        }
    }
}

/** An icon over its name, as on a phone's home screen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(label: String, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, icon: @Composable () -> Unit) {
    Column(
        modifier.clip(SmoothCornerShape(18.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon()
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private const val COLUMNS = 4
private const val QUICK_ACCESS_LIMIT = 8
