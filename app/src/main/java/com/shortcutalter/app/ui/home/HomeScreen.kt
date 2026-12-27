package com.shortcutalter.app.ui.home

import com.shortcutalter.app.ui.theme.SmoothCornerShape
import android.text.format.DateFormat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.shortcutalter.app.ui.glasswidgets.rememberBattery
import com.shortcutalter.app.ui.glasswidgets.rememberNow
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.app.ui.theme.glassAccentBrush
import com.shortcutalter.app.widget.glass.GlassWidgetMath
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import java.time.ZoneId
import java.util.Date
import com.shortcutalter.app.ui.theme.Icon

/**
 * Glass redesign (docs/GLASS_DESIGN.md) of the dashboard tab: a time-of-day greeting, a
 * "Glance" row mirroring the home-screen glass widgets, the press-and-talk hero, a grid of
 * the most-run shortcuts (ranked by RecentRunsStore.runCounts, library order for the rest;
 * long-press opens details) and the latest runs — every block a glass pane over the aurora.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: LibraryViewModel,
    onOpenVoice: () -> Unit,
    onSeeAllShortcuts: () -> Unit,
    onOpenGlassWidgets: () -> Unit = {},
    onOpenDetail: (String) -> Unit = {},
    onOpenAutomations: () -> Unit = {},
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val recentRuns by viewModel.recentRuns.collectAsStateWithLifecycle(initialValue = emptyList())
    val runCounts by viewModel.runCounts.collectAsStateWithLifecycle(initialValue = emptyMap())
    val quickAccess = shortcuts
        .sortedByDescending { runCounts[it.id] ?: 0 }
        .take(QUICK_ACCESS_LIMIT)
    val recentEntries = recentRuns.mapNotNull { run ->
        shortcuts.find { it.id == run.shortcutId }?.let { it to run.ranAt }
    }.take(RECENT_LIMIT)

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { GreetingHeader() }

            item { GlanceRow(onClick = onOpenGlassWidgets) }

            item { VoiceHeroCard(onClick = onOpenVoice) }

            item { AutomationsEntry(onClick = onOpenAutomations) }

            item {
                SectionHeader(
                    title = stringResource(R.string.home_quick_shortcuts),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onSeeAllShortcuts,
                )
            }

            if (quickAccess.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.home_no_shortcuts),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                        )
                    }
                }
            } else {
                items(quickAccess.chunked(3)) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { shortcut ->
                            QuickShortcutTile(
                                shortcut,
                                onClick = { viewModel.run(shortcut) },
                                onLongClick = { onOpenDetail(shortcut.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            item { SectionHeader(title = stringResource(R.string.home_recent_commands)) }

            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    if (recentEntries.isEmpty()) {
                        Text(
                            stringResource(R.string.home_recent_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                        )
                    } else {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            recentEntries.forEachIndexed { index, (shortcut, ranAt) ->
                                RecentCommandRow(shortcut, ranAt, onClick = { viewModel.run(shortcut) })
                                if (index != recentEntries.lastIndex) {
                                    HorizontalDivider(
                                        Modifier.padding(start = 72.dp, end = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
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
private fun GreetingHeader() {
    val now = rememberNow(60_000)
    val greeting = when (now.hour) {
        in 5..11 -> R.string.home_greeting_morning
        in 12..16 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    val date = Date.from(now.atZone(ZoneId.systemDefault()).toInstant())
    Column(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
        Text(
            DateFormat.format(stringResource(R.string.glass_clock_date_format), date).toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(greeting),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * "Glance" — the in-app twin of the home-screen glass widgets: live clock, battery and
 * how much of the day has passed, as three small glass tiles. Tapping any of them opens
 * the Widgets tab so the user discovers they can put the same thing on their home screen.
 */
@Composable
private fun GlanceRow(onClick: () -> Unit) {
    val context = LocalContext.current
    val glass = LocalGlass.current
    val now = rememberNow()
    val battery = rememberBattery()
    val date = Date.from(now.atZone(ZoneId.systemDefault()).toInstant())
    val time = DateFormat.format(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", date).toString()
    val dayFraction = GlassWidgetMath.progress(now).day

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlanceTile(Modifier.weight(1f), onClick) {
            Icon(Icons.Default.Schedule, null, tint = glass.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(6.dp))
            Text(time, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.home_glance_time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GlanceTile(Modifier.weight(1f), onClick) {
            Icon(
                if (battery.charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                null, tint = glass.accentSecondary, modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.glass_percent, battery.level), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            GlanceBar(battery.level / 100f, glass.accentSecondary)
        }
        GlanceTile(Modifier.weight(1f), onClick) {
            Icon(Icons.Default.WbSunny, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.glass_percent, GlassWidgetMath.percent(dayFraction)),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
            )
            GlanceBar(dayFraction, MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun GlanceTile(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    GlassCard(modifier.height(108.dp), shape = SmoothCornerShape(22.dp), onClick = onClick) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) { content() }
    }
}

@Composable
private fun GlanceBar(fraction: Float, color: Color) {
    Spacer(Modifier.height(6.dp))
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(5.dp).clip(SmoothCornerShape(4.dp)),
        color = color,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
private fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp),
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
private fun VoiceHeroCard(onClick: () -> Unit) {
    val glass = LocalGlass.current
    val pulse = rememberInfiniteTransition(label = "micPulse")
    val glow by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "micGlow",
    )
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
                // Soft halo breathing behind the mic orb.
                Box(
                    Modifier
                        .size(72.dp)
                        .scale(glow)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(glass.accent.copy(alpha = 0.55f), Color.Transparent))),
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(glassAccentBrush())
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Mic, stringResource(R.string.home_press_and_talk), tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_press_and_talk), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.home_press_and_talk_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickShortcutTile(shortcut: Shortcut, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = SmoothCornerShape(22.dp)
    Column(
        modifier = modifier
            .glass(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShortcutGlyphBadge(shortcut, size = 48.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            shortcut.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RecentCommandRow(shortcut: Shortcut, ranAt: Long, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { ShortcutGlyphBadge(shortcut, size = 40.dp) },
        headlineContent = { Text(shortcut.name, fontWeight = FontWeight.Medium) },
        supportingContent = { Text(relativeTime(ranAt)) },
        trailingContent = { Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run), tint = LocalGlass.current.accent) },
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
private const val RECENT_LIMIT = 5

/** One quiet row into Automations: how many rules are on, or an example to try. */
@Composable
private fun AutomationsEntry(onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val rules by remember { com.shortcutalter.app.automation.AutomationStore.get(context) }.rules.collectAsStateWithLifecycle()
    val active = rules.count { it.enabled }
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            com.shortcutalter.app.ui.automation.IconTile(
                androidx.compose.material.icons.Icons.Default.AutoMode,
                Color(0xFF8E7CC3),
                40.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.auto_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    if (active == 0) stringResource(R.string.auto_home_try)
                    else context.resources.getQuantityString(R.plurals.auto_home_active, active, active),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(
                androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
