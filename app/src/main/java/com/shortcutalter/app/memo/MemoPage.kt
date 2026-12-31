package com.shortcutalter.app.memo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.automation.TonalPill
import com.shortcutalter.app.ui.theme.EmptyState
import com.shortcutalter.app.ui.theme.GlassDefaults
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.app.ui.theme.pressScale
import com.shortcutalter.core.memo.MemoText
import com.shortcutalter.core.memo.MemoWord
import com.shortcutalter.core.memo.VoiceMemo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Whether the recogniser can turn sound into text on this phone now. */
internal sealed interface ModelState {
    data object Ready : ModelState
    data object Unsupported : ModelState
    data class Missing(val megabytes: Int) : ModelState
    data class Downloading(val percent: Int) : ModelState
}

/** What the memo's page can ask for. */
internal interface MemoActions {
    fun back() = Unit
    fun play(fromMs: Int, toMs: Int, clip: Boolean, slow: Boolean = false) = Unit
    fun stop() = Unit

    /** A new text for a word; null takes the word out. */
    fun change(index: Int, text: String?) = Unit
    fun undo() = Unit
    fun hearAgain() = Unit
    fun download() = Unit
    fun languages() = Unit
    fun copy() = Unit
    fun shareText() = Unit
    fun shareSound() = Unit
    fun delete() = Unit
}

/**
 * One memo: its text, where every word can be tapped, over the player. A tapped word opens the
 * [WordPanel] in the player's place, and is played at once.
 */
@Composable
internal fun MemoPage(
    entry: MemoEntry,
    place: MemoPlayer.Place?,
    sound: MemoSound?,
    learned: Map<String, List<String>>,
    vocabulary: Map<String, Int>,
    model: ModelState,
    canUndo: Boolean,
    actions: MemoActions,
    picked: Int? = null,
) {
    val hearing = entry.work as? MemoEntry.Work.Hearing
    val memo = if (hearing != null) VoiceMemo("", hearing.words) else entry.memo
    val words = memo?.words.orEmpty()
    // Words can only be changed once the text is complete.
    var chosen by remember(entry.name, hearing == null) { mutableStateOf(picked) }
    if ((chosen ?: 0) >= words.size) chosen = null
    fun hear(i: Int, slow: Boolean = false) = if (i in words.indices) MemoText.clip(words, i).let { actions.play(it.first, it.last, true, slow) } else Unit
    fun choose(i: Int?) {
        chosen = i
        if (i == null) actions.stop() else hear(i)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().navigationBarsPadding()) {
        TopBar(entry, canUndo, model, actions)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                words.isNotEmpty() -> Words(memo!!, chosen, place?.takeUnless { it.clip }?.ms, hearing != null) { if (hearing == null) choose(it) }
                hearing != null -> Unit
                memo != null -> EmptyState(stringResource(R.string.memo_no_words_long), Modifier.align(Alignment.Center), stringResource(R.string.memo_hear_again), actions::hearAgain)
                model is ModelState.Unsupported -> EmptyState(stringResource(R.string.memo_unsupported), Modifier.align(Alignment.Center))
                model is ModelState.Missing -> EmptyState(
                    stringResource(R.string.memo_needs_model), Modifier.align(Alignment.Center),
                    stringResource(R.string.memo_download, model.megabytes), actions::download,
                )
                model is ModelState.Downloading -> EmptyState(stringResource(R.string.memo_downloading, model.percent), Modifier.align(Alignment.Center))
                entry.work == MemoEntry.Work.Failed -> EmptyState(stringResource(R.string.memo_failed), Modifier.align(Alignment.Center), stringResource(R.string.memo_hear_again), actions::hearAgain)
            }
        }
        if (hearing != null) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hearingText(hearing), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (hearing.done > 0f) LinearProgressIndicator(progress = { hearing.done }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        AnimatedContent(chosen != null, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) }, label = "bottom") { word ->
            val i = chosen
            if (word && i != null && i < words.size) {
                WordPanel(
                    words, i, sound, place?.takeIf { it.clip }?.ms,
                    choices = remember(words, i, learned) { MemoText.choices(words, i, learned) },
                    vocabulary = vocabulary,
                    onHear = { hear(i) }, onSlow = { hear(i, slow = true) },
                    onAround = { actions.play(MemoText.clip(words, (i - 2).coerceAtLeast(0)).first, MemoText.clip(words, (i + 2).coerceAtMost(words.lastIndex)).last, true) },
                    onMove = ::choose,
                    onChange = { actions.change(i, it) },
                    onClose = { choose(null) },
                )
            } else {
                PlayerBar(entry.durationMs, sound, place?.takeUnless { it.clip }?.ms, actions)
            }
        }
    }
}

@Composable
private fun TopBar(entry: MemoEntry, canUndo: Boolean, model: ModelState, actions: MemoActions) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val hasText = entry.memo?.words?.isNotEmpty() == true && entry.work !is MemoEntry.Work.Hearing
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = actions::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
        Text(stringResource(R.string.memo_one), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (canUndo) IconButton(onClick = actions::undo) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.common_undo)) }
        if (hasText) IconButton(onClick = actions::copy) { Icon(Icons.Default.ContentCopy, stringResource(R.string.memo_copy)) }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.common_more)) }
            DropdownMenu(menu, { menu = false }) {
                @Composable fun item(label: Int, action: () -> Unit) = DropdownMenuItem({ Text(stringResource(label)) }, { menu = false; action() })
                if (hasText) item(R.string.memo_share_text, actions::shareText)
                item(R.string.memo_share_sound, actions::shareSound)
                if (model == ModelState.Ready && entry.work !is MemoEntry.Work.Hearing) {
                    item(R.string.memo_hear_again) { if (entry.memo?.words.orEmpty().any { it.heard != null }) confirm = true else actions.hearAgain() }
                }
                item(R.string.memo_language, actions::languages)
                item(R.string.common_delete, actions::delete)
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.memo_hear_again)) },
        text = { Text(stringResource(R.string.memo_hear_again_confirm)) },
        confirmButton = { TextButton({ confirm = false; actions.hearAgain() }) { Text(stringResource(R.string.memo_hear_again)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** The text. [now]: where the memo is playing; its word is lit and kept in sight. */
@Composable
private fun Words(memo: VoiceMemo, chosen: Int?, now: Int?, growing: Boolean, onWord: (Int) -> Unit) {
    val paragraphs = remember(memo) { memo.paragraphs() }
    val said = if (now == null) -1 else MemoText.wordAt(memo.words, now)
    val state = rememberLazyListState()
    fun paragraphOf(i: Int) = paragraphs.indexOfFirst { i in it }
    suspend fun show(p: Int) {
        val seen = state.layoutInfo.visibleItemsInfo
        if (p >= 0 && seen.none { it.index == p }) state.animateScrollToItem(p)
    }
    LaunchedEffect(paragraphOf(said)) { show(paragraphOf(said)) }
    LaunchedEffect(chosen) { chosen?.let { show(paragraphOf(it)) } }
    LaunchedEffect(paragraphs.size, growing) { if (growing) show(paragraphs.lastIndex) }
    val unsure = !growing && remember(memo) { memo.words.any(MemoText::isUnsure) }
    LazyColumn(state = state, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(paragraphs) { _, range ->
            Paragraph(memo.words, range, chosen?.takeIf { it in range }, said.takeIf { it in range }, onWord)
        }
        if (!growing) item {
            Text(
                stringResource(if (unsure) R.string.memo_hint_unsure else R.string.memo_hint),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Paragraph(words: List<MemoWord>, range: IntRange, chosen: Int?, said: Int?, onWord: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val accent = LocalGlass.current.accent
    val tap by rememberUpdatedState(onWord)
    val text = remember(words, range, chosen, said, scheme, accent) {
        buildAnnotatedString {
            for (i in range) {
                val w = words[i]
                if (i > range.first && !w.join) append(' ')
                val style = when {
                    i == chosen -> SpanStyle(background = accent, color = scheme.onPrimary)
                    i == said -> SpanStyle(background = scheme.onSurface.copy(alpha = 0.2f))
                    MemoText.isUnsure(w) -> SpanStyle(textDecoration = TextDecoration.Underline, color = scheme.onSurface.copy(alpha = 0.72f))
                    else -> SpanStyle()
                }
                withLink(LinkAnnotation.Clickable("$i", TextLinkStyles(style)) { tap(i) }) { append(w.text) }
            }
        }
    }
    // Lines well apart, so a finger finds its word.
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal, lineHeight = 44.sp), color = scheme.onSurface)
}

/** The whole recording: tap its waves to go there. */
@Composable
private fun PlayerBar(durationMs: Int, sound: MemoSound?, now: Int?, actions: MemoActions) {
    val length = sound?.durationMs ?: durationMs
    val bars by produceState(FloatArray(0), sound) { value = sound?.let { s -> withContext(Dispatchers.IO) { runCatching { s.bars(0, s.durationMs, MEMO_BARS) }.getOrNull() } } ?: FloatArray(0) }
    Column(Modifier.fillMaxWidth().padding(12.dp).glass().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Ltr {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundButton(if (now != null) Icons.Default.Stop else Icons.Default.PlayArrow, stringResource(if (now != null) R.string.memo_stop_sound else R.string.memo_play), sound != null) {
                    if (now != null) actions.stop() else actions.play(0, length, false)
                }
                Waves(
                    bars, Modifier.weight(1f).height(48.dp), done = if (now != null && length > 0) now.toFloat() / length else null,
                    label = stringResource(R.string.memo_waves),
                ) { at -> actions.play((at * length).toInt(), length, false) }
                Text(clock(now ?: length), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One word: its own piece of the recording to hear and see, what else it may be, and a field to type it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordPanel(
    words: List<MemoWord>,
    index: Int,
    sound: MemoSound?,
    now: Int?,
    choices: List<String>,
    vocabulary: Map<String, Int>,
    onHear: () -> Unit,
    onSlow: () -> Unit,
    onAround: () -> Unit,
    onMove: (Int) -> Unit,
    onChange: (String?) -> Unit,
    onClose: () -> Unit,
) {
    val word = words[index]
    val focus = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme
    val clip = MemoText.clip(words, index)
    val from = maxOf(clip.first - AROUND_MS, 0)
    val to = clip.last + AROUND_MS
    val bars by produceState(FloatArray(0), sound, from, to) {
        value = sound?.let { s -> withContext(Dispatchers.IO) { runCatching { s.bars(from, to, WORD_BARS) }.getOrNull() } } ?: FloatArray(0)
    }
    fun part(ms: Int) = ((ms - from).toFloat() / (to - from)).coerceIn(0f, 1f)
    val bare = MemoText.bare(word.text)
    var typed by remember(index, word.text) { mutableStateOf(TextFieldValue(bare, TextRange(bare.length))) }
    val touched = typed.text != bare
    val offers = if (touched) MemoText.complete(typed.text, choices, vocabulary) else choices
    fun take(text: String?) {
        focus.clearFocus()
        onChange(text)
    }

    Column(Modifier.fillMaxWidth().padding(12.dp).glass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onMove(index - 1) }, enabled = index > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.memo_word_before)) }
            IconButton({ onMove(index + 1) }, enabled = index < words.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.memo_word_after)) }
            Text(
                stringResource(R.string.memo_word_place, index + 1, words.size), Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
            IconButton({ take(null) }) { Icon(Icons.Default.DeleteOutline, stringResource(R.string.memo_word_delete)) }
            IconButton(onClose) { Icon(Icons.Default.Close, stringResource(R.string.memo_word_close)) }
        }
        Ltr {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundButton(Icons.Default.PlayArrow, stringResource(R.string.memo_word_hear), sound != null, onHear)
                Waves(
                    bars, Modifier.weight(1f).height(56.dp), done = now?.let(::part), lit = part(clip.first)..part(clip.last),
                    label = stringResource(R.string.memo_word_hear),
                ) { onHear() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TonalPill(stringResource(R.string.memo_word_slow), onClick = onSlow)
            TonalPill(stringResource(R.string.memo_word_around), onClick = onAround)
        }
        if (offers.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxLines = 2) {
                offers.forEach { Choice(it) { take(it) } }
            }
        } else if (!touched) {
            Text(stringResource(R.string.memo_word_no_choices), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        val ready = touched && typed.text.isNotBlank()
        BasicTextField(
            typed, { typed = it },
            Modifier.fillMaxWidth(),
            singleLine = true,
            // tall lines: the tails of خ and ج are cut off otherwise
            textStyle = MaterialTheme.typography.titleMedium.copy(color = scheme.onSurface, lineHeight = 32.sp),
            cursorBrush = SolidColor(LocalGlass.current.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (ready) take(typed.text) else focus.clearFocus() }),
            decorationBox = { field ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(GlassDefaults.PillShape).background(scheme.onSurface.copy(alpha = 0.09f)).padding(start = 18.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (typed.text.isEmpty()) Text(stringResource(R.string.memo_word_type), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                        field()
                    }
                    if (ready) IconButton({ take(typed.text) }) { Icon(Icons.Default.Check, stringResource(R.string.memo_word_save), tint = LocalGlass.current.accent) }
                }
            },
        )
    }
}

@Composable
private fun Choice(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.pressScale(source, 0.95f).heightIn(min = 48.dp).clip(GlassDefaults.PillShape).background(ink.copy(alpha = 0.1f))
            .clickable(source, ripple(), role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium, color = ink) }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(source, 0.94f).size(52.dp).clip(CircleShape).background(LocalGlass.current.accent.copy(alpha = if (enabled) 1f else 0.35f))
            .clickable(source, ripple(), enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onPrimary) }
}

/** Loudness as bars. [lit]: the part they are about, the rest is dim; [done]: how far it has played. */
@Composable
private fun Waves(
    bars: FloatArray,
    modifier: Modifier,
    done: Float?,
    label: String,
    lit: ClosedFloatingPointRange<Float>? = null,
    onTap: (Float) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = LocalGlass.current.accent
    val tap by rememberUpdatedState(onTap)
    Canvas(
        modifier.semantics { contentDescription = label }
            .pointerInput(Unit) { detectTapGestures { tap((it.x / size.width).coerceIn(0f, 1f)) } },
    ) {
        if (bars.isEmpty()) return@Canvas
        val step = size.width / bars.size
        if (lit != null) {
            val x = lit.start * size.width
            drawRoundRect(ink.copy(alpha = 0.1f), Offset(x, 0f), Size(((lit.endInclusive - lit.start) * size.width).coerceAtLeast(step), size.height), CornerRadius(8.dp.toPx()))
        }
        bars.forEachIndexed { i, v ->
            val at = (i + 0.5f) / bars.size
            val inside = lit == null || at in lit
            val color: Color = when {
                done != null && at <= done && inside -> accent
                inside -> ink.copy(alpha = if (lit == null) 0.45f else 0.95f)
                else -> ink.copy(alpha = 0.25f)
            }
            val h = (size.height * 0.92f * v).coerceAtLeast(2.dp.toPx())
            drawRoundRect(color, Offset(i * step + step * 0.2f, (size.height - h) / 2), Size(step * 0.6f, h), CornerRadius(step))
        }
    }
}

/** Sound runs left to right in every language. */
@Composable
private fun Ltr(content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

/** Drawn on both sides of a word's clip. */
private const val AROUND_MS = 400
private const val WORD_BARS = 56
private const val MEMO_BARS = 60

/** No share until the first words are there: a short memo comes in one go, and would look stuck at 0%. */
@Composable
internal fun hearingText(work: MemoEntry.Work.Hearing): String =
    if (work.done > 0f) stringResource(R.string.memo_hearing_percent, (work.done * 100).toInt()) else stringResource(R.string.memo_hearing)
