package com.shortcutalter.app.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.RunResultDialog
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.TimeTrigger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onCreate: (Shortcut) -> Unit,
    onCreateWithAi: (Shortcut) -> Unit,
    onEdit: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val triggers by viewModel.triggers.collectAsStateWithLifecycle()
    var schedulingShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var wifiTriggerShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var confirmingRestore by remember { mutableStateOf(false) }
    var movingShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var voicePhraseShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var showAiPrompt by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }

    // UI Redesign Phase هـ (docs/UI_REDESIGN_PLAN.md): "All" + one filter chip per real
    // folder — the mockup's "Home"/"Work" tabs are illustrative names for whatever
    // folders the user actually made, not a second fixed category system alongside them.
    val folders = remember(shortcuts) { shortcuts.mapNotNull { it.folder }.distinct().sorted() }
    val filteredShortcuts = remember(shortcuts, searchQuery, selectedFolder) {
        shortcuts.filter { shortcut ->
            (selectedFolder == null || shortcut.folder == selectedFolder) &&
                (searchQuery.isBlank() || shortcut.name.contains(searchQuery, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shortcuts") },
                actions = {
                    IconButton(onClick = { viewModel.setQuickRunEnabled(!viewModel.quickRunEnabled) }) {
                        Icon(
                            if (viewModel.quickRunEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                            "Run a shortcut by typing or saying its name from the notification shade",
                        )
                    }
                    IconButton(onClick = { showAiPrompt = true }) { Icon(Icons.Default.AutoAwesome, "Create with AI") }
                    IconButton(onClick = onOpenWidgets) { Icon(Icons.Default.Widgets, "Widgets") }
                    IconButton(onClick = onOpenMessages) { Icon(Icons.Default.Notifications, "Messages") }
                    IconButton(onClick = { viewModel.import() }) { Icon(Icons.Default.FileUpload, "Import shortcut") }
                    IconButton(onClick = { viewModel.backup() }) { Icon(Icons.Default.CloudUpload, "Back up library") }
                    IconButton(onClick = { confirmingRestore = true }) { Icon(Icons.Default.CloudDownload, "Restore library") }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Settings") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onCreate(viewModel.createBlank()) }) { Icon(Icons.Default.Add, "New shortcut") }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search shortcuts...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            if (folders.isNotEmpty()) {
                LazyRowFilterChips(
                    folders = folders,
                    selected = selectedFolder,
                    onSelect = { selectedFolder = it },
                )
            }

            if (shortcuts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Text("Tap + to build your first shortcut", style = MaterialTheme.typography.bodyLarge)
                }
            } else if (filteredShortcuts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Text("No shortcuts match", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    items(filteredShortcuts, key = { it.id }) { shortcut ->
                        ShortcutCard(
                            shortcut = shortcut,
                            viewModel = viewModel,
                            onEdit = onEdit,
                            onOpenDetail = onOpenDetail,
                            onSchedule = { schedulingShortcut = it },
                            onWifiTrigger = { wifiTriggerShortcut = it },
                            onMoveToFolder = { movingShortcut = it },
                            onVoicePhrase = { voicePhraseShortcut = it },
                        )
                    }
                }
            }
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
                    title = { Text("Shortcut failed") },
                    text = { Text(outcome.message) },
                    confirmButton = { TextButton(onClick = viewModel::dismissOutcome) { Text("OK") } },
                )
            else -> viewModel.dismissOutcome()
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

    viewModel.shakePermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissShakePermissionError,
            title = { Text("Couldn't set up trigger") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissShakePermissionError) { Text("OK") } },
        )
    }

    viewModel.quickRunPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissQuickRunPermissionError,
            title = { Text("Couldn't turn on Quick Run") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissQuickRunPermissionError) { Text("OK") } },
        )
    }

    wifiTriggerShortcut?.let { shortcut ->
        WifiTriggerDialog(
            shortcut = shortcut,
            existingSsid = if (viewModel.wifiTriggerShortcutId == shortcut.id) viewModel.wifiTriggerSsid else null,
            onSet = { ssid -> viewModel.setWifiTrigger(shortcut.id, ssid); wifiTriggerShortcut = null },
            onClear = { viewModel.clearWifiTrigger(); wifiTriggerShortcut = null },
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

    movingShortcut?.let { shortcut ->
        MoveToFolderDialog(
            shortcut = shortcut,
            existingFolders = folders,
            onSet = { folder -> viewModel.setFolder(shortcut, folder); movingShortcut = null },
            onDismiss = { movingShortcut = null },
        )
    }

    voicePhraseShortcut?.let { shortcut ->
        VoicePhraseDialog(
            shortcut = shortcut,
            onSet = { phrase -> viewModel.setVoicePhrase(shortcut, phrase); voicePhraseShortcut = null },
            onClear = { viewModel.setVoicePhrase(shortcut, null); voicePhraseShortcut = null },
            onDismiss = { voicePhraseShortcut = null },
        )
    }

    if (showAiPrompt) {
        AiPromptDialog(
            generating = viewModel.aiGenerating,
            onGenerate = { prompt ->
                viewModel.generateWithAi(prompt) { draft -> showAiPrompt = false; onCreateWithAi(draft) }
            },
            onDismiss = { showAiPrompt = false },
        )
    }

    viewModel.aiError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissAiError,
            title = { Text("Couldn't create that shortcut") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissAiError) { Text("OK") } },
        )
    }
}

@Composable
private fun LazyRowFilterChips(folders: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("All") },
            modifier = Modifier.padding(end = 8.dp),
        )
        folders.forEach { folder ->
            FilterChip(
                selected = selected == folder,
                onClick = { onSelect(folder) },
                label = { Text(folder) },
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

/** UI Redesign Phase هـ (docs/UI_REDESIGN_PLAN.md): a grid tile replacing the old
 * `ShortcutRow` list row — same [ShortcutGlyphBadge]/run/edit/more-menu functionality
 * (every trigger toggle this app supports lives in that menu), just a Card container
 * sized for a 2-column grid instead of a full-width row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortcutCard(
    shortcut: Shortcut,
    viewModel: LibraryViewModel,
    onEdit: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onSchedule: (Shortcut) -> Unit,
    onWifiTrigger: (Shortcut) -> Unit,
    onMoveToFolder: (Shortcut) -> Unit,
    onVoicePhrase: (Shortcut) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Card(onClick = { onOpenDetail(shortcut.id) }, modifier = Modifier.padding(4.dp).fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ShortcutGlyphBadge(shortcut, size = 40.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(shortcut.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(
                        "${shortcut.actions.size} actions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
                            text = { Text("Move to Folder") },
                            leadingIcon = { Icon(Icons.Default.Folder, null) },
                            onClick = { menuExpanded = false; onMoveToFolder(shortcut) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (shortcut.voicePhrase != null) "Voice Phrase ✓" else "Voice Phrase") },
                            leadingIcon = { Icon(Icons.Default.RecordVoiceOver, null) },
                            onClick = { menuExpanded = false; onVoicePhrase(shortcut) },
                        )
                        DropdownMenuItem(
                            text = { Text("Schedule") },
                            leadingIcon = { Icon(Icons.Default.Schedule, null) },
                            onClick = { menuExpanded = false; onSchedule(shortcut) },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (viewModel.chargerConnectedShortcutId == shortcut.id) "On Charge Start ✓" else "Run on Charge Start")
                            },
                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.chargerConnectedShortcutId == shortcut.id) {
                                    viewModel.clearChargerConnectedShortcut()
                                } else {
                                    viewModel.setChargerConnectedShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (viewModel.chargerDisconnectedShortcutId == shortcut.id) "On Charge Stop ✓" else "Run on Charge Stop")
                            },
                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.chargerDisconnectedShortcutId == shortcut.id) {
                                    viewModel.clearChargerDisconnectedShortcut()
                                } else {
                                    viewModel.setChargerDisconnectedShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (viewModel.bootShortcutId == shortcut.id) "On Boot ✓" else "Run on Boot") },
                            leadingIcon = { Icon(Icons.Default.Bolt, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.bootShortcutId == shortcut.id) {
                                    viewModel.clearBootShortcut()
                                } else {
                                    viewModel.setBootShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (viewModel.wifiTriggerShortcutId == shortcut.id) "On Wi-Fi Connect ✓" else "Run on Wi-Fi Connect")
                            },
                            leadingIcon = { Icon(Icons.Default.Wifi, null) },
                            onClick = { menuExpanded = false; onWifiTrigger(shortcut) },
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
                            onClick = {
                                menuExpanded = false
                                if (viewModel.bluetoothConnectedShortcutId == shortcut.id) {
                                    viewModel.clearBluetoothConnectedShortcut()
                                } else {
                                    viewModel.setBluetoothConnectedShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (viewModel.bluetoothDisconnectedShortcutId == shortcut.id) "On Bluetooth Disconnect ✓" else "Run on Bluetooth Disconnect")
                            },
                            leadingIcon = { Icon(Icons.Default.Bluetooth, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.bluetoothDisconnectedShortcutId == shortcut.id) {
                                    viewModel.clearBluetoothDisconnectedShortcut()
                                } else {
                                    viewModel.setBluetoothDisconnectedShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (viewModel.airplaneModeOnShortcutId == shortcut.id) "On Airplane Mode On ✓" else "Run on Airplane Mode On")
                            },
                            leadingIcon = { Icon(Icons.Default.AirplanemodeActive, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.airplaneModeOnShortcutId == shortcut.id) {
                                    viewModel.clearAirplaneModeOnShortcut()
                                } else {
                                    viewModel.setAirplaneModeOnShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (viewModel.airplaneModeOffShortcutId == shortcut.id) "On Airplane Mode Off ✓" else "Run on Airplane Mode Off")
                            },
                            leadingIcon = { Icon(Icons.Default.AirplanemodeActive, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.airplaneModeOffShortcutId == shortcut.id) {
                                    viewModel.clearAirplaneModeOffShortcut()
                                } else {
                                    viewModel.setAirplaneModeOffShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (viewModel.shakeTriggerShortcutId == shortcut.id) "On Shake ✓" else "Run on Shake") },
                            leadingIcon = { Icon(Icons.Default.Vibration, null) },
                            onClick = {
                                menuExpanded = false
                                if (viewModel.shakeTriggerShortcutId == shortcut.id) {
                                    viewModel.clearShakeTriggerShortcut()
                                } else {
                                    viewModel.setShakeTriggerShortcut(shortcut.id)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = { menuExpanded = false; viewModel.delete(shortcut.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveToFolderDialog(
    shortcut: Shortcut,
    existingFolders: List<String>,
    onSet: (folder: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var folderName by remember { mutableStateOf(shortcut.folder.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move \"${shortcut.name}\" to folder") },
        text = {
            Column {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder name (blank = no folder)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existingFolders.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Existing folders", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        existingFolders.forEach { name ->
                            FilterChip(
                                selected = folderName == name,
                                onClick = { folderName = name },
                                label = { Text(name) },
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(folderName); onDismiss() }) { Text("Move") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun VoicePhraseDialog(
    shortcut: Shortcut,
    onSet: (phrase: String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var phrase by remember { mutableStateOf(shortcut.voicePhrase.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Voice phrase for \"${shortcut.name}\"") },
        text = {
            Column {
                Text(
                    "Say this instead of the shortcut's name to run it — the name still " +
                        "works too, this is just an extra alias (e.g. \"يلا نطلع\" for a " +
                        "shortcut actually named \"Leave for Work\").",
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Voice phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(phrase) }, enabled = phrase.isNotBlank()) { Text("Set") }
        },
        dismissButton = {
            Row {
                if (shortcut.voicePhrase != null) TextButton(onClick = onClear) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun AiPromptDialog(
    generating: Boolean,
    onGenerate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!generating) onDismiss() },
        title = { Text("Create a shortcut with AI") },
        text = {
            Column {
                Text("Describe what you want in plain language — the app builds real steps from it, and opens them in the editor for you to review before saving.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("What should this shortcut do?") },
                    enabled = !generating,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (generating) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generating…")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGenerate(prompt) }, enabled = !generating && prompt.isNotBlank()) { Text("Generate") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !generating) { Text("Cancel") }
        },
    )
}

@Composable
private fun WifiTriggerDialog(
    shortcut: Shortcut,
    existingSsid: String?,
    onSet: (ssid: String) -> Unit,
    onClear: () -> Unit,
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
            Row {
                if (existingSsid != null) TextButton(onClick = onClear) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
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
