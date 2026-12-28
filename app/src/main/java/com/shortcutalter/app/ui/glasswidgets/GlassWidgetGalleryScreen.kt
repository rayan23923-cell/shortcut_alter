package com.shortcutalter.app.ui.glasswidgets

import androidx.annotation.StringRes
import com.shortcutalter.app.ui.picker.CategoryChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.WidgetDesign
import com.shortcutalter.app.widget.glass.WidgetDesigns
import kotlinx.coroutines.launch

/** Display name of each kind (also used by the customizer). */
fun GlassWidgetKind.nameRes(): Int = when (this) {
    GlassWidgetKind.CLOCK -> R.string.glass_widget_clock_name
    GlassWidgetKind.DATE -> R.string.glass_widget_date_name
    GlassWidgetKind.PROGRESS -> R.string.glass_widget_progress_name
    GlassWidgetKind.SYSTEM -> R.string.glass_widget_system_name
    GlassWidgetKind.COUNTDOWN -> R.string.glass_widget_countdown_name
    GlassWidgetKind.DOCK -> R.string.glass_widget_dock_name
    GlassWidgetKind.NOTE -> R.string.glass_widget_note_name
    GlassWidgetKind.PRAYER -> R.string.glass_widget_prayer_name
    GlassWidgetKind.QIBLA -> R.string.glass_widget_qibla_name
    GlassWidgetKind.QUOTE -> R.string.glass_widget_quote_name
    GlassWidgetKind.HIJRI -> R.string.glass_widget_hijri_name
    GlassWidgetKind.PHOTO -> R.string.glass_widget_photo_name
    GlassWidgetKind.MEDIA -> R.string.glass_widget_media_name
    GlassWidgetKind.APPS -> R.string.glass_widget_apps_name
    GlassWidgetKind.CONTACTS -> R.string.glass_widget_contacts_name
    GlassWidgetKind.SCANNER -> R.string.glass_widget_scanner_name
    GlassWidgetKind.SOUNDFX -> R.string.glass_widget_soundfx_name
    GlassWidgetKind.WEATHER -> R.string.glass_widget_weather_name
    GlassWidgetKind.TODO -> R.string.glass_widget_todo_name
    GlassWidgetKind.SEARCH -> R.string.glass_widget_search_name
    GlassWidgetKind.WORLDCLOCK -> R.string.glass_widget_worldclock_name
    GlassWidgetKind.ALARM -> R.string.glass_widget_alarm_name
}

/** The gallery's filters: what a widget is for, instead of one chip per kind. */
private enum class WidgetGroup(@StringRes val label: Int, vararg val kinds: GlassWidgetKind) {
    TIME(
        R.string.widget_group_time,
        GlassWidgetKind.CLOCK, GlassWidgetKind.DATE, GlassWidgetKind.WORLDCLOCK, GlassWidgetKind.ALARM,
        GlassWidgetKind.COUNTDOWN, GlassWidgetKind.PROGRESS,
    ),
    FAITH(R.string.widget_group_faith, GlassWidgetKind.PRAYER, GlassWidgetKind.QIBLA, GlassWidgetKind.HIJRI),
    DAILY(R.string.widget_group_daily, GlassWidgetKind.WEATHER, GlassWidgetKind.TODO, GlassWidgetKind.NOTE, GlassWidgetKind.QUOTE),
    QUICK(
        R.string.widget_group_quick,
        GlassWidgetKind.DOCK, GlassWidgetKind.APPS, GlassWidgetKind.CONTACTS, GlassWidgetKind.SEARCH,
        GlassWidgetKind.SCANNER, GlassWidgetKind.SYSTEM,
    ),
    MEDIA(R.string.widget_group_media, GlassWidgetKind.MEDIA, GlassWidgetKind.SOUNDFX, GlassWidgetKind.PHOTO),
}

/** Wide designs take the full row in the gallery; the rest sit two per row. */
private fun WidgetDesign.wide(): Boolean = when (kind) {
    GlassWidgetKind.PROGRESS, GlassWidgetKind.DOCK, GlassWidgetKind.QUOTE, GlassWidgetKind.NOTE, GlassWidgetKind.APPS, GlassWidgetKind.CONTACTS -> true
    GlassWidgetKind.PRAYER -> layout != 1
    GlassWidgetKind.DATE -> layout in 2..6
    GlassWidgetKind.HIJRI -> layout >= 1
    GlassWidgetKind.CLOCK -> layout == 3 || layout == 4 || layout == 5
    GlassWidgetKind.SYSTEM, GlassWidgetKind.COUNTDOWN, GlassWidgetKind.QIBLA -> layout == 1
    GlassWidgetKind.MEDIA -> layout != 4
    GlassWidgetKind.SOUNDFX -> true
    GlassWidgetKind.WEATHER -> layout != 0
    GlassWidgetKind.TODO -> true
    GlassWidgetKind.SEARCH, GlassWidgetKind.WORLDCLOCK -> true
    GlassWidgetKind.ALARM -> layout == 1
    GlassWidgetKind.PHOTO, GlassWidgetKind.SCANNER -> false
}

/** Preview height per design, close to the widget's real proportions. */
fun previewHeight(kind: GlassWidgetKind, layout: Int): Dp = when (kind) {
    GlassWidgetKind.CLOCK -> when (layout) { 1, 2, 7 -> 170.dp; 3 -> 150.dp; else -> 140.dp }
    GlassWidgetKind.DATE -> when (layout) { 2 -> 250.dp; 3 -> 140.dp; 7 -> 170.dp; else -> 160.dp }
    GlassWidgetKind.PROGRESS -> if (layout == 0) 230.dp else 170.dp
    GlassWidgetKind.SYSTEM -> if (layout == 0) 190.dp else 130.dp
    GlassWidgetKind.COUNTDOWN -> if (layout == 0) 170.dp else 120.dp
    GlassWidgetKind.DOCK, GlassWidgetKind.APPS, GlassWidgetKind.CONTACTS -> 110.dp
    GlassWidgetKind.NOTE -> 150.dp
    GlassWidgetKind.PRAYER -> when (layout) { 0 -> 250.dp; 1 -> 190.dp; else -> 130.dp }
    GlassWidgetKind.QIBLA -> if (layout == 0) 190.dp else 120.dp
    GlassWidgetKind.QUOTE -> 160.dp
    GlassWidgetKind.HIJRI -> when (layout) { 0 -> 190.dp; 1 -> 120.dp; else -> 160.dp }
    GlassWidgetKind.PHOTO -> 170.dp
    GlassWidgetKind.SCANNER -> 150.dp
    GlassWidgetKind.MEDIA -> when (layout) { 0 -> 140.dp; 1, 5 -> 90.dp; 2 -> 170.dp; 3 -> 150.dp; 4 -> 140.dp; 6 -> 130.dp; else -> 230.dp }
    GlassWidgetKind.SOUNDFX -> if (layout == 0) 210.dp else 220.dp
    GlassWidgetKind.WEATHER -> when (layout) { 0 -> 160.dp; 1 -> 175.dp; 2 -> 250.dp; 3 -> 235.dp; else -> 230.dp }
    GlassWidgetKind.TODO -> 230.dp
    GlassWidgetKind.SEARCH -> if (layout == 0) 64.dp else 140.dp
    GlassWidgetKind.WORLDCLOCK -> if (layout == 0) 230.dp else 140.dp
    GlassWidgetKind.ALARM -> if (layout == 0) 150.dp else 100.dp
}

/**
 * The Widgets tab: the whole design library (every kind × layout × finish), filterable
 * by kind, each previewed as the real widget. "Add" pins it with that design applied;
 * everything stays customizable afterwards from the widget itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassWidgetGalleryScreen(header: @Composable () -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as ShortcutAlterApp).container }
    val shortcuts by container.repository.shortcuts.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val pinUnsupported = stringResource(R.string.glass_gallery_pin_unsupported)
    val dockIds = shortcuts.take(GlassWidgetConfig.DOCK_SLOTS).map { it.id }
    val designs = remember(filter) {
        WidgetGroup.entries.find { it.name == filter }?.let { g -> WidgetDesigns.all.filter { it.kind in g.kinds } } ?: WidgetDesigns.all
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = header,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // The kind filters stay pinned above the grid instead of scrolling away with it.
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryChip(stringResource(R.string.common_all), null, Color.Unspecified, filter == null) { filter = null }
                WidgetGroup.entries.forEach { group ->
                    CategoryChip(stringResource(group.label), null, Color.Unspecified, filter == group.name) { filter = group.name }
                }
            }
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            // A new filter starts from the top (but a restored scroll position is kept).
            var lastFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(filter.toString()) }
            androidx.compose.runtime.LaunchedEffect(filter) {
                if (filter.toString() != lastFilter) { lastFilter = filter.toString(); gridState.scrollToItem(0) }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (filter == null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        DesignCard(
                            title = stringResource(R.string.glass_widget_shortcut_name),
                            subtitle = stringResource(R.string.glass_widget_shortcut_desc),
                            preview = {
                                GlassWidgetPreview(null, GlassWidgetConfig(), shortcuts, Modifier.fillMaxWidth().height(72.dp))
                            },
                            onAdd = {
                                if (!GlassWidgets.requestPinShortcutWidget(context)) scope.launch { snackbar.showSnackbar(pinUnsupported) }
                            },
                        )
                    }
                }
                items(designs, key = { it.id }, span = { GridItemSpan(if (it.wide()) maxLineSpan else 1) }) { design ->
                    val config = design.config().copy(dockShortcutIds = dockIds)
                    DesignCard(
                        title = designName(design.kind, design.layout),
                        subtitle = stringResource(design.kind.nameRes()),
                        preview = {
                            RemoteWidgetPreview(design.kind, config, Modifier.fillMaxWidth().height(previewHeight(design.kind, design.layout)))
                        },
                        onAdd = {
                            context.startActivity(com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity.draftIntent(context, design))
                        },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
fun finishName(key: String): String = stringResource(
    when (key) {
        "frost" -> R.string.glass_finish_frost
        "smoke" -> R.string.glass_finish_smoke
        "paper" -> R.string.glass_finish_paper
        "ink" -> R.string.glass_finish_ink
        "clear" -> R.string.glass_finish_clear
        "mist" -> R.string.glass_finish_mist
        "night" -> R.string.glass_finish_night
        "sand" -> R.string.glass_finish_sand
        "onyx" -> R.string.glass_finish_onyx
        "ice" -> R.string.glass_finish_ice
        "clay" -> R.string.glass_finish_clay
        else -> R.string.glass_finish_sage
    },
)

/** A design's own name (clocks and players have named faces), else "<kind> <n>". */
@Composable
fun designName(kind: GlassWidgetKind, layout: Int): String {
    val names = when (kind) {
        GlassWidgetKind.CLOCK -> R.array.glass_clock_names
        GlassWidgetKind.MEDIA -> R.array.glass_media_names
        GlassWidgetKind.WEATHER -> R.array.glass_weather_names
        GlassWidgetKind.TODO -> R.array.glass_todo_names
        else -> 0
    }
    if (names != 0) {
        val list = androidx.compose.ui.res.stringArrayResource(names)
        list.getOrNull(layout)?.let { return it }
    }
    return stringResource(R.string.glass_design_n, stringResource(kind.nameRes()), layout + 1)
}

@Composable
private fun DesignCard(title: String, subtitle: String, preview: @Composable () -> Unit, onAdd: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onAdd) {
        Column(Modifier.padding(10.dp)) {
            preview()
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalIconButton(onClick = onAdd, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Add, stringResource(R.string.glass_gallery_add), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
