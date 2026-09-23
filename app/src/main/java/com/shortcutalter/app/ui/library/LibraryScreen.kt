package com.shortcutalter.app.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.TimeTrigger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onCreate: (Shortcut) -> Unit,
    onEdit: (String) -> Unit,
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val triggers by viewModel.triggers.collectAsStateWithLifecycle()
    var schedulingShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var wifiTriggerShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var confirmingRestore by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shortcuts") },
                actions = {
                    IconButton(onClick = { viewModel.import() }) { Icon(Icons.Default.FileUpload, "Import shortcut") }
                    IconButton(onClick = { viewModel.backup() }) { Icon(Icons.Default.CloudUpload, "Back up library") }
                    IconButton(onClick = { confirmingRestore = true }) { Icon(Icons.Default.CloudDownload, "Restore library") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onCreate(viewModel.createBlank()) }) { Icon(Icons.Default.Add, "New shortcut") }
        },
    ) { padding ->
        if (shortcuts.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text("Tap + to build your first shortcut", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(shortcuts, key = { it.id }) { shortcut ->
                    var menuExpanded by remember { mutableStateOf(false) }
                    ListItem(
                        headlineContent = { Text(shortcut.name) },
                        supportingContent = { Text("${shortcut.actions.size} actions") },
                        leadingContent = { Text(shortcut.glyph) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { viewModel.run(shortcut) }) { Icon(Icons.Default.PlayArrow, "Run") }
                                IconButton(onClick = { onEdit(shortcut.id) }) { Icon(Icons.Default.Edit, "Edit") }
                                Box {
                                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, "More") }
                                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Duplicate") },
                                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                            onClick = { menuExpanded = false; viewModel.duplicate(shortcut) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            leadingIcon = { Icon(Icons.Default.Share, null) },
                                            onClick = { menuExpanded = false; viewModel.export(shortcut) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Schedule") },
                                            leadingIcon = { Icon(Icons.Default.Schedule, null) },
                                            onClick = { menuExpanded = false; schedulingShortcut = shortcut },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (viewModel.tileShortcutId == shortcut.id) "Quick Tile ✓" else "Set as Quick Tile") },
                                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                                            onClick = { menuExpanded = false; viewModel.setTileShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.chargerConnectedShortcutId == shortcut.id) "On Charge Start ✓" else "Run on Charge Start")
                                            },
                                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                                            onClick = { menuExpanded = false; viewModel.setChargerConnectedShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.chargerDisconnectedShortcutId == shortcut.id) "On Charge Stop ✓" else "Run on Charge Stop")
                                            },
                                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                                            onClick = { menuExpanded = false; viewModel.setChargerDisconnectedShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (viewModel.bootShortcutId == shortcut.id) "On Boot ✓" else "Run on Boot") },
                                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                                            onClick = { menuExpanded = false; viewModel.setBootShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.wifiTriggerShortcutId == shortcut.id) "On Wi-Fi Connect ✓" else "Run on Wi-Fi Connect")
                                            },
                                            leadingIcon = { Icon(Icons.Default.Wifi, null) },
                                            onClick = { menuExpanded = false; wifiTriggerShortcut = shortcut },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Register NFC Tag") },
                                            leadingIcon = { Icon(Icons.Default.Nfc, null) },
                                            onClick = { menuExpanded = false; viewModel.startNfcRegistration(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.bluetoothConnectedShortcutId == shortcut.id) "On Bluetooth Connect ✓" else "Run on Bluetooth Connect")
                                            },
                                            leadingIcon = { Icon(Icons.Default.Bluetooth, null) },
                                            onClick = { menuExpanded = false; viewModel.setBluetoothConnectedShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.bluetoothDisconnectedShortcutId == shortcut.id) "On Bluetooth Disconnect ✓" else "Run on Bluetooth Disconnect")
                                            },
                                            leadingIcon = { Icon(Icons.Default.Bluetooth, null) },
                                            onClick = { menuExpanded = false; viewModel.setBluetoothDisconnectedShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.airplaneModeOnShortcutId == shortcut.id) "On Airplane Mode On ✓" else "Run on Airplane Mode On")
                                            },
                                            leadingIcon = { Icon(Icons.Default.AirplanemodeActive, null) },
                                            onClick = { menuExpanded = false; viewModel.setAirplaneModeOnShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.airplaneModeOffShortcutId == shortcut.id) "On Airplane Mode Off ✓" else "Run on Airplane Mode Off")
                                            },
                                            leadingIcon = { Icon(Icons.Default.AirplanemodeActive, null) },
                                            onClick = { menuExpanded = false; viewModel.setAirplaneModeOffShortcut(shortcut.id) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete") },
                                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                                            onClick = { menuExpanded = false; viewModel.delete(shortcut.id) },
                                        )
                                    }
                                }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    viewModel.runningInteraction?.let { RunPromptHost(it) }

    viewModel.lastRunOutcome?.let { outcome ->
        if (outcome !is RunResult.Failure) {
            viewModel.dismissOutcome()
        } else {
            AlertDialog(
                onDismissRequest = viewModel::dismissOutcome,
                title = { Text("Shortcut failed") },
                text = { Text(outcome.message) },
                confirmButton = { TextButton(onClick = viewModel::dismissOutcome) { Text("OK") } },
            )
        }
    }

    viewModel.importError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissImportError,
            title = { Text("Import failed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissImportError) { Text("OK") } },
        )
    }

    schedulingShortcut?.let { shortcut ->
        ScheduleDialog(
            shortcut = shortcut,
            existing = triggers.find { it.shortcutId == shortcut.id },
            onSet = { hour, minute -> viewModel.setSchedule(shortcut.id, hour, minute); schedulingShortcut = null },
            onClear = { viewModel.clearSchedule(shortcut.id); schedulingShortcut = null },
            onDismiss = { schedulingShortcut = null },
        )
    }

    viewModel.wifiPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissWifiPermissionError,
            title = { Text("Couldn't set up trigger") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissWifiPermissionError) { Text("OK") } },
        )
    }

    wifiTriggerShortcut?.let { shortcut ->
        WifiTriggerDialog(
            shortcut = shortcut,
            existingSsid = if (viewModel.wifiTriggerShortcutId == shortcut.id) viewModel.wifiTriggerSsid else null,
            onSet = { ssid -> viewModel.setWifiTrigger(shortcut.id, ssid); wifiTriggerShortcut = null },
            onDismiss = { wifiTriggerShortcut = null },
        )
    }

    viewModel.backupError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBackupError,
            title = { Text("Backup failed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissBackupError) { Text("OK") } },
        )
    }

    if (confirmingRestore) {
        AlertDialog(
            onDismissRequest = { confirmingRestore = false },
            title = { Text("Restore library?") },
            text = { Text("This replaces every shortcut currently in the app with the ones from the backup file you pick. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmingRestore = false; viewModel.restore() }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRestore = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun WifiTriggerDialog(
    shortcut: Shortcut,
    existingSsid: String?,
    onSet: (ssid: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var ssid by remember { mutableStateOf(existingSsid.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Run \"${shortcut.name}\" on Wi-Fi connect") },
        text = {
            Column {
                Text("Runs automatically whenever this device connects to the given network (only while the app is running — see docs/ROADMAP.md).")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text("Network name (SSID)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(ssid) }, enabled = ssid.isNotBlank()) { Text("Set") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ScheduleDialog(
    shortcut: Shortcut,
    existing: TimeTrigger?,
    onSet: (hour: Int, minute: Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var hourText by remember { mutableStateOf((existing?.hour ?: 8).toString()) }
    var minuteText by remember { mutableStateOf((existing?.minute ?: 0).toString().padStart(2, '0')) }
    val hour = hourText.toIntOrNull()
    val minute = minuteText.toIntOrNull()
    val valid = hour != null && hour in 0..23 && minute != null && minute in 0..59

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Run \"${shortcut.name}\" daily") },
        text = {
            Column {
                Text("Runs automatically at this time every day (approximate — see docs/ROADMAP.md).")
                Spacer(Modifier.height(12.dp))
                Row {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minute (0-59)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(hour!!, minute!!) }, enabled = valid) { Text("Set") }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton(onClick = onClear) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
