package com.shortcutalter.app.ui.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shortcutalter.core.model.ActionStep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onOpenPicker: () -> Unit,
    onBack: () -> Unit,
) {
    var editingStep by remember { mutableStateOf<ActionStep?>(null) }
    val shortcut = viewModel.shortcut

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = shortcut.name,
                        onValueChange = viewModel::rename,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = viewModel::undo, enabled = viewModel.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, "Undo")
                    }
                    IconButton(onClick = viewModel::redo, enabled = viewModel.canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, "Redo")
                    }
                    IconButton(onClick = { viewModel.save(); onBack() }) { Icon(Icons.Default.Check, "Save") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenPicker) { Icon(Icons.Default.Add, "Add action") }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            viewModel.blockError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
            }
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(shortcut.actions, key = { _, step -> step.id }) { index, step ->
                    val definition = viewModel.registry.definition(step.type)
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(start = (16 + viewModel.indentLevels[index] * 20).dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        ElevatedCard(
                            onClick = { if (definition?.params?.isNotEmpty() == true) editingStep = step },
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(definition?.title ?: step.type, style = MaterialTheme.typography.titleSmall)
                                if (step.params.isNotEmpty()) {
                                    Text(
                                        step.params.entries.joinToString { "${it.key}=${it.value}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        if (viewModel.canReorder(index)) {
                            IconButton(onClick = { viewModel.moveUp(index) }) { Icon(Icons.Default.KeyboardArrowUp, "Move up") }
                            IconButton(onClick = { viewModel.moveDown(index) }) { Icon(Icons.Default.KeyboardArrowDown, "Move down") }
                            IconButton(onClick = { viewModel.removeAt(index) }) { Icon(Icons.Default.Delete, "Remove") }
                        }
                    }
                }
            }
        }
    }

    editingStep?.let { step ->
        val definition = viewModel.registry.definition(step.type)
        if (definition != null) {
            StepParamSheet(
                step = step,
                definition = definition,
                onDismiss = { editingStep = null },
                onSave = { params -> viewModel.updateParams(step.id, params); editingStep = null },
            )
        }
    }
}
