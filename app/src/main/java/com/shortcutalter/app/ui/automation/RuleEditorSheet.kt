package com.shortcutalter.app.ui.automation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.automation.AutomationText
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.automation.RingerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.ScaledIcons

/** The rule as a sentence: two tiles joined by a thin chevron, each half on its own line. */
@Composable
fun RuleSentence(trigger: AutoTrigger?, action: AutoAction?, modifier: Modifier = Modifier, tile: androidx.compose.ui.unit.Dp = 34.dp) {
    val context = LocalContext.current
    val placeholder = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (trigger != null) IconTile(AutomationText.icon(trigger), AutomationText.tint(trigger), tile) else EmptyTile(tile)
        Icon(
            Icons.Default.ChevronLeft, null,
            tint = placeholder.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp).rotate(if (LocalLayoutDirection.current == LayoutDirection.Rtl) 0f else 180f),
        )
        if (action != null) IconTile(AutomationText.icon(action), AutomationText.tint(action), tile) else EmptyTile(tile)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                trigger?.let { AutomationText.trigger(context, it) } ?: stringResource(R.string.auto_pick_trigger),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (trigger == null) placeholder else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
            )
            Text(
                action?.let { AutomationText.action(context, it) } ?: stringResource(R.string.auto_pick_action),
                style = MaterialTheme.typography.bodyMedium,
                color = placeholder,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun EmptyTile(size: androidx.compose.ui.unit.Dp) = ScaledIcons {
    Box(
        Modifier.size(size).clip(SmoothCornerShape(size * 0.3f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, SmoothCornerShape(size * 0.3f)),
    )
}

@Composable
private fun Choice(label: String, icon: ImageVector?, tint: Color, selected: Boolean, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val shape = SmoothCornerShape(12.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) glass.accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .border(if (selected) 1.2.dp else 0.6.dp, if (selected) glass.accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) glass.accent else tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

private val triggerKinds: List<AutoTrigger> = listOf(
    AutoTrigger.HeadphonesIn, AutoTrigger.HeadphonesOut, AutoTrigger.PrayerTime(null), AutoTrigger.TimeOfDay(22, 0),
    AutoTrigger.ChargerIn, AutoTrigger.ChargerOut, AutoTrigger.BatteryLow,
)

private fun sameKind(a: AutoTrigger?, b: AutoTrigger) = a != null && a::class == b::class
private fun sameKind(a: AutoAction?, b: AutoAction) = a != null && (a::class == b::class)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorSheet(
    existing: AutomationRule?,
    startTrigger: AutoTrigger?,
    startAction: AutoAction?,
    onSave: (AutomationRule) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var trigger by remember { mutableStateOf(existing?.trigger ?: startTrigger) }
    var action by remember { mutableStateOf(existing?.action ?: startAction) }
    var pickTime by remember { mutableStateOf(false) }
    var pickApp by remember { mutableStateOf(false) }
    var pickShortcut by remember { mutableStateOf(false) }

    val actionKinds: List<Pair<AutoAction, Int>> = listOf(
        AutoAction.ResumeMusic to R.string.auto_k_play,
        AutoAction.PauseMusic to R.string.auto_k_pause,
        AutoAction.Ringer(RingerMode.SILENT, 20) to R.string.auto_k_ringer,
        AutoAction.Remind("") to R.string.auto_k_remind,
        AutoAction.OpenApp("", "") to R.string.auto_k_open,
        AutoAction.RunShortcut("", "") to R.string.auto_k_shortcut,
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().animateContentSize(),
        ) {
            Text(
                stringResource(if (existing == null) R.string.auto_new_rule else R.string.auto_edit_rule),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
            )
            Box(Modifier.fillMaxWidth().glass().padding(16.dp)) { RuleSentence(trigger, action) }

            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.auto_when), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                triggerKinds.forEach { kind ->
                    val label = when (kind) {
                        is AutoTrigger.PrayerTime -> stringResource(R.string.auto_k_prayer)
                        is AutoTrigger.TimeOfDay -> stringResource(R.string.auto_k_time)
                        else -> AutomationText.trigger(context, kind)
                    }
                    Choice(label, AutomationText.icon(kind), AutomationText.tint(kind), sameKind(trigger, kind)) {
                        if (!sameKind(trigger, kind)) trigger = kind
                        if (kind is AutoTrigger.TimeOfDay) pickTime = true
                    }
                }
            }
            AnimatedVisibility(trigger is AutoTrigger.PrayerTime, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val current = (trigger as? AutoTrigger.PrayerTime)?.prayer
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(stringResource(R.string.auto_prayer_every), null, Color.Unspecified, current == null) { trigger = AutoTrigger.PrayerTime(null) }
                    listOf("FAJR", "DHUHR", "ASR", "MAGHRIB", "ISHA").forEach { p ->
                        val name = com.shortcutalter.app.widget.glass.GlassWidgetRenderer.prayerName(context, com.shortcutalter.core.prayer.Prayer.valueOf(p))
                        Choice(name, null, Color.Unspecified, current == p) { trigger = AutoTrigger.PrayerTime(p) }
                    }
                }
            }
            AnimatedVisibility(trigger is AutoTrigger.TimeOfDay, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val t = trigger as? AutoTrigger.TimeOfDay
                Row(Modifier.padding(top = 12.dp)) {
                    Choice(t?.let { AutomationText.clock(it.hour, it.minute) } ?: "", AutomationText.icon(AutoTrigger.TimeOfDay(0, 0)), AutomationText.tint(AutoTrigger.TimeOfDay(0, 0)), true) { pickTime = true }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.auto_do), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actionKinds.forEach { (kind, label) ->
                    Choice(stringResource(label), AutomationText.icon(kind), AutomationText.tint(kind), sameKind(action, kind)) {
                        if (!sameKind(action, kind)) action = kind
                        when (kind) {
                            is AutoAction.OpenApp -> pickApp = true
                            is AutoAction.RunShortcut -> pickShortcut = true
                            else -> {}
                        }
                    }
                }
            }
            AnimatedVisibility(action is AutoAction.Ringer, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val r = action as? AutoAction.Ringer ?: AutoAction.Ringer(RingerMode.SILENT)
                Column(Modifier.padding(top = 12.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(RingerMode.SILENT to R.string.auto_mode_silent, RingerMode.VIBRATE to R.string.auto_mode_vibrate, RingerMode.NORMAL to R.string.auto_mode_ring).forEach { (mode, label) ->
                            Choice(stringResource(label), null, Color.Unspecified, r.mode == mode) { action = r.copy(mode = mode, restoreAfterMinutes = if (mode == RingerMode.NORMAL) null else r.restoreAfterMinutes) }
                        }
                    }
                    if (r.mode != RingerMode.NORMAL) {
                        Text(stringResource(R.string.auto_then_back), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf<Int?>(null, 15, 20, 30, 60, 480).forEach { m ->
                                val label = m?.let { AutomationText.duration(context, it) } ?: stringResource(R.string.auto_never_back)
                                Choice(label, null, Color.Unspecified, r.restoreAfterMinutes == m) { action = r.copy(restoreAfterMinutes = m) }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(action is AutoAction.Remind, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                OutlinedTextField(
                    value = (action as? AutoAction.Remind)?.text.orEmpty(),
                    onValueChange = { action = AutoAction.Remind(it) },
                    placeholder = { Text(stringResource(R.string.auto_remind_hint)) },
                    singleLine = true,
                    shape = SmoothCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            (action as? AutoAction.OpenApp)?.takeIf { it.packageName.isNotEmpty() }?.let { app ->
                Row(Modifier.padding(top = 12.dp)) { Choice(app.label, AutomationText.icon(app), AutomationText.tint(app), true) { pickApp = true } }
            }
            (action as? AutoAction.RunShortcut)?.takeIf { it.shortcutId.isNotEmpty() }?.let { s ->
                Row(Modifier.padding(top = 12.dp)) { Choice(s.name, AutomationText.icon(s), AutomationText.tint(s), true) { pickShortcut = true } }
            }

            Spacer(Modifier.height(28.dp))
            val ready = trigger != null && action != null && when (val a = action) {
                is AutoAction.OpenApp -> a.packageName.isNotEmpty()
                is AutoAction.RunShortcut -> a.shortcutId.isNotEmpty()
                else -> true
            }
            PrimaryCapsule(stringResource(R.string.auto_save), Modifier.fillMaxWidth(), enabled = ready) {
                val rule = (existing ?: AutomationRule(AutomationStore.newId(), trigger!!, action!!))
                    .copy(trigger = trigger!!, action = action!!)
                onSave(rule)
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) {
                    Text(stringResource(R.string.auto_delete), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (pickTime) {
        val t = trigger as? AutoTrigger.TimeOfDay ?: AutoTrigger.TimeOfDay(22, 0)
        val state = rememberTimePickerState(t.hour, t.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    trigger = AutoTrigger.TimeOfDay(state.hour, state.minute)
                    pickTime = false
                }) { Text(stringResource(R.string.common_ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.common_cancel)) } },
            text = { TimePicker(state) },
        )
    }
    if (pickApp) {
        AppPickerDialog(onPick = { action = AutoAction.OpenApp(it.packageName, it.label); pickApp = false }, onDismiss = { pickApp = false })
    }
    if (pickShortcut) {
        val shortcuts = (context.applicationContext as ShortcutAlterApp).container.repository.shortcuts.value
        PickerDialog(
            title = stringResource(R.string.auto_k_shortcut),
            items = shortcuts.map { it.id to it.name },
            onPick = { (id, name) -> action = AutoAction.RunShortcut(id, name); pickShortcut = false },
            onDismiss = { pickShortcut = false },
        )
    }
}

@Composable
fun AppPickerDialog(onPick: (InstalledApp) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.Default) { InstalledApps.load(context) } }
    PickerDialog(
        title = stringResource(R.string.auto_pick_app),
        items = apps.orEmpty().map { it.packageName to it.label },
        onPick = { (pkg, label) -> onPick(InstalledApp(pkg, label)) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun PickerDialog(title: String, items: List<Pair<String, String>>, onPick: (Pair<String, String>) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.auto_search)) },
                    shape = SmoothCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val shown = items.filter { query.isBlank() || it.second.contains(query, ignoreCase = true) }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { it.first }) { item ->
                        Text(
                            item.second,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clip(SmoothCornerShape(10.dp)).clickable { onPick(item) }.padding(horizontal = 8.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

