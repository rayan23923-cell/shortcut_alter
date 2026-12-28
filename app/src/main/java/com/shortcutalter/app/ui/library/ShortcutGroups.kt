package com.shortcutalter.app.ui.library

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.GlyphBadge
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.automation.SectionCaption
import com.shortcutalter.app.ui.automation.TonalPill
import com.shortcutalter.app.ui.store.StoreCatalogLoader
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.store.StoreCatalog
import com.shortcutalter.core.store.StoreItem
import java.util.UUID

/**
 * The library laid out like the Automations screen: the user's shortcuts in grouped
 * glass cards (one per folder) with hairline rows, and ready-made shortcuts below with a
 * small "Add" pill, the same way automation templates sit under the user's own rules.
 */
@Composable
fun GroupedShortcutList(
    shortcuts: List<Shortcut>,
    showEmpty: Boolean,
    library: List<Shortcut>,
    onRun: (Shortcut) -> Unit,
    onToggle: (Shortcut, Boolean) -> Unit,
    onAdd: (Shortcut) -> Unit,
    onOpenDetail: (String) -> Unit,
    menu: @Composable (Shortcut) -> Unit,
) {
    val context = LocalContext.current
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val catalog by produceState<StoreCatalog?>(null) { value = runCatching { StoreCatalogLoader.load(context) }.getOrNull() }
    val added = remember { mutableStateListOf<String>() }
    val names = remember(library) { library.map { it.name.trim() }.toSet() }
    // One pick per store category, so the suggestions show the range of what's there.
    val suggestions = remember(catalog, arabic) {
        catalog?.let { c -> c.categories.mapNotNull { cat -> c.itemsIn(cat.id).firstOrNull() }.take(8) }.orEmpty()
    }

    val noFolder = stringResource(R.string.lib_section_yours)
    val groups = remember(shortcuts, noFolder) {
        shortcuts.groupBy { it.folder?.takeIf { f -> f.isNotBlank() } }
            .toList()
            .sortedWith(compareBy({ it.first != null }, { it.first.orEmpty() }))
            .map { (folder, items) -> (folder ?: noFolder) to items }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showEmpty) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.lib_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
        groups.forEach { (title, items) ->
            // One unfiled group needs no caption: the page is already called that.
            if (groups.size > 1 || title != noFolder) item(key = "h:$title") { SectionCaption(title) }
            item(key = "g:$title") {
                GlassCard(Modifier.fillMaxWidth().animateContentSize()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        items.forEachIndexed { i, shortcut ->
                            ShortcutRow(shortcut, onClick = { onOpenDetail(shortcut.id) }, onRun = { onRun(shortcut) }, onToggle = { onToggle(shortcut, it) }) { menu(shortcut) }
                            if (i != items.lastIndex) Hairline()
                        }
                    }
                }
            }
            item(key = "s:$title") { Spacer(Modifier.height(14.dp)) }
        }
        // The Ready-made page has them all; here they only help a library that is still small.
        if (library.size < 4 && suggestions.isNotEmpty()) {
            item(key = "h:suggest") { SectionCaption(stringResource(R.string.lib_section_ready)) }
            item(key = "g:suggest") {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        suggestions.forEachIndexed { i, item ->
                            val isAdded = item.id in added || item.name.get(arabic).trim() in names
                            SuggestionRow(item, arabic, isAdded) {
                                val folder = catalog?.categories?.firstOrNull { it.id == item.category }?.name?.get(arabic)
                                onAdd(item.toShortcut(arabic, folder, System.currentTimeMillis()) { UUID.randomUUID().toString() })
                                added += item.id
                            }
                            if (i != suggestions.lastIndex) Hairline()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hairline() {
    HorizontalDivider(Modifier.padding(start = 68.dp, end = 16.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ShortcutRow(shortcut: Shortcut, onClick: () -> Unit, onRun: () -> Unit, onToggle: (Boolean) -> Unit, menu: @Composable () -> Unit) {
    val glass = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().clip(SmoothCornerShape(18.dp)).clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Like an automation rule: switched off, the row dims and the shortcut only runs by hand.
        Row(Modifier.weight(1f).alpha(if (shortcut.enabled) 1f else 0.45f), verticalAlignment = Alignment.CenterVertically) {
        ShortcutGlyphBadge(shortcut, size = 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(shortcut.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (shortcut.enabled) stringResource(R.string.lib_action_count, shortcut.actions.size) else stringResource(R.string.lib_shortcut_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = shortcut.enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = glass.accent, checkedBorderColor = Color.Transparent),
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(glass.accent.copy(alpha = 0.16f)).clickable(onClick = onRun),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run), tint = glass.accent, modifier = Modifier.size(20.dp)) }
        menu()
    }
}

@Composable
private fun SuggestionRow(item: StoreItem, arabic: Boolean, added: Boolean, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphBadge(item.glyph, Color(item.color), 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name.get(arabic), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.description.get(arabic),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        TonalPill(stringResource(if (added) R.string.auto_added else R.string.auto_add), done = added, onClick = onAdd)
    }
}
