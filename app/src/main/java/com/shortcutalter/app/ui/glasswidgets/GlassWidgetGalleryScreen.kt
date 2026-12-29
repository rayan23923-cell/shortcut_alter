package com.shortcutalter.app.ui.glasswidgets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import com.shortcutalter.app.ui.theme.FilterChip
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.shortcutalter.app.ui.theme.EchoTitle
import com.shortcutalter.app.ui.theme.GlassDefaults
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
}

/** The gallery's order: what people look for first. */
private val SHELF = listOf(
    GlassWidgetKind.CLOCK, GlassWidgetKind.SYSTEM, GlassWidgetKind.APPS, GlassWidgetKind.WEATHER, GlassWidgetKind.DOCK,
    GlassWidgetKind.MEDIA, GlassWidgetKind.PRAYER, GlassWidgetKind.TOGGLES, GlassWidgetKind.SEARCH, GlassWidgetKind.DATE,
    GlassWidgetKind.PHOTO, GlassWidgetKind.NOTE, GlassWidgetKind.TODO, GlassWidgetKind.QUOTE, GlassWidgetKind.CONTACTS,
    GlassWidgetKind.QIBLA, GlassWidgetKind.HIJRI, GlassWidgetKind.COUNTDOWN, GlassWidgetKind.PROGRESS, GlassWidgetKind.ALARM,
    GlassWidgetKind.WORLDCLOCK, GlassWidgetKind.SOUNDFX, GlassWidgetKind.SCANNER,
).let { it + (GlassWidgetKind.entries - it.toSet()) }

/** The chips over the gallery. A kind may be in more than one. */
private enum class Shelf(val label: Int, vararg val kinds: GlassWidgetKind) {
    ALL(R.string.gallery_all, *GlassWidgetKind.entries.toTypedArray()),
    FAVORITES(R.string.gallery_favorites),
    TIME(R.string.gallery_time, GlassWidgetKind.CLOCK, GlassWidgetKind.DATE, GlassWidgetKind.WORLDCLOCK, GlassWidgetKind.ALARM, GlassWidgetKind.COUNTDOWN, GlassWidgetKind.PROGRESS),
    DEVICE(R.string.gallery_device, GlassWidgetKind.SYSTEM, GlassWidgetKind.TOGGLES, GlassWidgetKind.SOUNDFX, GlassWidgetKind.SCANNER),
    LAUNCH(R.string.gallery_launch, GlassWidgetKind.APPS, GlassWidgetKind.DOCK, GlassWidgetKind.SEARCH, GlassWidgetKind.CONTACTS),
    MEDIA(R.string.gallery_media, GlassWidgetKind.MEDIA, GlassWidgetKind.SOUNDFX, GlassWidgetKind.PHOTO),
    FAITH(R.string.gallery_faith, GlassWidgetKind.PRAYER, GlassWidgetKind.QIBLA, GlassWidgetKind.HIJRI, GlassWidgetKind.QUOTE),
    DAY(R.string.gallery_day, GlassWidgetKind.WEATHER, GlassWidgetKind.TODO, GlassWidgetKind.NOTE, GlassWidgetKind.QUOTE),
}

/** Wide designs take the full row in the gallery; the rest sit two per row. */
internal fun wide(kind: GlassWidgetKind, layout: Int): Boolean = when (kind) {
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
    GlassWidgetKind.PHOTO, GlassWidgetKind.SCANNER -> false
}

/** Preview height per design, close to the widget's real proportions. */
fun previewHeight(kind: GlassWidgetKind, layout: Int): Dp = when (kind) {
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
}

/** The strip under a design's black stage that carries its name. */
private val CAPTION = Color(0xFF17181B)

/** The room a design takes on a home screen, in cells: "2×2". */
private fun cells(kind: GlassWidgetKind, layout: Int): String {
    val h = previewHeight(kind, layout)
    val rows = when { h <= 100.dp -> 1; h <= 190.dp -> 2; else -> 3 }
    return "${if (wide(kind, layout)) 4 else 2}×$rows"
}

private val TILE = 158.dp
private val PILL = 64.dp

/**
 * The Widgets page: a search field over one black card per kind, each titled with its fading
 * echo and showing that kind's first design. A card opens all of its kind's designs; tapping
 * a design customizes a draft that is then pinned.
 */
@Composable
fun GlassWidgetGalleryScreen(header: @Composable () -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as ShortcutAlterApp).container }
    val shortcuts by container.repository.shortcuts.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var chip by rememberSaveable { mutableStateOf(Shelf.ALL) }
    var favorites by remember { mutableStateOf(WidgetFavorites.get(context)) }
    val onHeart: (WidgetDesign) -> Unit = { favorites = WidgetFavorites.toggle(context, it) }
    val pinUnsupported = stringResource(R.string.glass_gallery_pin_unsupported)
    val dockIds = shortcuts.take(GlassWidgetConfig.DOCK_SLOTS).map { it.id }
    val apps = remember { com.shortcutalter.app.widget.glass.GlassWidgetRenderer.everydayApps(context) }
    val shelf = rememberLazyListState()
    val kind = GlassWidgetKind.entries.find { it.name == open }
    BackHandler(kind != null) { open = null }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = header,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (kind != null) {
                KindDesigns(kind, dockIds, apps, favorites, onHeart, onBack = { open = null })
                return@Column
            }
            SearchPill(query, { query = it }, stringResource(R.string.gallery_search), Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp))
            LazyRow(
                Modifier.fillMaxWidth().padding(bottom = 8.dp), contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Shelf.entries) { s -> FilterChip(chip == s, { chip = s }, { Text(stringResource(s.label)) }) }
            }
            // Searching looks everywhere, whatever chip is on.
            if (chip == Shelf.FAVORITES && query.isBlank()) {
                val liked = WidgetDesigns.all.filter { WidgetFavorites.has(favorites, it) }
                if (liked.isEmpty()) Text(
                    stringResource(R.string.gallery_no_favorites), Modifier.fillMaxWidth().padding(32.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                ) else DesignGrid(liked, dockIds, apps, favorites, onHeart)
                return@Column
            }
            val names = SHELF.associateWith { k ->
                (listOf(stringResource(k.nameRes())) + (0 until k.layoutCount).map { designName(k, it) }).joinToString(" ")
            }
            val found = SHELF.filter { if (query.isBlank()) it in chip.kinds else names.getValue(it).contains(query.trim(), ignoreCase = true) }
            val single = stringResource(R.string.glass_widget_shortcut_name)
            LazyColumn(
                state = shelf,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(found, key = { it.name }) { k ->
                    val design = WidgetDesigns.of(k).first()
                    KindCard(stringResource(k.nameRes()), androidx.compose.ui.res.pluralStringResource(R.plurals.gallery_designs, k.layoutCount, k.layoutCount), tall = !wide(k, design.layout), onClick = { open = k.name }) {
                        DesignPreview(design, dockIds, apps)
                    }
                }
                if (if (query.isBlank()) chip == Shelf.ALL || chip == Shelf.LAUNCH else single.contains(query.trim(), ignoreCase = true)) item {
                    KindCard(single, stringResource(R.string.glass_widget_shortcut_desc), tall = false, onClick = {
                        if (!GlassWidgets.requestPinShortcutWidget(context)) scope.launch { snackbar.showSnackbar(pinUnsupported) }
                    }) { GlassWidgetPreview(null, GlassWidgetConfig(), shortcuts, Modifier.width(200.dp).height(PILL)) }
                }
                if (found.isEmpty() && !single.contains(query.trim(), ignoreCase = true)) item {
                    Text(
                        stringResource(R.string.gallery_none), Modifier.fillMaxWidth().padding(32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Every design of one kind. */
@Composable
private fun KindDesigns(kind: GlassWidgetKind, dockIds: List<String>, apps: List<String>, favorites: Set<String>, onHeart: (WidgetDesign) -> Unit, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
        Text(stringResource(kind.nameRes()), Modifier.padding(horizontal = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
    DesignGrid(WidgetDesigns.of(kind), dockIds, apps, favorites, onHeart)
}

/** Designs two to a row, wide ones alone in theirs, each with a heart. */
@Composable
private fun DesignGrid(designs: List<WidgetDesign>, dockIds: List<String>, apps: List<String>, favorites: Set<String>, onHeart: (WidgetDesign) -> Unit) {
    val context = LocalContext.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(designs, key = { it.id }, span = { GridItemSpan(if (wide(it.kind, it.layout)) maxLineSpan else 1) }) { design ->
            Column(
                Modifier.fillMaxWidth().clip(GlassDefaults.Shape).background(Color.Black)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.glass_gallery_add)) {
                        context.startActivity(com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity.draftIntent(context, design))
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().padding(14.dp).height(previewHeight(design.kind, design.layout)), contentAlignment = Alignment.Center) {
                    DesignPreview(design, dockIds, apps, fill = true)
                }
                Row(Modifier.fillMaxWidth().background(CAPTION).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 9.dp)) {
                        Text(designName(design.kind, design.layout), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(cells(design.kind, design.layout), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                    }
                    val liked = WidgetFavorites.has(favorites, design)
                    IconButton(onClick = { onHeart(design) }) {
                        Icon(
                            if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            stringResource(if (liked) R.string.gallery_unlike else R.string.gallery_like),
                            tint = if (liked) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
    }
}

/** The real widget at about its real size; [fill] lets a wide one take the whole row. */
@Composable
private fun DesignPreview(design: WidgetDesign, dockIds: List<String>, apps: List<String>, fill: Boolean = false) {
    val look by WidgetStudio.state(LocalContext.current).collectAsState()
    val config = (look ?: WidgetLook()).on(design.config()).copy(dockShortcutIds = dockIds, appPackages = apps)
    val h = previewHeight(design.kind, design.layout)
    val size = when {
        wide(design.kind, design.layout) -> if (fill) Modifier.fillMaxWidth() else Modifier.width(300.dp)
        h <= 70.dp -> Modifier.width(140.dp)
        else -> Modifier.width(h)
    }
    RemoteWidgetPreview(design.kind, config, size.height(h))
}

/** A black poster: the kind's name echoing down the start edge, its widget at the bottom end
 * ([tall] ones stand beside the name, wide ones under it). */
@Composable
private fun KindCard(title: String, subtitle: String, tall: Boolean, onClick: () -> Unit, preview: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(GlassDefaults.Shape).background(Color.Black)
            .clickable(role = Role.Button, onClickLabel = subtitle, onClick = onClick).padding(18.dp),
    ) {
        val name: @Composable (Modifier) -> Unit = { m ->
            Column(m) {
                EchoTitle(title)
                Text(subtitle, color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (tall) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            name(Modifier.weight(1f).align(Alignment.Top))
            preview()
        } else Column(Modifier.fillMaxWidth()) {
            name(Modifier)
            Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.BottomEnd) { preview() }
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
    return stringResource(R.string.glass_design_n, stringResource(kind.nameRes()), layout + 1)
}
