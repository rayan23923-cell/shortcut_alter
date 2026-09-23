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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.model.Shortcut

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onCreate: (Shortcut) -> Unit,
    onEdit: (String) -> Unit,
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shortcuts") },
                actions = {
                    IconButton(onClick = { viewModel.import() }) { Icon(Icons.Default.FileUpload, "Import shortcut") }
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
}
