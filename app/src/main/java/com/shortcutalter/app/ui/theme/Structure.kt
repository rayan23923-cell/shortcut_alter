package com.shortcutalter.app.ui.theme

import androidx.compose.material3.HorizontalDivider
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
 * The top of every tab: its name in large type, at most a couple of actions beside it, and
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
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            actions()
        }
        if (pages.isNotEmpty()) {
            Segments(pages, selected, onSelect, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
    }
}

/** A Mac-style segmented control: one soft capsule slides under the chosen label. */
@Composable
fun Segments(pages: List<TabPage>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    val ink = MaterialTheme.colorScheme.onSurface
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(SmoothCornerShape(14.dp)).background(ink.copy(alpha = 0.06f)).padding(3.dp),
    ) {
        val width = maxWidth / pages.size
        val index = pages.indexOfFirst { it.key == selected }
        val x by animateDpAsState(width * index.coerceAtLeast(0), spring(stiffness = Spring.StiffnessMediumLow), label = "segment")
        if (index >= 0) Box(
            Modifier.offset(x = x).width(width).height(36.dp).clip(SmoothCornerShape(11.dp))
                .background(if (glass.isDark) ink.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLowest),
        )
        Row(Modifier.fillMaxWidth()) {
            pages.forEachIndexed { i, page ->
                val color by animateColorAsState(if (i == index) ink else MaterialTheme.colorScheme.onSurfaceVariant, label = "segmentInk")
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

/** macOS-style grouped-list separator: a hairline inset to line up with the row text. */
@Composable
fun HairlineDivider(inset: Dp = 72.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = inset, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
