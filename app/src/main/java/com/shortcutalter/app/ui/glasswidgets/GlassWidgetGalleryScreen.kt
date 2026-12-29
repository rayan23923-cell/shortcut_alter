package com.shortcutalter.app.ui.glasswidgets

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.shortcutalter.app.ui.theme.GlassDefaults
import com.shortcutalter.app.ui.theme.EmptyState
import com.shortcutalter.app.ui.theme.pressScale
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Brush
import com.shortcutalter.app.ui.theme.HeaderButton
import com.shortcutalter.app.ui.theme.LocalBarRoom
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.TabPage
import com.shortcutalter.app.ui.theme.TextTabs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.shortcutalter.app.ui.theme.SearchPill
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.WidgetDesign
import com.shortcutalter.app.widget.glass.WidgetDesigns
import com.shortcutalter.app.widget.glass.WidgetFavorites
import com.shortcutalter.app.widget.glass.WidgetLook
import com.shortcutalter.app.widget.glass.WidgetStudio
import com.shortcutalter.app.widget.glass.mold.Molds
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
    GlassWidgetKind.TOGGLES -> R.string.glass_widget_toggles_name
    GlassWidgetKind.DIGITS -> R.string.glass_widget_digits_name
    GlassWidgetKind.DIAL -> R.string.glass_widget_dial_name
    GlassWidgetKind.CALENDAR -> R.string.glass_widget_calendar_name
    GlassWidgetKind.SWITCH -> R.string.glass_widget_switch_name
    GlassWidgetKind.LEVEL -> R.string.glass_widget_level_name
    GlassWidgetKind.DEVICE -> R.string.glass_widget_device_name
    GlassWidgetKind.LAUNCHER -> R.string.glass_widget_launcher_name
}

/** The order of the words over the gallery: what people look for first. */
private val SHELF = listOf(
    GlassWidgetKind.CLOCK, GlassWidgetKind.DIGITS, GlassWidgetKind.DIAL, GlassWidgetKind.SYSTEM, GlassWidgetKind.WEATHER, GlassWidgetKind.SWITCH, GlassWidgetKind.LEVEL,
    GlassWidgetKind.MEDIA, GlassWidgetKind.CALENDAR, GlassWidgetKind.DEVICE, GlassWidgetKind.LAUNCHER, GlassWidgetKind.APPS, GlassWidgetKind.DOCK, GlassWidgetKind.PRAYER, GlassWidgetKind.TOGGLES, GlassWidgetKind.SEARCH, GlassWidgetKind.DATE,
    GlassWidgetKind.PHOTO, GlassWidgetKind.NOTE, GlassWidgetKind.TODO, GlassWidgetKind.QUOTE, GlassWidgetKind.CONTACTS,
    GlassWidgetKind.QIBLA, GlassWidgetKind.HIJRI, GlassWidgetKind.COUNTDOWN, GlassWidgetKind.PROGRESS, GlassWidgetKind.ALARM,
    GlassWidgetKind.WORLDCLOCK, GlassWidgetKind.SOUNDFX, GlassWidgetKind.SCANNER,
).let { it + (GlassWidgetKind.entries - it.toSet()) }

/** Wide designs take the full row in the gallery; the rest sit two per row. */
internal fun wide(kind: GlassWidgetKind, layout: Int): Boolean = Molds.of(kind, layout)?.let { it.w > 200 && it.w / it.h > 1.3f } ?: when (kind) {
    GlassWidgetKind.PROGRESS, GlassWidgetKind.SOUNDFX, GlassWidgetKind.TODO, GlassWidgetKind.WORLDCLOCK -> true
    GlassWidgetKind.DOCK, GlassWidgetKind.APPS -> layout < 3
    GlassWidgetKind.CONTACTS -> layout < 2
    GlassWidgetKind.QUOTE -> layout != 3
    GlassWidgetKind.NOTE, GlassWidgetKind.SEARCH -> true
    GlassWidgetKind.PRAYER -> layout != 1
    GlassWidgetKind.DATE -> layout in 2..6
    GlassWidgetKind.HIJRI -> layout >= 1
    GlassWidgetKind.CLOCK -> layout in 3..5 || layout == 13
    GlassWidgetKind.SYSTEM, GlassWidgetKind.COUNTDOWN, GlassWidgetKind.QIBLA -> layout == 1
    GlassWidgetKind.MEDIA -> layout != 4 && layout != 9 && layout != 10
    GlassWidgetKind.WEATHER -> layout != 0 && layout != 5 && layout != 7 && layout != 8
    GlassWidgetKind.ALARM -> layout == 1
    GlassWidgetKind.TOGGLES -> layout == 0
    else -> false
}

/** Preview height per design, close to the widget's real proportions. */
fun previewHeight(kind: GlassWidgetKind, layout: Int): Dp = Molds.of(kind, layout)?.let { m ->
    if (wide(kind, layout)) (310 * m.h / m.w).coerceIn(64f, 210f).dp else if (m.w > m.h * 1.5f) PILL + 6.dp else TILE
} ?: when (kind) {
    GlassWidgetKind.CLOCK -> when (layout) { 3 -> 150.dp; 4, 5 -> 140.dp; 13 -> 160.dp; else -> TILE }
    GlassWidgetKind.DATE -> when (layout) { 2 -> 250.dp; 3 -> 140.dp; 7 -> TILE; else -> 160.dp }
    GlassWidgetKind.PROGRESS -> when (layout) { 0 -> 230.dp; else -> 170.dp }
    GlassWidgetKind.SYSTEM -> when (layout) { 0 -> 190.dp; 1 -> 130.dp; 4, 5 -> PILL; else -> TILE }
    GlassWidgetKind.COUNTDOWN -> if (layout == 1) 120.dp else TILE
    GlassWidgetKind.DOCK, GlassWidgetKind.APPS -> when (layout) { 0, 1 -> 110.dp; 3 -> TILE; else -> PILL }
    GlassWidgetKind.CONTACTS -> if (layout < 2) 110.dp else TILE
    GlassWidgetKind.NOTE -> if (layout == 3) 250.dp else 150.dp
    GlassWidgetKind.PRAYER -> when (layout) { 0 -> 250.dp; 1 -> 190.dp; 3 -> PILL; else -> 130.dp }
    GlassWidgetKind.QIBLA -> when (layout) { 0 -> 190.dp; 1 -> 120.dp; else -> TILE }
    GlassWidgetKind.QUOTE -> TILE
    GlassWidgetKind.HIJRI -> when (layout) { 0 -> 190.dp; 1 -> 120.dp; else -> 160.dp }
    GlassWidgetKind.PHOTO -> TILE
    GlassWidgetKind.SCANNER -> 150.dp
    GlassWidgetKind.MEDIA -> when (layout) { 0, 4 -> 140.dp; 1, 5 -> 90.dp; 2 -> 170.dp; 3 -> 150.dp; 6 -> 130.dp; 8 -> PILL; 9, 10 -> TILE; else -> 230.dp }
    GlassWidgetKind.SOUNDFX -> if (layout == 0) 210.dp else 220.dp
    GlassWidgetKind.WEATHER -> when (layout) { 0, 7, 8 -> TILE; 1 -> 175.dp; 2 -> 250.dp; 3 -> 235.dp; 5, 6 -> 70.dp; else -> 230.dp }
    GlassWidgetKind.TODO -> 230.dp
    GlassWidgetKind.SEARCH -> if (layout == 1) 140.dp else PILL
    GlassWidgetKind.WORLDCLOCK -> if (layout == 0) 230.dp else 140.dp
    GlassWidgetKind.ALARM -> if (layout == 0) 150.dp else 100.dp
    GlassWidgetKind.TOGGLES -> if (layout == 4) TILE else PILL
    else -> TILE
}

/** The room a design takes on a home screen, in cells: "2×2". */
private fun cells(kind: GlassWidgetKind, layout: Int): String {
    val h = previewHeight(kind, layout)
    val rows = when { h <= 100.dp -> 1; h <= 190.dp -> 2; else -> 3 }
    return "${if (wide(kind, layout)) 4 else 2}×$rows"
}

private val TILE = 158.dp
private val PILL = 64.dp
private val SMALL = 88.dp

/** How a design sits in the gallery: alone in its row, two to a row, or three (single icons). */
private fun perRow(design: WidgetDesign) = when {
    wide(design.kind, design.layout) -> 1
    design.kind == GlassWidgetKind.LAUNCHER -> 3
    else -> 2
}

private fun low(design: WidgetDesign) = previewHeight(design.kind, design.layout) <= 80.dp

/** [designs] as rows of one, two or three. A row holds designs of the same kind of height, so
 * a low one waits for the next low one instead of leaving a hole under itself. */
private fun rowsOf(designs: List<WidgetDesign>): List<List<WidgetDesign>> {
    val open = LinkedHashMap<Pair<Int, Boolean>, MutableList<WidgetDesign>>()
    val rows = mutableListOf<List<WidgetDesign>>()
    for (d in designs) {
        val per = perRow(d)
        val key = per to (per == 2 && low(d))
        val row = open.getOrPut(key) { mutableListOf() }
        row += d
        if (row.size == per) { rows += row; open.remove(key) }
    }
    return rows + open.values
}

/**
 * The Widgets page: every kind is a word under the title, with the number of its designs;
 * swiping goes from one to the next. Under it the designs themselves, each a card with its
 * name and a heart. Tapping one customizes a draft that is then pinned.
 */
@Composable
fun GlassWidgetGalleryScreen(header: @Composable (@Composable RowScope.() -> Unit) -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as ShortcutAlterApp).container }
    val shortcuts by container.repository.shortcuts.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var favorites by remember { mutableStateOf(WidgetFavorites.get(context)) }
    val onHeart: (WidgetDesign) -> Unit = { favorites = WidgetFavorites.toggle(context, it) }
    val pinUnsupported = stringResource(R.string.glass_gallery_pin_unsupported)
    val dockIds = shortcuts.take(GlassWidgetConfig.DOCK_SLOTS).map { it.id }
    val apps = remember { com.shortcutalter.app.widget.glass.GlassWidgetRenderer.everydayApps(context) }
    val liked = WidgetDesigns.all.filter { WidgetFavorites.has(favorites, it) }
    // The favourites come first; the page opens on the clocks beside them.
    val pager = rememberPagerState(initialPage = 1) { SHELF.size + 1 }
    BackHandler(query != null) { query = null }

    val shortcut: @Composable () -> Unit = {
        Card(stringResource(R.string.glass_widget_shortcut_name), PILL, onClick = {
            if (!GlassWidgets.requestPinShortcutWidget(context)) scope.launch { snackbar.showSnackbar(pinUnsupported) }
        }) { GlassWidgetPreview(null, GlassWidgetConfig(), shortcuts, Modifier.width(200.dp).height(PILL)) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Column {
                header {
                    HeaderButton(
                        if (query == null) Icons.Default.Search else Icons.Default.Close,
                        stringResource(if (query == null) R.string.gallery_search else R.string.common_cancel),
                    ) { query = if (query == null) "" else null }
                }
                val q = query
                if (q != null) SearchPill(q, { query = it }, stringResource(R.string.gallery_search), Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
                else TextTabs(
                    listOf(TabPage(FAVORITES, stringResource(R.string.gallery_favorites), liked.size)) + SHELF.map { TabPage(it.name, stringResource(it.nameRes()), it.layoutCount) },
                    if (pager.currentPage == 0) FAVORITES else SHELF[pager.currentPage - 1].name,
                    { key -> scope.launch { pager.animateScrollToPage(SHELF.indexOfFirst { it.name == key } + 1) } },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = LocalBarRoom.current)) },
    ) { padding ->
        val body = Modifier.fillMaxSize().padding(padding)
        val q = query
        if (q != null) {
            val kinds = SHELF.associateWith { stringResource(it.nameRes()) }
            val word = q.trim()
            val found = if (word.isEmpty()) SHELF.flatMap { WidgetDesigns.of(it).take(2) }
            else SHELF.flatMap { k ->
                val all = WidgetDesigns.of(k)
                if (kinds.getValue(k).contains(word, ignoreCase = true)) all else all.filter { designName(k, it.layout).contains(word, ignoreCase = true) }
            }
            val single = stringResource(R.string.glass_widget_shortcut_name).contains(word, ignoreCase = true)
            if (found.isEmpty() && !single) EmptyState(stringResource(R.string.gallery_none), body, stringResource(R.string.common_clear_search)) { query = "" }
            else DesignRows(found, dockIds, apps, favorites, onHeart, body, if (single) shortcut else null)
        } else HorizontalPager(pager, body, key = { if (it == 0) FAVORITES else SHELF[it - 1].name }) { page ->
            val kind = SHELF.getOrNull(page - 1)
            if (kind == null && liked.isEmpty()) EmptyState(stringResource(R.string.gallery_no_favorites), Modifier.fillMaxSize())
            else DesignRows(
                if (kind == null) liked else WidgetDesigns.of(kind), dockIds, apps, favorites, onHeart, Modifier.fillMaxSize(),
                if (kind == GlassWidgetKind.LAUNCHER) shortcut else null,
            )
        }
    }
}

private const val FAVORITES = "#favorites"

/** The designs of one page, [last] under them. */
@Composable
private fun DesignRows(designs: List<WidgetDesign>, dockIds: List<String>, apps: List<String>, favorites: Set<String>, onHeart: (WidgetDesign) -> Unit, modifier: Modifier, last: (@Composable () -> Unit)? = null) {
    val context = LocalContext.current
    val rows = remember(designs) { rowsOf(designs) }
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + LocalBarRoom.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(rows, key = { it.first().id }) { row ->
            val per = perRow(row.first())
            val stage = row.maxOf { if (per == 3) SMALL else previewHeight(it.kind, it.layout) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { design ->
                    Box(Modifier.weight(1f)) {
                        Card(
                            designName(design.kind, design.layout), stage, cells = cells(design.kind, design.layout).takeIf { per < 3 },
                            liked = WidgetFavorites.has(favorites, design), onHeart = { onHeart(design) },
                            onClick = { context.startActivity(com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity.draftIntent(context, design)) },
                        ) { DesignPreview(design, dockIds, apps, per) }
                    }
                }
                repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (last != null) item { last() }
    }
}

/** One widget on a dark card: its picture, then its name and a heart. */
@Composable
private fun Card(name: String, stage: Dp, onClick: () -> Unit, cells: String? = null, liked: Boolean = false, onHeart: (() -> Unit)? = null, preview: @Composable () -> Unit) {
    val shape = GlassDefaults.CardShape
    val source = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Column(
        Modifier.fillMaxWidth().pressScale(source, 0.98f).clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF1B1C24), Color(0xFF0F1013))))
            .border(0.8.dp, Color.White.copy(alpha = 0.05f), shape)
            .clickable(source, ripple(), role = Role.Button, onClickLabel = stringResource(R.string.glass_gallery_add), onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 16.dp).height(stage), contentAlignment = Alignment.Center) { preview() }
        Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (cells != null) Text(cells, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
            if (onHeart != null) Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onHeart() }, contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    stringResource(if (liked) R.string.gallery_unlike else R.string.gallery_like), Modifier.size(20.dp),
                    tint = if (liked) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

/** The real widget at about its real size; a wide one takes the whole row. */
@Composable
private fun DesignPreview(design: WidgetDesign, dockIds: List<String>, apps: List<String>, per: Int) {
    val look by WidgetStudio.state(LocalContext.current).collectAsState()
    val config = (look ?: WidgetLook()).on(design.config()).copy(dockShortcutIds = dockIds, appPackages = apps)
    val h = previewHeight(design.kind, design.layout)
    val size = when {
        per == 1 -> Modifier.fillMaxWidth().height(h)
        per == 3 -> if (low(design)) Modifier.fillMaxWidth().height(SMALL / 2) else Modifier.size(SMALL)
        low(design) -> Modifier.width(140.dp).height(h)
        else -> Modifier.size(h)
    }
    RemoteWidgetPreview(design.kind, config, size)
}

@Composable
fun finishName(key: String): String = stringResource(
    when (key) {
        "obsidian" -> R.string.glass_finish_obsidian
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
    Molds.of(kind, layout)?.name?.takeIf { it != 0 }?.let { return stringResource(it) }
    val names = when (kind) {
        GlassWidgetKind.CLOCK -> R.array.glass_clock_names
        GlassWidgetKind.MEDIA -> R.array.glass_media_names
        GlassWidgetKind.SYSTEM -> R.array.glass_battery_names
        GlassWidgetKind.TOGGLES -> R.array.glass_toggles_names
        GlassWidgetKind.WEATHER -> R.array.glass_weather_names
        GlassWidgetKind.TODO -> R.array.glass_todo_names
        else -> 0
    }
    if (names != 0) {
        val list = androidx.compose.ui.res.stringArrayResource(names)
        list.getOrNull(layout)?.let { return it }
    }
    // Counted as the gallery shows them: the drawn designs come first.
    val n = if (layout >= kind.molded) layout - kind.molded else layout + Molds.of(kind).size
    return stringResource(R.string.glass_design_n, stringResource(kind.nameRes()), n + 1)
}
