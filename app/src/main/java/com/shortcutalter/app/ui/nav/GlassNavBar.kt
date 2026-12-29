package com.shortcutalter.app.ui.nav

import com.shortcutalter.app.ui.theme.pressScale
import com.shortcutalter.app.ui.theme.Motion
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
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
 * The bottom tabs: a bar floating over the page, an icon and its name for each tab, the open
 * one in a solid accent capsule. The tab named [aside] stands apart in a pill of its own.
 */
@Composable
fun GlassNavBar(items: List<GlassNavItem>, selectedRoute: String?, onSelect: (String) -> Unit, aside: String? = null) {
    val glass = LocalGlass.current
    val pane = if (glass.isDark) Color(0xF214161D) else Color(0xF2FFFFFF)
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    fun Modifier.floating() = clip(CircleShape).background(pane).border(0.8.dp, edge, CircleShape).padding(4.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // The page fades out behind the bar, so nothing under it competes with the icons.
            .background(Brush.verticalGradient(0f to glass.baseBottom.copy(alpha = 0f), 0.75f to glass.baseBottom.copy(alpha = 0.85f)))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.weight(1f).floating().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            items.filter { it.route != aside }.forEach { GlassNavTab(it, it.route == selectedRoute, Modifier.weight(1f)) { onSelect(it.route) } }
        }
        items.find { it.route == aside }?.let { item ->
            Box(Modifier.floating()) { GlassNavTab(item, item.route == selectedRoute, Modifier.width(66.dp), tinted = true) { onSelect(item.route) } }
        }
    }
}

@Composable
private fun GlassNavTab(item: GlassNavItem, selected: Boolean, modifier: Modifier, tinted: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val disc by animateColorAsState(if (selected) scheme.primary else scheme.primary.copy(alpha = 0f), Motion.change(), label = "navDisc")
    val ink = when { selected -> scheme.onPrimary; tinted -> scheme.primary; else -> scheme.onSurface.copy(alpha = 0.8f) }
    val source = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    Column(
        modifier.height(54.dp).pressScale(source, 0.94f).clip(CircleShape).background(disc)
            .selectable(selected, source, ripple(), role = Role.Tab, onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(item.icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        // The bar can't grow with very large text, so its names stop at a size that still fits.
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.1f))) {
            Text(
                item.label, Modifier.padding(horizontal = 6.dp), color = if (tinted && !selected) scheme.onSurface.copy(alpha = 0.8f) else ink,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
