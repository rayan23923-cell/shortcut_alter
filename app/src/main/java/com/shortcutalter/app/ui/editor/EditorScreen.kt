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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import com.shortcutalter.app.ui.automation.IconTile
import com.shortcutalter.app.ui.automation.PrimaryCapsule
import com.shortcutalter.app.ui.automation.SectionCaption
import com.shortcutalter.app.ui.picker.ActionStyle
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glass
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
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShortcutGlyphBadge(shortcut, size = 36.dp, onClick = { pickingIcon = true })
                        TextField(
                            value = shortcut.name,
                            onValueChange = viewModel::rename,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier.weight(1f).padding(start = 10.dp).glass(SmoothCornerShape(16.dp)),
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
                    IconButton(onClick = { viewModel.save(); onBack() }) {
                        Icon(Icons.Default.Check, stringResource(R.string.editor_save), tint = LocalGlass.current.accent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        // Same bottom bar as the Automations screen: one wide accent capsule for the main
        // thing (add a step) and a round glass button beside it (test-run, unsaved edits
        // included).
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrimaryCapsule(stringResource(R.string.editor_add_action), Modifier.weight(1f), leading = Icons.Default.Add, onClick = onOpenPicker)
                Spacer(Modifier.size(12.dp))
                Box(
                    Modifier.size(52.dp).glass(CircleShape) { viewModel.run() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run), tint = LocalGlass.current.accent) }
            }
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
                if (shortcut.actions.isEmpty()) {
                    EmptySteps(Modifier.weight(1f), onOpenPicker)
                }
                LazyColumn(
                    Modifier.weight(1f, fill = shortcut.actions.isNotEmpty()),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (shortcut.actions.isNotEmpty()) {
                        item { SectionCaption(stringResource(R.string.editor_steps_caption, shortcut.actions.size)) }
                    }
                    itemsIndexed(shortcut.actions, key = { _, step -> step.id }) { index, step ->
                        val definition = viewModel.registry.definition(step.type)
                        val isDragging = draggingStepId == step.id
                        var menu by remember { mutableStateOf(false) }
                        val context = LocalContext.current
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(start = (viewModel.indentLevels[index] * 18).dp)
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    if (isDragging) { scaleX = 1.02f; scaleY = 1.02f }
                                }
                                .zIndex(if (isDragging) 1f else 0f)
                                .glass(SmoothCornerShape(18.dp)) { if (definition?.params?.isNotEmpty() == true) editingStep = step }
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val category = definition?.category
                            if (category != null) {
                                IconTile(ActionStyle.icon(category), ActionStyle.tint(category), 34.dp)
                            } else {
                                IconTile(Icons.AutoMirrored.Filled.HelpOutline, MaterialTheme.colorScheme.onSurfaceVariant, 34.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    definition?.localizedTitle(context) ?: step.type,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val summary = stepSummary(step, stringResource(R.string.editor_param_uses_previous))
                                if (summary.isNotEmpty()) {
                                    Text(
                                        summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                            if (viewModel.canReorder(index)) {
                                Icon(
                                    Icons.Default.DragHandle,
                                    contentDescription = stringResource(R.string.editor_drag_to_reorder),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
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
                                Box {
                                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.common_more)) }
                                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.editor_move_up)) },
                                            leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, null) },
                                            onClick = { menu = false; viewModel.moveUp(index) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.editor_move_down)) },
                                            leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, null) },
                                            onClick = { menu = false; viewModel.moveDown(index) },
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.common_remove), color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = { menu = false; viewModel.removeAt(index) },
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.width(8.dp))
                            }
                        }
                    }
                }
            }

            viewModel.lastRunOutcome?.let { outcome ->
                if (outcome is RunResult.Success && outcome.output != Value.Empty) {
                    ResultBanner(
                        value = outcome.output,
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

/** The step's filled-in values on one line ("10 · Hello"), the previous result's token
 * spelt out, instead of raw `key=value` pairs. */
private fun stepSummary(step: ActionStep, previousLabel: String): String =
    step.params.values.filter { it.isNotBlank() }
        .joinToString(" · ") { if (it.trim() == "{{input}}") previousLabel else it.replace('\n', ' ') }

@Composable
private fun EmptySteps(modifier: Modifier, onAdd: () -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(64.dp).glass(SmoothCornerShape(20.dp), onAdd),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Add, null, tint = LocalGlass.current.accent, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.editor_empty_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.editor_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
