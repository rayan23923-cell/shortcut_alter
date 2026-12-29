package com.shortcutalter.app.ui.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.ui.theme.LocalGlass

data class GlassNavItem(val route: String, val icon: ImageVector, val label: String)

/**
 * The bottom tabs: a bar floating over the page, one icon a tab, the open one in a solid
 * accent disc. The tab named [aside] stands apart in a disc of its own beside the bar.
 */
@Composable
fun GlassNavBar(items: List<GlassNavItem>, selectedRoute: String?, onSelect: (String) -> Unit, aside: String? = null) {
    val glass = LocalGlass.current
    val pane = if (glass.isDark) Color(0xF214161D) else Color(0xF2FFFFFF)
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    fun Modifier.floating() = clip(CircleShape).background(pane).border(0.8.dp, edge, CircleShape).padding(5.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // The page fades out behind the bar, so nothing under it competes with the icons.
            .background(Brush.verticalGradient(0f to glass.baseBottom.copy(alpha = 0f), 0.75f to glass.baseBottom.copy(alpha = 0.85f)))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.weight(1f).floating().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            items.filter { it.route != aside }.forEach { GlassNavTab(it, it.route == selectedRoute) { onSelect(it.route) } }
        }
        items.find { it.route == aside }?.let { item ->
            Box(Modifier.floating()) { GlassNavTab(item, item.route == selectedRoute, tinted = true) { onSelect(item.route) } }
        }
    }
}

@Composable
private fun GlassNavTab(item: GlassNavItem, selected: Boolean, tinted: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val disc by animateColorAsState(if (selected) scheme.primary else scheme.primary.copy(alpha = 0f), label = "navDisc")
    val ink = when { selected -> scheme.onPrimary; tinted -> scheme.primary; else -> scheme.onSurface.copy(alpha = 0.8f) }
    Box(
        Modifier.size(50.dp).clip(CircleShape).background(disc)
            .selectable(selected, remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(item.icon, contentDescription = item.label, tint = ink, modifier = Modifier.size(23.dp)) }
}
