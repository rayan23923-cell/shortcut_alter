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
import com.shortcutalter.app.ui.picker.ActionChips
import com.shortcutalter.app.ui.picker.CategoryChip
import androidx.compose.foundation.border
import androidx.compose.ui.draw.rotate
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
import com.shortcutalter.app.ui.theme.Icon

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
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // The automation editor's top card: the whole thing as one line of tiles.
                    item { StepsSummary(shortcut, viewModel.registry) }
                    item { Spacer(Modifier.height(10.dp)) }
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
                                val summary = stepSummary(step, stringResource(R.string.param_previous_result)) { ParamText.choice(context, it) }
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
                    // Picking the next step the way an automation picks its "Do": chips.
                    item { Spacer(Modifier.height(14.dp)) }
                    item { SectionCaption(stringResource(R.string.editor_quick_add)) }
                    item {
                        val quick = remember(viewModel.registry) {
                            QUICK_ACTIONS.mapNotNull { viewModel.registry.definition(it) }
                        }
                        Column {
                            ActionChips(quick, onPick = { action ->
                                val before = shortcut.actions.size
                                viewModel.addAction(action.type)
                                // Straight into its settings when it has any, like the rule editor
                                // opening the time picker as soon as "At a time" is chosen.
                                viewModel.shortcut.actions.getOrNull(before)?.let { added ->
                                    if (action.params.isNotEmpty()) editingStep = added
                                }
                            })
                            Spacer(Modifier.height(8.dp))
                            CategoryChip(stringResource(R.string.editor_all_actions), Icons.Default.Apps, LocalGlass.current.accent, false, onOpenPicker)
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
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
private fun stepSummary(step: ActionStep, previousLabel: String, choice: (String) -> String): String =
    step.params.values.filter { it.isNotBlank() }
        .joinToString(" · ") { if (it.trim() == "{{input}}") previousLabel else choice(it.replace('\n', ' ')) }

/** The most-used actions, offered as chips under the steps; everything else is one tap
 * away behind "All actions". Types missing from the registry are simply skipped. */
private val QUICK_ACTIONS = listOf(
    "apps.open_app", "web.open_url", "device.torch", "device.set_ringer_mode", "device.set_volume",
    "device.set_timer", "device.set_alarm", "communication.call", "communication.send_sms",
    "interaction.notify", "interaction.show_result", "media.speak_text", "device.battery_level", "device.vibrate",
)

/** The shortcut at a glance, like the rule sentence card: its badge, then each step's tile
 * joined by thin chevrons (the first few, then "+N"). */
@Composable
private fun StepsSummary(shortcut: com.shortcutalter.core.model.Shortcut, registry: com.shortcutalter.core.engine.ActionRegistry) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val categories = shortcut.actions.mapNotNull { registry.definition(it.type)?.category }
    Column(Modifier.fillMaxWidth().glass(SmoothCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShortcutGlyphBadge(shortcut, size = 34.dp)
            categories.take(4).forEach { c ->
                Icon(Icons.Default.ChevronLeft, null, tint = muted.copy(alpha = 0.6f), modifier = Modifier.size(16.dp).rotate(if (rtl) 0f else 180f))
                IconTile(ActionStyle.icon(c), ActionStyle.tint(c), 34.dp)
            }
            if (categories.size > 4) {
                Spacer(Modifier.width(8.dp))
                Text("+${categories.size - 4}", style = MaterialTheme.typography.labelLarge, color = muted)
            }
            if (categories.isEmpty()) {
                Icon(Icons.Default.ChevronLeft, null, tint = muted.copy(alpha = 0.6f), modifier = Modifier.size(16.dp).rotate(if (rtl) 0f else 180f))
                Box(Modifier.size(34.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SmoothCornerShape(10.dp)))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(shortcut.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (shortcut.actions.isEmpty()) stringResource(R.string.editor_empty_body) else androidx.compose.ui.res.pluralStringResource(R.plurals.lib_action_count, shortcut.actions.size, shortcut.actions.size),
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
        )
    }
}
