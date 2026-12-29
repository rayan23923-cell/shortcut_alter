package com.shortcutalter.app.ui.theme

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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

/** One page inside a tab, picked from the segments under its title. */
data class TabPage(val key: String, val label: String)

/**
 * The top of every tab: its name in the middle, at most a couple of actions beside it, and
 * the tab's pages as [Segments]. All four tabs use it, so they open looking the same.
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
        Box(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp).padding(top = 8.dp)) {
            Text(
                title,
                Modifier.align(Alignment.Center).padding(horizontal = 72.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = AppFonts.poster(), fontWeight = FontWeight.Bold),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        if (pages.isNotEmpty()) {
            Segments(pages, selected, onSelect, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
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
        val x by animateDpAsState(width * index.coerceAtLeast(0), spring(stiffness = Spring.StiffnessMediumLow), label = "segment")
        if (index >= 0) Box(
            Modifier.offset(x = x).width(width).height(36.dp).clip(GlassDefaults.PillShape)
                .background(glass.accent),
        )
        Row(Modifier.fillMaxWidth()) {
            pages.forEachIndexed { i, page ->
                val color by animateColorAsState(if (i == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "segmentInk")
                Box(
                    Modifier.weight(1f).height(36.dp).selectable(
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

/** A poster title: the word, then the same word sinking into the black below it. */
@Composable
fun EchoTitle(text: String, modifier: Modifier = Modifier, color: Color = Color.White) {
    val style = MaterialTheme.typography.titleLarge.copy(fontFamily = AppFonts.poster(), fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val step = with(LocalDensity.current) { (style.fontSize * 0.42f).toDp() }
    Text(
        text.uppercase(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = style, color = color,
        modifier = modifier.semantics { heading() }.padding(bottom = step * ECHOES.size).drawWithContent {
            val echo = measurer.measure(text.uppercase(), style, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = size.width.toInt().coerceAtLeast(1)))
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - echo.size.width else 0f
            // Bottom up, each one hidden by the next except for the strip that sticks out.
            for (i in ECHOES.indices.reversed()) {
                val y = step.toPx() * (i + 1)
                clipRect(left = -size.width, right = size.width * 2, top = y + size.height * 0.45f, bottom = y + size.height) {
                    drawText(echo, color.copy(alpha = ECHOES[i]), Offset(x, y))
                }
            }
            drawContent()
        },
    )
}

private val ECHOES = listOf(0.34f, 0.22f, 0.13f, 0.07f, 0.03f)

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
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(GlassDefaults.PillShape).background(ink.copy(alpha = 0.09f)).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = ink, modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = muted)
                    field()
                }
                if (value.isNotEmpty()) Icon(
                    Icons.Default.Close, stringResource(R.string.common_clear), tint = muted,
                    modifier = Modifier.clip(GlassDefaults.PillShape).clickable(role = Role.Button) { onChange("") }.padding(8.dp).size(20.dp),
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
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "advanced")
    Column {
        Row(
            Modifier.fillMaxWidth().clip(SmoothCornerShape(16.dp)).clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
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

/** macOS-style grouped-list separator: a hairline inset to line up with the row text. */
@Composable
fun HairlineDivider(inset: Dp = 72.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = inset, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
