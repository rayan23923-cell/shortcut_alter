package com.shortcutalter.app.ui.editor

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.app.ui.ResultBanner
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.ai.AiReviewBanner
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onOpenPicker: () -> Unit,
    onBack: () -> Unit,
    aiGenerated: Boolean = false,
) {
    var editingStep by remember { mutableStateOf<ActionStep?>(null) }
    var pickingIcon by remember { mutableStateOf(false) }
    val shortcut = viewModel.shortcut

    // Drag-to-reorder, on top of StepReorder.moveUp/moveDown (the up/down buttons'
    // own, already-correct move logic — dragging just translates gesture position
    // into the same calls, per docs/ROADMAP.md's Phase 2 note). Tracked by step id,
    // not index: re-deriving the current index from the live action list on every
    // threshold crossing (rather than assuming +1/-1) is what keeps this correct when
    // a whole nested block — not just a single leaf row — moves as one unit.
    // Known simplification: rowHeightPx is a fixed approximation, not each row's real
    // measured height, so a block row (title + params summary) taller than a plain
    // leaf can feel slightly off — the same "item-height variance" caveat this
    // roadmap item always carried; verify the feel on a real device.
    var draggingStepId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 72.dp.toPx() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        ShortcutGlyphBadge(shortcut, size = 36.dp, onClick = { pickingIcon = true })
                        OutlinedTextField(
                            value = shortcut.name,
                            onValueChange = viewModel::rename,
                            singleLine = true,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    IconButton(onClick = viewModel::undo, enabled = viewModel.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.editor_undo))
                    }
                    IconButton(onClick = viewModel::redo, enabled = viewModel.canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.editor_redo))
                    }
                    IconButton(onClick = { viewModel.save(); onBack() }) { Icon(Icons.Default.Check, stringResource(R.string.editor_save)) }
                },
            )
        },
        // Play button at the bottom, same position as iOS Shortcuts' own editor toolbar
        // (undo/redo already live in the top bar above) — a test-run of the shortcut as
        // it currently stands, unsaved edits included.
        bottomBar = {
            BottomAppBar(
                actions = {
                    IconButton(onClick = viewModel::run) { Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run)) }
                },
                floatingActionButton = {
                    FloatingActionButton(onClick = onOpenPicker) { Icon(Icons.Default.Add, stringResource(R.string.editor_add_action)) }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                if (aiGenerated) {
                    AiReviewBanner(
                        shortcutName = shortcut.name,
                        stepSummary = shortcut.actions.joinToString(" → ") { it.type },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                viewModel.blockError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
                }
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(shortcut.actions, key = { _, step -> step.id }) { index, step ->
                        val definition = viewModel.registry.definition(step.type)
                        val isDragging = draggingStepId == step.id
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(start = (16 + viewModel.indentLevels[index] * 20).dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                                .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                                .zIndex(if (isDragging) 1f else 0f),
                        ) {
                            // UI Redesign Phase ز (docs/UI_REDESIGN_PLAN.md): a small numbered
                            // badge per step, matching the mockup's numbered action list —
                            // purely additive, doesn't touch reorder/indent/undo-redo logic.
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(24.dp).align(androidx.compose.ui.Alignment.CenterVertically),
                            ) {
                                Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    Text(
                                        "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            ElevatedCard(
                                onClick = { if (definition?.params?.isNotEmpty() == true) editingStep = step },
                                elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (isDragging) 8.dp else 1.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    val context = LocalContext.current
                                    Text(definition?.localizedTitle(context) ?: step.type, style = MaterialTheme.typography.titleSmall)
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
                                Icon(
                                    Icons.Default.DragHandle,
                                    contentDescription = stringResource(R.string.editor_drag_to_reorder),
                                    modifier = Modifier
                                        .align(androidx.compose.ui.Alignment.CenterVertically)
                                        .pointerInput(step.id) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { draggingStepId = step.id; dragOffsetY = 0f },
                                                onDragEnd = { draggingStepId = null; dragOffsetY = 0f },
                                                onDragCancel = { draggingStepId = null; dragOffsetY = 0f },
                                                onDrag = onDrag@{ change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    val currentIndex = shortcut.actions.indexOfFirst { it.id == step.id }
                                                    if (currentIndex < 0) return@onDrag
                                                    if (dragOffsetY > rowHeightPx && viewModel.canReorder(currentIndex)) {
                                                        viewModel.moveDown(currentIndex)
                                                        dragOffsetY -= rowHeightPx
                                                    } else if (dragOffsetY < -rowHeightPx && viewModel.canReorder(currentIndex)) {
                                                        viewModel.moveUp(currentIndex)
                                                        dragOffsetY += rowHeightPx
                                                    }
                                                },
                                            )
                                        },
                                )
                                IconButton(onClick = { viewModel.moveUp(index) }) { Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.editor_move_up)) }
                                IconButton(onClick = { viewModel.moveDown(index) }) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.editor_move_down)) }
                                IconButton(onClick = { viewModel.removeAt(index) }) { Icon(Icons.Default.Delete, stringResource(R.string.common_remove)) }
                            }
                        }
                    }
                }
            }

            viewModel.lastRunOutcome?.let { outcome ->
                val shown = (outcome as? RunResult.Success)?.presentableOutput
                if (shown != null) {
                    ResultBanner(
                        value = shown,
                        onDismiss = viewModel::dismissOutcome,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(16.dp),
                    )
                } else if (outcome !is RunResult.Failure) {
                    viewModel.dismissOutcome()
                }
            }
        }
    }

    viewModel.runningInteraction?.let { RunPromptHost(it) }

    viewModel.lastRunOutcome?.let { outcome ->
        if (outcome is RunResult.Failure) {
            AlertDialog(
                onDismissRequest = viewModel::dismissOutcome,
                title = { Text(stringResource(R.string.home_shortcut_failed)) },
                text = { Text(outcome.message) },
                confirmButton = { TextButton(onClick = viewModel::dismissOutcome) { Text(stringResource(R.string.common_ok)) } },
            )
        }
    }

    if (pickingIcon) {
        IconPickerDialog(
            currentGlyph = shortcut.glyph,
            currentColor = shortcut.color,
            onPick = { glyph, color -> viewModel.setIcon(glyph, color) },
            onDismiss = { pickingIcon = false },
        )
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
