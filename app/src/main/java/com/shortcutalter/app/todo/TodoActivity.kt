package com.shortcutalter.app.todo

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.data.TaskRepository
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.widget.glass.WidgetFonts
import com.shortcutalter.core.model.Task
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * The checklist behind the to-do widget, laid out like a checklist note: drag the handle to
 * reorder, tap an item's text to edit it, Enter starts the next item. While an item is being
 * edited a bar offers bold / italic / underline / heading sizes and moving it up or down.
 * The list's font (also used by the widgets) is picked from the top bar. Opened with
 * [EXTRA_ADD] to start a new item straight away.
 */
class TodoActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        val focusAdd = intent?.getBooleanExtra(EXTRA_ADD, false) == true
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) {
                TodoScreen(container.taskRepository, focusAdd, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_ADD = "add"
    }
}

private fun newTask() = Task(UUID.randomUUID().toString(), "", createdAt = System.currentTimeMillis())

@Composable
private fun fontFamilyFor(key: String): FontFamily? {
    val context = LocalContext.current
    return remember(key) {
        if (key.isBlank()) null else FontFamily(WidgetFonts.typeface(context, WidgetFonts.byKey(key)))
    }
}

private fun Task.textStyle(base: TextStyle, family: FontFamily?): TextStyle = base.copy(
    fontFamily = family ?: base.fontFamily,
    fontWeight = if (bold) FontWeight.Bold else base.fontWeight,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    fontSize = base.fontSize * Task.scaleOf(size),
    textDecoration = when {
        done && underline -> TextDecoration.combine(listOf(TextDecoration.LineThrough, TextDecoration.Underline))
        done -> TextDecoration.LineThrough
        underline -> TextDecoration.Underline
        else -> null
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoScreen(repo: TaskRepository, focusAdd: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val tasks by repo.tasks.collectAsStateWithLifecycle()
    val fontKey by remember { TodoFont.observe(context) }.collectAsStateWithLifecycle()
    val family = fontFamilyFor(fontKey)
    val scope = rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val open = tasks.filter { !it.done }
    val done = tasks.filter { it.done }

    var focusedId by remember { mutableStateOf<String?>(null) }
    var pendingFocus by remember { mutableStateOf<String?>(null) }
    val requesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var showDone by remember { mutableStateOf(true) }
    var fontSheet by remember { mutableStateOf(false) }

    // Drag to reorder: a local order while dragging, written back when the drag ends.
    val order = remember { mutableStateListOf<String>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val tops = remember { mutableStateMapOf<String, Float>() }
    // While a finished drag is being saved, keep the dropped order (no snap back).
    var settling by remember { mutableStateOf(false) }
    if (dragging == null && !settling) {
        val ids = open.map { it.id }
        if (order.toList() != ids) { order.clear(); order.addAll(ids) }
    }

    fun addAfter(afterId: String?) {
        val task = newTask()
        pendingFocus = task.id
        scope.launch { if (afterId == null) repo.add(task) else repo.addAfter(afterId, task) }
    }
    LaunchedEffect(Unit) { if (focusAdd) addAfter(null) }
    LaunchedEffect(pendingFocus, tasks) {
        val id = pendingFocus ?: return@LaunchedEffect
        if (tasks.any { it.id == id }) {
            delay(30)
            runCatching { requesters[id]?.requestFocus() }
            pendingFocus = null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.todo_title), fontWeight = FontWeight.Bold, fontFamily = family) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) } },
                actions = {
                    IconButton(onClick = { fontSheet = true }) { Icon(Icons.Filled.TextFields, stringResource(R.string.todo_font)) }
                    if (done.isNotEmpty()) TextButton(onClick = { scope.launch { repo.clearDone() } }) { Text(stringResource(R.string.todo_clear_done)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            val task = tasks.firstOrNull { it.id == focusedId && !it.done }
            if (task != null) {
                FormatBar(
                    task = task,
                    canUp = order.indexOf(task.id) > 0,
                    canDown = order.indexOf(task.id) in 0 until order.lastIndex,
                    onStyle = { change -> scope.launch { repo.update(task.id, change) } },
                    onMove = { delta -> scope.launch { repo.moveOpen(task.id, order.indexOf(task.id) + delta) } },
                    onDelete = { scope.launch { repo.delete(task.id) } },
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)
                // Dragging is tracked here, on the list, not on the row being moved: the row
                // is shifted while it is dragged, and a gesture read on a moving row sees the
                // finger stand still. Only a touch on a row's handle (the start edge) drags;
                // anything else falls through to scrolling and editing.
                .pointerInput(rtl) {
                    val handle = 38.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val onHandle = if (rtl) down.position.x > size.width - handle else down.position.x < handle
                        if (!onHandle) return@awaitEachGesture
                        val id = order.firstOrNull { rid ->
                            val top = tops[rid] ?: return@firstOrNull false
                            down.position.y >= top && down.position.y < top + (heights[rid] ?: 0)
                        } ?: return@awaitEachGesture
                        down.consume()
                        focusManager.clearFocus()
                        dragging = id
                        dragOffset = 0f
                        val finished = drag(down.id) { change ->
                            dragOffset += change.positionChange().y
                            change.consume()
                            val i = order.indexOf(id)
                            val next = order.getOrNull(i + 1)
                            val prev = order.getOrNull(i - 1)
                            if (next != null && dragOffset > (heights[next] ?: 0) / 2f) {
                                order.removeAt(i); order.add(i + 1, id); dragOffset -= heights[next] ?: 0
                            } else if (prev != null && dragOffset < -(heights[prev] ?: 0) / 2f) {
                                order.removeAt(i); order.add(i - 1, id); dragOffset += heights[prev] ?: 0
                            }
                        }
                        val to = order.indexOf(id)
                        settling = finished
                        dragging = null
                        dragOffset = 0f
                        if (finished) scope.launch { try { repo.moveOpen(id, to) } finally { settling = false } }
                    }
                },
        ) {
            order.forEach { id ->
                val task = open.firstOrNull { it.id == id } ?: return@forEach
                // Keyed, so a row keeps its own state and its running drag gesture when it
                // changes places (unkeyed, the gesture stayed with the old slot).
                key(id) {
                val isDragged = dragging == id
                val requester = requesters.getOrPut(id) { FocusRequester() }
                Box(
                    Modifier.zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) dragOffset else 0f
                            shadowElevation = if (isDragged) 12.dp.toPx() else 0f
                            shape = RoundedCornerShape(14.dp)
                            clip = isDragged
                        }
                        .then(if (isDragged) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier)
                        .onSizeChanged { heights[id] = it.height }
                        .onPlaced { if (dragging != id) tops[id] = it.positionInParent().y },
                ) {
                    ItemRow(
                        task = task,
                        family = family,
                        focusRequester = requester,
                        focused = focusedId == id,
                        onFocus = { has -> if (has) focusedId = id else if (focusedId == id) focusedId = null },
                        onToggle = { scope.launch { repo.toggle(id) } },
                        onText = { text -> scope.launch { repo.update(id) { it.copy(text = text) } } },
                        onEnter = { addAfter(id) },
                        onDelete = { scope.launch { repo.delete(id) } },
                        dragHandle = Modifier,
                    )
                }
                }
            }

            // "+ List item"
            Row(
                Modifier.fillMaxWidth().clickable { addAfter(open.lastOrNull()?.id) }.padding(start = 34.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.todo_list_item), color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = family)
            }

            if (done.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { showDone = !showDone }.padding(start = 34.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (showDone) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        pluralStringResource(R.plurals.todo_ticked_count, done.size, done.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (showDone) {
                    done.forEach { task ->
                        ItemRow(
                            task = task,
                            family = family,
                            focusRequester = requesters.getOrPut(task.id) { FocusRequester() },
                            focused = false,
                            onFocus = {},
                            onToggle = { scope.launch { repo.toggle(task.id) } },
                            onText = { text -> scope.launch { repo.update(task.id) { it.copy(text = text) } } },
                            onEnter = {},
                            onDelete = { scope.launch { repo.delete(task.id) } },
                            dragHandle = null,
                        )
                    }
                }
            }
            if (tasks.isEmpty()) {
                Text(
                    stringResource(R.string.todo_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 34.dp, top = 12.dp),
                )
            }
            Spacer(Modifier.height(80.dp))
        }
    }

    if (fontSheet) {
        ModalBottomSheet(onDismissRequest = { fontSheet = false }) {
            FontList(selected = fontKey) { key -> TodoFont.set(context, key) }
        }
    }
}

@Composable
private fun ItemRow(
    task: Task,
    family: FontFamily?,
    focusRequester: FocusRequester,
    focused: Boolean,
    onFocus: (Boolean) -> Unit,
    onToggle: () -> Unit,
    onText: (String) -> Unit,
    onEnter: () -> Unit,
    onDelete: () -> Unit,
    dragHandle: Modifier?,
) {
    // Edits are kept locally and saved shortly after typing stops.
    var text by remember(task.id) { mutableStateOf(task.text) }
    var wasFocused by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(task.text) { if (!focused) text = task.text }
    LaunchedEffect(text) {
        if (text != task.text) { delay(400); onText(text) }
    }
    val ink = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Surface(color = if (focused) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else Color.Transparent, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dragHandle != null) {
                Icon(
                    Icons.Filled.DragIndicator,
                    stringResource(R.string.todo_drag),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = dragHandle.padding(6.dp).size(22.dp),
                )
            } else {
                Spacer(Modifier.width(34.dp))
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(40.dp)) {
                Icon(
                    if (task.done) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = text,
                onValueChange = { v ->
                    // A pasted or typed line break starts a new item, like Enter.
                    if (v.contains('\n')) { text = v.replace("\n", ""); onEnter() } else text = v
                },
                textStyle = task.textStyle(MaterialTheme.typography.bodyLarge.copy(color = ink), family),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { onEnter() }),
                modifier = Modifier.weight(1f).padding(vertical = 10.dp).focusRequester(focusRequester)
                    .onFocusChanged {
                        onFocus(it.isFocused)
                        if (it.isFocused) wasFocused = true
                        else if (wasFocused) {
                            // Leaving an item that was left empty drops it, as a note does.
                            if (text.isBlank() && !task.done) onDelete() else if (text != task.text) onText(text)
                        }
                    },
            )
            IconButton(onClick = onDelete, modifier = Modifier.alpha(if (focused || task.done) 1f else 0f).size(40.dp)) {
                Icon(Icons.Filled.Close, stringResource(R.string.todo_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun FormatBar(
    task: Task,
    canUp: Boolean,
    canDown: Boolean,
    onStyle: ((Task) -> Task) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().imePadding()) {
        Row(
            Modifier.navigationBarsPadding().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconToggleButton(checked = task.bold, onCheckedChange = { onStyle { it.copy(bold = !it.bold) } }) {
                Icon(Icons.Filled.FormatBold, stringResource(R.string.todo_bold))
            }
            IconToggleButton(checked = task.italic, onCheckedChange = { onStyle { it.copy(italic = !it.italic) } }) {
                Icon(Icons.Filled.FormatItalic, stringResource(R.string.todo_italic))
            }
            IconToggleButton(checked = task.underline, onCheckedChange = { onStyle { it.copy(underline = !it.underline) } }) {
                Icon(Icons.Filled.FormatUnderlined, stringResource(R.string.todo_underline))
            }
            listOf(
                Task.SIZE_HEADING to R.string.todo_heading,
                Task.SIZE_SUBHEADING to R.string.todo_subheading,
                Task.SIZE_NORMAL to R.string.todo_normal_text,
            ).forEach { (size, label) ->
                FilterChip(selected = task.size == size, onClick = { onStyle { it.copy(size = size) } }, label = { Text(stringResource(label)) })
            }
            IconButton(onClick = { onMove(-1) }, enabled = canUp) { Icon(Icons.Filled.ArrowUpward, stringResource(R.string.todo_move_up)) }
            IconButton(onClick = { onMove(1) }, enabled = canDown) { Icon(Icons.Filled.ArrowDownward, stringResource(R.string.todo_move_down)) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Close, stringResource(R.string.todo_delete)) }
        }
    }
}

@Composable
private fun FontList(selected: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val arabic = remember { context.resources.configuration.locales[0].language == "ar" }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(stringResource(R.string.todo_font), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(R.string.todo_font_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        val entries = listOf(WidgetFonts.DEFAULT_KEY to stringResource(R.string.todo_font_system)) +
            WidgetFonts.all.map { it.key to if (arabic) it.nameAr else it.nameEn }
        LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
            items(entries, key = { it.first }) { (key, name) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(key) }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$name  ·  ${stringResource(R.string.todo_title)}",
                        fontFamily = fontFamilyFor(key),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (key == selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(12.dp))
    }
}
