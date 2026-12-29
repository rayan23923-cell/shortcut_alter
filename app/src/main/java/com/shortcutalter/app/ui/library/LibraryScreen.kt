package com.shortcutalter.app.ui.library

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.ui.res.pluralStringResource
import com.shortcutalter.app.ui.theme.EmptyState
import com.shortcutalter.app.ui.theme.BottomActions
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.shape.RoundedCornerShape
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.theme.glassBorderStroke
import com.shortcutalter.app.speech.SpeechErrorKind
import com.shortcutalter.app.speech.SpeechSession
import com.shortcutalter.app.speech.SpeechSessionListener
import com.shortcutalter.app.speech.SystemSpeechSession
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.RunResultDialog
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.shape.CircleShape
import com.shortcutalter.app.ui.automation.PrimaryCapsule
import com.shortcutalter.app.ui.picker.GlassSearchField
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.TimeTrigger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import com.shortcutalter.app.ui.theme.Icon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onCreate: (Shortcut) -> Unit,
    onCreateWithAi: (Shortcut) -> Unit,
    onEdit: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    header: @Composable (actions: @Composable RowScope.() -> Unit) -> Unit,
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val triggers by viewModel.triggers.collectAsStateWithLifecycle()
    var schedulingShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var wifiTriggerShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var confirmingRestore by remember { mutableStateOf(false) }
    var movingShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var triggersFor by remember { mutableStateOf<Shortcut?>(null) }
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

    val context = LocalContext.current
    val viewPrefs = remember { context.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE) }
    var listView by remember { mutableStateOf(viewPrefs.getBoolean("list", true)) }
    var headerMenu by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    // Deleting asks nothing: the shortcut is gone at once and one tap brings it back.
    viewModel.deleted?.let { gone ->
        val message = stringResource(R.string.lib_deleted, gone.shortcut.name)
        val undo = stringResource(R.string.common_undo)
        LaunchedEffect(gone) {
            if (snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) viewModel.undoDelete(gone)
            viewModel.deletedSeen(gone)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            header {
                IconButton(onClick = { headerMenu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.common_more)) }
                DropdownMenu(expanded = headerMenu, onDismissRequest = { headerMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (listView) R.string.lib_view_grid else R.string.lib_view_list)) },
                        leadingIcon = { Icon(if (listView) Icons.Default.GridView else Icons.Default.ViewAgenda, null) },
                        onClick = { headerMenu = false; listView = !listView; viewPrefs.edit().putBoolean("list", listView).apply() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.lib_quick_run_toggle_desc)) },
                        leadingIcon = { Icon(if (viewModel.quickRunEnabled) Icons.Default.Mic else Icons.Default.MicOff, null) },
                        trailingIcon = { Switch(checked = viewModel.quickRunEnabled, onCheckedChange = null) },
                        onClick = { headerMenu = false; viewModel.setQuickRunEnabled(!viewModel.quickRunEnabled) },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(stringResource(R.string.lib_import)) }, leadingIcon = { Icon(Icons.Default.FileUpload, null) }, onClick = { headerMenu = false; viewModel.import() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.lib_backup)) }, leadingIcon = { Icon(Icons.Default.CloudUpload, null) }, onClick = { headerMenu = false; viewModel.backup() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.lib_restore)) }, leadingIcon = { Icon(Icons.Default.CloudDownload, null) }, onClick = { headerMenu = false; confirmingRestore = true })
                }
            }
        },
        // The Automations screen's bottom bar: one wide accent capsule to build a new one
        // by hand, and a round glass button beside it to describe one instead (AI).
        bottomBar = {
            BottomActions {
                PrimaryCapsule(stringResource(R.string.lib_new_shortcut), Modifier.weight(1f), leading = Icons.Default.Add) { onCreate(viewModel.createBlank()) }
                Box(
                    Modifier.size(52.dp).glass(CircleShape) { showAiPrompt = true },
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) { Icon(Icons.Default.AutoAwesome, stringResource(R.string.lib_create_with_ai), tint = LocalGlass.current.accent) }
            }
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { padding ->
        // The list runs on under the button, which fades it out.
        val end = padding.calculateBottomPadding()
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                GlassSearchField(searchQuery, stringResource(R.string.lib_search_placeholder)) { searchQuery = it }
            }

            if (folders.isNotEmpty()) {
                LazyRowFilterChips(
                    folders = folders,
                    selected = selectedFolder,
                    onSelect = { selectedFolder = it },
                )
            }

            if (filteredShortcuts.isEmpty() && searchQuery.isNotBlank()) {
                EmptyState(stringResource(R.string.lib_no_match), action = stringResource(R.string.common_clear_search)) { searchQuery = "" }
            } else {
                if (listView || filteredShortcuts.isEmpty()) {
                    GroupedShortcutList(
                        shortcuts = filteredShortcuts,
                        showEmpty = shortcuts.isEmpty(),
                        library = shortcuts,
                        bottom = end,
                        onRun = { viewModel.run(it) },
                        onToggle = { shortcut, on -> viewModel.setEnabled(shortcut, on) },
                        onAdd = { viewModel.add(it) },
                        onOpenDetail = onOpenDetail,
                        menu = { shortcut ->
                            ShortcutMenu(shortcut, viewModel, onEdit, { movingShortcut = it }, { triggersFor = it })
                        },
                    )
                } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = end),
                    verticalArrangement = Arrangement.spacedBy(if (listView) 8.dp else 0.dp),
                ) {
                    items(filteredShortcuts, key = { it.id }, contentType = { if (listView) 1 else 2 }) { shortcut ->
                        ShortcutCard(
                            list = listView,
                            shortcut = shortcut,
                            viewModel = viewModel,
                            onEdit = onEdit,
                            onOpenDetail = onOpenDetail,
                            onMoveToFolder = { movingShortcut = it },
                            onTriggers = { triggersFor = it },
                        )
                    }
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
                    title = { Text(stringResource(R.string.home_shortcut_failed)) },
                    text = { Text(outcome.message) },
                    confirmButton = { TextButton(onClick = viewModel::dismissOutcome) { Text(stringResource(R.string.common_ok)) } },
                )
            else -> viewModel.dismissOutcome()
        }
    }

    viewModel.importError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissImportError,
            title = { Text(stringResource(R.string.lib_import_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissImportError) { Text(stringResource(R.string.common_ok)) } },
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
            title = { Text(stringResource(R.string.lib_trigger_setup_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissWifiPermissionError) { Text(stringResource(R.string.common_ok)) } },
        )
    }

    viewModel.shakePermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissShakePermissionError,
            title = { Text(stringResource(R.string.lib_trigger_setup_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissShakePermissionError) { Text(stringResource(R.string.common_ok)) } },
        )
    }

    viewModel.quickRunPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissQuickRunPermissionError,
            title = { Text(stringResource(R.string.lib_quick_run_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissQuickRunPermissionError) { Text(stringResource(R.string.common_ok)) } },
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
            title = { Text(stringResource(R.string.lib_backup_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissBackupError) { Text(stringResource(R.string.common_ok)) } },
        )
    }

    if (confirmingRestore) {
        AlertDialog(
            onDismissRequest = { confirmingRestore = false },
            title = { Text(stringResource(R.string.lib_restore_confirm_title)) },
            text = { Text(stringResource(R.string.lib_restore_confirm_text)) },
            confirmButton = {
                TextButton(onClick = { confirmingRestore = false; viewModel.restore() }) { Text(stringResource(R.string.lib_restore_action)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRestore = false }) { Text(stringResource(R.string.common_cancel)) }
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

    triggersFor?.let { shortcut ->
        TriggersSheet(
            shortcut = shortcut,
            viewModel = viewModel,
            schedule = triggers.find { it.shortcutId == shortcut.id }?.let { "%d:%02d".format(it.hour, it.minute) },
            onVoicePhrase = { triggersFor = null; voicePhraseShortcut = shortcut },
            onSchedule = { triggersFor = null; schedulingShortcut = shortcut },
            onWifi = { triggersFor = null; wifiTriggerShortcut = shortcut },
            onDismiss = { triggersFor = null },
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
            title = { Text(stringResource(R.string.lib_ai_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissAiError) { Text(stringResource(R.string.common_ok)) } },
        )
    }
}

@Composable
private fun LazyRowFilterChips(folders: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        com.shortcutalter.app.ui.picker.CategoryChip(stringResource(R.string.common_all), null, androidx.compose.ui.graphics.Color.Unspecified, selected == null) { onSelect(null) }
        folders.forEach { folder ->
            com.shortcutalter.app.ui.picker.CategoryChip(folder, Icons.Default.Folder, MaterialTheme.colorScheme.onSurfaceVariant, selected == folder) {
                onSelect(if (selected == folder) null else folder)
            }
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
    onMoveToFolder: (Shortcut) -> Unit,
    onTriggers: (Shortcut) -> Unit,
    list: Boolean = false,
) {
    val titles: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(shortcut.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(
                if (shortcut.enabled) pluralStringResource(R.plurals.lib_action_count, shortcut.actions.size, shortcut.actions.size) else stringResource(R.string.lib_shortcut_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Card(
        onClick = { onOpenDetail(shortcut.id) },
        modifier = Modifier.padding(if (list) 0.dp else 4.dp).fillMaxWidth(),
        shape = SmoothCornerShape(if (list) 18.dp else 22.dp),
        border = glassBorderStroke(),
    ) {
        if (list) {
            Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ShortcutGlyphBadge(shortcut, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                titles(Modifier.weight(1f))
                FilledTonalIconButton(onClick = { viewModel.run(shortcut) }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run)) }
                ShortcutMenu(shortcut, viewModel, onEdit, onMoveToFolder, onTriggers)
            }
            return@Card
        }
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.alpha(if (shortcut.enabled) 1f else 0.45f),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                ShortcutGlyphBadge(shortcut, size = 40.dp)
                Spacer(Modifier.width(8.dp))
                titles(Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            // Same on/off switch as the list rows; Edit moves into the ⋮ menu to make room.
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Switch(
                    checked = shortcut.enabled,
                    onCheckedChange = { viewModel.setEnabled(shortcut, it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = com.shortcutalter.app.ui.theme.LocalGlass.current.accent, checkedBorderColor = androidx.compose.ui.graphics.Color.Transparent),
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { viewModel.run(shortcut) }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run)) }
                ShortcutMenu(shortcut, viewModel, onEdit, onMoveToFolder, onTriggers)
            }
        }
    }
}

/** The ⋮ button and its menu, shared by the grid card and the list row. */
@Composable
private fun ShortcutMenu(
    shortcut: Shortcut,
    viewModel: LibraryViewModel,
    onEdit: (String) -> Unit,
    onMoveToFolder: (Shortcut) -> Unit,
    onTriggers: (Shortcut) -> Unit,
) {
    var open by remember { mutableStateOf(false) }

    @Composable
    fun Entry(label: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) = DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, null) },
        onClick = { open = false; onClick() },
    )

    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.common_more)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Entry(R.string.common_edit, Icons.Default.Edit) { onEdit(shortcut.id) }
            Entry(R.string.triggers_title, Icons.Default.Bolt) { onTriggers(shortcut) }
            Entry(R.string.lib_menu_move_to_folder, Icons.Default.Folder) { onMoveToFolder(shortcut) }
            Entry(R.string.lib_menu_duplicate, Icons.Default.ContentCopy) { viewModel.duplicate(shortcut) }
            Entry(R.string.common_share, Icons.Default.Share) { viewModel.export(shortcut) }
            Entry(R.string.common_delete, Icons.Default.Delete) { viewModel.delete(shortcut) }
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
        title = { Text(stringResource(R.string.lib_move_dialog_title, shortcut.name)) },
        text = {
            Column {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(stringResource(R.string.lib_folder_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existingFolders.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.lib_existing_folders), style = MaterialTheme.typography.labelMedium)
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
            TextButton(onClick = { onSet(folderName); onDismiss() }) { Text(stringResource(R.string.lib_move_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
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
        title = { Text(stringResource(R.string.lib_voice_phrase_dialog_title, shortcut.name)) },
        text = {
            Column {
                Text(stringResource(R.string.lib_voice_phrase_dialog_desc))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text(stringResource(R.string.lib_voice_phrase_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(phrase) }, enabled = phrase.isNotBlank()) { Text(stringResource(R.string.common_set)) }
        },
        dismissButton = {
            Row {
                if (shortcut.voicePhrase != null) TextButton(onClick = onClear) { Text(stringResource(R.string.common_remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}

/** Languages the "Create with AI" mic can listen in — Google's recognizer is told which one
 * up front, since Iraqi Arabic heard with an English model (or the reverse) comes out as
 * nonsense. The BCP-47 tag is what [SystemSpeechSession] passes to `SpeechRecognizer`. */
private enum class AiVoiceLanguage(val tag: String, val labelRes: Int) {
    IRAQI("ar-IQ", R.string.lib_ai_voice_lang_iraqi),
    ENGLISH("en-US", R.string.lib_ai_voice_lang_english),
}

@Composable
private fun AiPromptDialog(
    generating: Boolean,
    onGenerate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var voiceLanguage by remember {
        mutableStateOf(if (Locale.getDefault().language == "ar") AiVoiceLanguage.IRAQI else AiVoiceLanguage.ENGLISH)
    }
    var session by remember { mutableStateOf<SpeechSession?>(null) }
    var voiceError by remember { mutableStateOf<Int?>(null) }
    var voiceLevel by remember { mutableStateOf(0f) }
    var heardSomething by remember { mutableStateOf(false) }
    // True from the mic tap until the user taps the mic again, Generate, or Cancel —
    // Google's recognizer ends its own session at every pause, so while this is set each
    // ended session is replaced by a fresh one instead of the mic going quiet.
    var keepListening by remember { mutableStateOf(false) }
    // Text already finalized in earlier takes; the field shows this plus the live partial.
    var committed by remember { mutableStateOf("") }
    // Back-to-back recognizer failures (busy, client error) — restarted silently a few
    // times, then reported, so a broken recognizer can't spin forever.
    var failStreak by remember { mutableStateOf(0) }
    val listening = keepListening

    fun joined(base: String, text: String) = listOf(base.trim(), text.trim()).filter { it.isNotEmpty() }.joinToString(" ")

    fun releaseSession() {
        session?.release()
        session = null
    }

    fun stopListening() {
        keepListening = false
        voiceLevel = 0f
        releaseSession()
    }

    // Google STT only fills the text field — nothing reaches the AI until Generate is
    // tapped. Speech keeps being appended across pauses until listening is stopped.
    fun listenOnce() {
        val newSession = SystemSpeechSession(context, voiceLanguage.tag, longPauses = true)
        session = newSession
        fun restartIfStillWanted() {
            releaseSession()
            if (!keepListening) return
            scope.launch {
                // Give the previous recognizer a moment to let go of the mic, or the next
                // one fails straight away with "recognizer busy" on some phones.
                delay(RESTART_DELAY_MS)
                if (keepListening && session == null) listenOnce()
            }
        }
        scope.launch {
            newSession.start(object : SpeechSessionListener {
                override fun onPartialText(text: String) {
                    if (session !== newSession) return
                    failStreak = 0
                    prompt = joined(committed, text)
                }

                override fun onFinalText(text: String) {
                    if (session !== newSession) return
                    committed = joined(committed, text)
                    prompt = committed
                    heardSomething = true
                    failStreak = 0
                    voiceLevel = 0f
                    restartIfStillWanted()
                }

                override fun onLevelChanged(level: Float) {
                    if (session === newSession) voiceLevel = level
                }

                override fun onError(kind: SpeechErrorKind, detail: String?) {
                    if (session !== newSession) return
                    prompt = committed
                    voiceLevel = 0f
                    if (kind == SpeechErrorKind.OTHER) failStreak++
                    when {
                        // Silence or an unclear bit mid-request is expected — just keep going.
                        kind == SpeechErrorKind.NO_MATCH -> restartIfStillWanted()
                        kind == SpeechErrorKind.OTHER && failStreak < MAX_FAIL_STREAK -> restartIfStillWanted()
                        else -> {
                            stopListening()
                            voiceError = when (kind) {
                                SpeechErrorKind.NETWORK -> R.string.lib_ai_voice_network
                                SpeechErrorKind.PERMISSION -> R.string.lib_ai_voice_permission
                                else -> R.string.lib_ai_voice_failed
                            }
                        }
                    }
                }
            })
        }
    }

    fun startListening() {
        voiceError = null
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceError = R.string.lib_ai_voice_unavailable
            return
        }
        committed = prompt.trim()
        keepListening = true
        listenOnce()
    }

    val requestMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else voiceError = R.string.lib_ai_voice_permission
    }

    DisposableEffect(Unit) { onDispose { session?.release() } }

    AlertDialog(
        onDismissRequest = { if (!generating) { stopListening(); onDismiss() } },
        title = { Text(stringResource(R.string.lib_ai_dialog_title)) },
        text = {
            Column {
                Text(stringResource(R.string.lib_ai_dialog_desc))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(stringResource(R.string.lib_ai_dialog_label)) },
                    enabled = !generating && !listening,
                    trailingIcon = {
                        Row {
                        if (prompt.isNotEmpty() && !listening) {
                            IconButton(onClick = { prompt = ""; heardSomething = false }, enabled = !generating) {
                                Icon(Icons.Default.Clear, stringResource(R.string.lib_ai_voice_clear))
                            }
                        }
                        IconButton(
                            onClick = {
                                when {
                                    listening -> stopListening()
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                        PackageManager.PERMISSION_GRANTED -> startListening()
                                    else -> requestMic.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !generating,
                        ) {
                            Icon(
                                if (listening) Icons.Default.MicOff else Icons.Default.Mic,
                                stringResource(if (listening) R.string.lib_ai_voice_stop else R.string.lib_ai_voice_start),
                                tint = if (listening) MaterialTheme.colorScheme.error else LocalContentColor.current,
                            )
                        }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    AiVoiceLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = voiceLanguage == lang,
                            onClick = { voiceLanguage = lang },
                            label = { Text(stringResource(lang.labelRes)) },
                            enabled = !listening && !generating,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
                if (listening) {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.lib_ai_voice_listening), color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { voiceLevel }, modifier = Modifier.fillMaxWidth())
                } else if (heardSomething && !generating) {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.lib_ai_voice_review), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                voiceError?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error)
                }
                if (generating) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.lib_ai_generating))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { stopListening(); onGenerate(prompt) }, enabled = !generating && prompt.isNotBlank()) {
                Text(stringResource(R.string.lib_ai_generate_action))
            }
        },
        dismissButton = {
            TextButton(onClick = { stopListening(); onDismiss() }, enabled = !generating) { Text(stringResource(R.string.common_cancel)) }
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
        title = { Text(stringResource(R.string.lib_wifi_dialog_title, shortcut.name)) },
        text = {
            Column {
                Text(stringResource(R.string.lib_wifi_dialog_desc))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text(stringResource(R.string.lib_wifi_ssid_label)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(ssid) }, enabled = ssid.isNotBlank()) { Text(stringResource(R.string.common_set)) }
        },
        dismissButton = {
            Row {
                if (existingSsid != null) TextButton(onClick = onClear) { Text(stringResource(R.string.common_remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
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
        title = { Text(stringResource(R.string.lib_schedule_dialog_title, shortcut.name)) },
        text = {
            Column {
                Text(stringResource(R.string.lib_schedule_dialog_desc))
                Spacer(Modifier.height(12.dp))
                Row {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.lib_hour_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.lib_minute_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(hour!!, minute!!) }, enabled = valid) { Text(stringResource(R.string.common_set)) }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton(onClick = onClear) { Text(stringResource(R.string.common_remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}

private const val RESTART_DELAY_MS = 250L
private const val MAX_FAIL_STREAK = 5
