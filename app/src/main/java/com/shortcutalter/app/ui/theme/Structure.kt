package com.shortcutalter.app.ui.theme

import com.shortcutalter.app.ui.automation.TonalPill
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R

/** One page inside a tab, picked from the words under its title; [count] is how much it holds. */
data class TabPage(val key: String, val label: String, val count: Int? = null)

/** How much of the screen's bottom the floating tab bar covers. Lists run on under it and end
 * with this much room, so their last item can always be scrolled clear of it. */
val LocalBarRoom = compositionLocalOf { 0.dp }

/**
 * The top of every tab: its name, large, at the start; its actions at the end; and the tab's
 * pages as [TextTabs]. All tabs use it, so they open looking the same.
 */
@Composable
fun TabHeader(
    title: String,
    pages: List<TabPage> = emptyList(),
    selected: String? = null,
    onSelect: (String) -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 20.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        if (pages.isNotEmpty()) TextTabs(pages, selected, onSelect)
    }
}

/** A round button for a [TabHeader]. */
@Composable
fun HeaderButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).glass(GlassDefaults.PillShape, onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface) }
}

/** Pages as plain words in a row that slides: the open one is bright, with its [TabPage.count]
 * beside it and an accent line under it, and is brought to the middle. */
@Composable
fun TextTabs(pages: List<TabPage>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberLazyListState()
    val index = pages.indexOfFirst { it.key == selected }
    LaunchedEffect(index) {
        if (index < 0) return@LaunchedEffect
        val there = state.layoutInfo.visibleItemsInfo.find { it.index == index }
        if (there == null) state.scrollToItem(index)
        val info = state.layoutInfo
        val item = info.visibleItemsInfo.find { it.index == index } ?: return@LaunchedEffect
        state.animateScrollBy(item.offset + item.size / 2f - (info.viewportStartOffset + info.viewportEndOffset) / 2f)
    }
    LazyRow(modifier.fillMaxWidth(), state, contentPadding = PaddingValues(horizontal = 8.dp)) {
        itemsIndexed(pages, key = { _, p -> p.key }) { i, page ->
            val on = i == index
            val ink by animateColorAsState(if (on) scheme.onSurface else scheme.onSurfaceVariant, Motion.change(), label = "tabInk")
            val line by animateFloatAsState(if (on) 1f else 0f, Motion.change(), label = "tabLine")
            val source = remember { MutableInteractionSource() }
            Row(
                Modifier.height(48.dp).pressScale(source, 0.95f).selectable(on, source, null, role = Role.Tab) { onSelect(page.key) }
                    .padding(horizontal = 12.dp)
                    .drawBehind {
                        val h = 3.dp.toPx(); val w = size.width * line
                        drawRoundRect(scheme.primary, Offset((size.width - w) / 2, size.height - h - 5.dp.toPx()), Size(w, h), CornerRadius(h), alpha = line)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (on && page.count != null) Text("${page.count}", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                Text(page.label, color = ink, style = MaterialTheme.typography.titleSmall, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** A segmented control: one accent capsule slides under the chosen label. */
@Composable
fun Segments(pages: List<TabPage>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    val ink = MaterialTheme.colorScheme.onSurface
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(GlassDefaults.PillShape).background(if (glass.isDark) glass.fillTop else ink.copy(alpha = 0.06f)).padding(4.dp),
    ) {
        val width = maxWidth / pages.size
        val index = pages.indexOfFirst { it.key == selected }
        val x by animateDpAsState(width * index.coerceAtLeast(0), Motion.change(), label = "segment")
        if (index >= 0) Box(
            Modifier.offset(x = x).width(width).height(40.dp).clip(GlassDefaults.PillShape)
                .background(glass.accent),
        )
        Row(Modifier.fillMaxWidth()) {
            pages.forEachIndexed { i, page ->
                val color by animateColorAsState(if (i == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, Motion.change(), label = "segmentInk")
                Box(
                    Modifier.weight(1f).height(40.dp).selectable(
                        selected = i == index,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                    ) { onSelect(page.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        page.label,
                        color = color,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (i == index) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The search field at the top of a page. */
@Composable
fun SearchPill(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    BasicTextField(
        value, onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink),
        cursorBrush = SolidColor(glass.accent),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(GlassDefaults.PillShape).background(ink.copy(alpha = 0.09f)).padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = ink, modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = muted)
                    field()
                }
                if (value.isNotEmpty()) Icon(
                    Icons.Default.Close, stringResource(R.string.common_clear), tint = muted,
                    modifier = Modifier.clip(GlassDefaults.PillShape).clickable(role = Role.Button) { onChange("") }.padding(14.dp).size(20.dp),
                )
            }
        },
    )
}

/**
 * Settings most people never touch, closed until asked for. Everything stays reachable
 * while the page itself only shows the few choices that matter.
 */
@Composable
fun Advanced(
    label: String = stringResource(R.string.advanced_options),
    open: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(open) }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, Motion.change(), label = "advanced")
    Column {
        Row(
            Modifier.fillMaxWidth().clip(SmoothCornerShape(16.dp)).clickable(role = Role.Button) { expanded = !expanded }
                .heightIn(min = 48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(Icons.Default.ExpandMore, null, Modifier.rotate(turn), tint = MaterialTheme.colorScheme.primary)
        }
        AnimatedVisibility(expanded) {
            Column {
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
            }
        }
    }
}

/** Material's choice chip in the app's look: a quiet pill, solid accent when on. */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.FilterChip(
        selected = selected, onClick = onClick, label = label, modifier = modifier, enabled = enabled,
        shape = GlassDefaults.PillShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = scheme.onSurface.copy(alpha = 0.08f), labelColor = scheme.onSurface,
            selectedContainerColor = scheme.primary, selectedLabelColor = scheme.onPrimary,
        ),
    )
}

/**
 * The bottom of a page with one main thing to do: the button, and what may stand beside it.
 * The list runs out of sight behind it instead of ending at an edge.
 */
@Composable
fun BottomActions(content: @Composable RowScope.() -> Unit) {
    val base = LocalGlass.current.baseBottom
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to base.copy(alpha = 0f), 0.3f to base.copy(alpha = 0.96f), 0.5f to base))
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp + LocalBarRoom.current),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** An empty place that says what belongs there and, where there is one, offers the way to fill it. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) TonalPill(action, onClick = onAction)
    }
}

/** Grouped-list separator: a hairline inset to line up with the row text. */
@Composable
fun HairlineDivider(inset: Dp = 72.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = inset, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
