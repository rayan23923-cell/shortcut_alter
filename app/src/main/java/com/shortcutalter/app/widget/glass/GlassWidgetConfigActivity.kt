package com.shortcutalter.app.widget.glass

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.content.Intent
import android.os.Bundle
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.glasswidgets.RemoteWidgetPreview
import com.shortcutalter.app.ui.studio.Section
import com.shortcutalter.app.ui.studio.SwatchRow
import com.shortcutalter.app.ui.glasswidgets.previewHeight
import com.shortcutalter.app.ui.qibla.CityPickerDialog
import com.shortcutalter.core.prayer.PrayerMethod
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.shortcutalter.app.ui.theme.FilterChip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.model.Shortcut
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ScaledIcons

/**
 * Customization for every glass widget kind: launched by the launcher when a widget is
 * placed (APPWIDGET_CONFIGURE), from the widget's own "Customize"/reconfigure action, or
 * by tapping a countdown/empty dock slot. Shows a live preview at the top that follows
 * every change, the kind's designs, and what is this widget's alone (countdown title/date,
 * dock slots, city). Colours, glass and font belong to all widgets and live in the Studio tab.
 */
class GlassWidgetConfigActivity : ScaledActivity() {
    private var widgetId = INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Placement is aborted if the user backs out of a first-time configure; a widget
        // being re-customized is already placed, so cancelling just keeps its old look.
        setResult(RESULT_CANCELED)

        // Draft mode (from the gallery): customize first, then pin the widget already set up.
        val draftKind = intent?.getStringExtra(EXTRA_DRAFT_KIND)?.let { k -> GlassWidgetKind.entries.firstOrNull { it.name == k } }
        val draft = draftKind != null
        widgetId = if (draft) {
            savedInstanceState?.getInt(STATE_DRAFT_ID) ?: intent.getIntExtra(EXTRA_DRAFT_ID, 0).takeIf { it < 0 } ?: GlassWidgets.newDraftId()
        } else {
            intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID) ?: INVALID_APPWIDGET_ID
        }
        // A widget on Wamid Island's page: same customizer, but it is saved there, not pinned.
        val islandStore = com.shortcutalter.app.island.IslandStore.get(this)
        val forIsland = draft && intent.getBooleanExtra(EXTRA_FOR_ISLAND, false)
        val islandKind = islandStore.config.value.menuWidgets.firstOrNull { it.id == widgetId }
            ?.let { w -> GlassWidgetKind.entries.firstOrNull { it.name == w.kind } }
        if (forIsland && savedInstanceState == null) {
            widgetId = com.shortcutalter.app.island.IslandConfig.newWidgetId(islandStore.config.value.menuWidgets)
        }
        val kind = draftKind ?: islandKind ?: if (widgetId == INVALID_APPWIDGET_ID) null else GlassWidgets.kindOf(this, widgetId)
        if (kind == null) {
            finish()
            return
        }

        val store = GlassWidgetStore(this)
        val container = (application as ShortcutAlterApp).container
        val initial = if (draft && savedInstanceState == null && !intent.hasExtra(EXTRA_DRAFT_ID)) {
            val finish = GlassPalette.finishes.firstOrNull { it.key == intent.getStringExtra(EXTRA_DRAFT_FINISH) }?.style ?: GlassWidgetStyle()
            var c = GlassWidgetConfig(style = finish.copy(accent = intent.getIntExtra(EXTRA_DRAFT_ACCENT, finish.accent)), layout = intent.getIntExtra(EXTRA_DRAFT_LAYOUT, 0))
            if (kind == GlassWidgetKind.DOCK) {
                c = c.copy(dockShortcutIds = container.repository.shortcuts.value.take(GlassWidgetConfig.DOCK_SLOTS).map { it.id })
            }
            c
        } else {
            store.get(widgetId)
        }

        setContent {
            val themeMode by container.themeStore.mode.collectAsState()
            ShortcutAlterTheme(mode = themeMode) {
                val shortcuts by container.repository.shortcuts.collectAsState()
                GlassWidgetCustomizer(
                    widgetId = widgetId,
                    kind = kind,
                    initial = initial,
                    shortcuts = shortcuts,
                    saveLabel = if (forIsland) R.string.island_widget_add else if (draft) R.string.glass_config_add_home else R.string.glass_config_save,
                    onSave = { config ->
                        store.save(widgetId, config)
                        if (forIsland || islandKind != null) {
                            islandStore.update { c ->
                                if (c.menuWidgets.any { it.id == widgetId }) c
                                else c.copy(menuWidgets = c.menuWidgets + com.shortcutalter.app.island.IslandWidget(widgetId, kind.name))
                            }
                            com.shortcutalter.app.island.IslandController.refreshWidgets()
                            finish()
                            return@GlassWidgetCustomizer
                        }
                        if (draft) {
                            if (GlassWidgets.requestPinDraft(this, kind, widgetId)) {
                                android.widget.Toast.makeText(this, R.string.glass_config_add_hint, android.widget.Toast.LENGTH_LONG).show()
                                finish()
                            } else {
                                android.widget.Toast.makeText(this, R.string.glass_gallery_pin_unsupported, android.widget.Toast.LENGTH_LONG).show()
                            }
                            return@GlassWidgetCustomizer
                        }
                        GlassWidgets.redraw(this, widgetId)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    },
                    onCancel = { finish() },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_DRAFT_ID, widgetId)
    }

    companion object {
        const val EXTRA_RECONFIGURE = "glass_reconfigure"
        const val EXTRA_DRAFT_KIND = "glass_draft_kind"
        const val EXTRA_DRAFT_LAYOUT = "glass_draft_layout"
        const val EXTRA_DRAFT_FINISH = "glass_draft_finish"
        const val EXTRA_DRAFT_ACCENT = "glass_draft_accent"
        /** A draft whose settings are already in [GlassWidgetStore] (one designed by Gemini). */
        private const val EXTRA_DRAFT_ID = "glass_draft_id"
        const val EXTRA_FOR_ISLAND = "for_island"
        private const val STATE_DRAFT_ID = "draft_id"

        /** Changes a widget already on the island's page. */
        fun islandIntent(context: android.content.Context, widgetId: Int): Intent =
            Intent(context, GlassWidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        /** Opens the customizer for a new widget that starts out as [config]. */
        fun draftIntent(context: android.content.Context, kind: GlassWidgetKind, config: GlassWidgetConfig): Intent {
            val id = GlassWidgets.newDraftId()
            // Asked for in a given look, so it keeps it.
            GlassWidgetStore(context).save(id, config.copy(ownLook = true))
            return Intent(context, GlassWidgetConfigActivity::class.java).putExtra(EXTRA_DRAFT_KIND, kind.name).putExtra(EXTRA_DRAFT_ID, id)
        }

        /** Opens the customizer for a gallery design that isn't on the home screen yet. */
        fun draftIntent(context: android.content.Context, design: WidgetDesign): Intent =
            Intent(context, GlassWidgetConfigActivity::class.java)
                .putExtra(EXTRA_DRAFT_KIND, design.kind.name)
                .putExtra(EXTRA_DRAFT_LAYOUT, design.layout)
                .putExtra(EXTRA_DRAFT_FINISH, design.finish.key)
                .putExtra(EXTRA_DRAFT_ACCENT, design.finish.style.accent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassWidgetCustomizer(
    widgetId: Int,
    kind: GlassWidgetKind,
    initial: GlassWidgetConfig,
    shortcuts: List<Shortcut>,
    saveLabel: Int = R.string.glass_config_save,
    onSave: (GlassWidgetConfig) -> Unit,
    onCancel: () -> Unit,
) {
    var config by remember { mutableStateOf(initial) }
    // Bumped when an app-wide setting the preview reads (prayer corrections) changes.
    var adjustTick by remember { mutableStateOf(0) }
    // Colours and font come from the Studio, also when they change there while this is open.
    val look by WidgetStudio.state(LocalContext.current).collectAsState()
    val shown = (look ?: WidgetLook()).on(config)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.glass_config_title), fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(0.7f).height(52.dp)) {
                    Text(stringResource(R.string.common_cancel))
                }
                Button(onClick = { onSave(config) }, modifier = Modifier.weight(1.3f).height(52.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(stringResource(saveLabel), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                // Shown over a wallpaper-like backdrop so the glass reads the way it will at home.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(com.shortcutalter.app.ui.theme.SmoothCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF283E8C), Color(0xFF4B3A8F), Color(0xFF1F6FB2), Color(0xFF9A6A55))))
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.runtime.key(adjustTick) {
                        // Square designs stay square here, as they will on the home screen.
                        val h = previewHeight(kind, config.layout)
                        val wide = com.shortcutalter.app.ui.glasswidgets.wide(kind, config.layout)
                        RemoteWidgetPreview(kind, shown, (if (wide) Modifier.fillMaxWidth() else Modifier.width(h)).height(h), revision = adjustTick)
                    }
                }
            }

            if (kind.layoutCount > 1) {
                item {
                    Section(stringResource(R.string.glass_config_layout)) {
                        LayoutPicker(kind, shown) { config = config.copy(layout = it) }
                    }
                }
            }
            item { LookSection(config.ownLook) { config = config.copy(ownLook = false) } }
            when (kind) {
                GlassWidgetKind.NOTE -> item { TextSection(config, R.string.glass_config_note, R.string.glass_config_note_title, R.string.glass_note_placeholder) { config = it } }
                GlassWidgetKind.QUOTE -> item { TextSection(config, R.string.glass_config_quote, R.string.glass_config_quote_caption, R.string.glass_config_quote_hint) { config = it } }
                GlassWidgetKind.PRAYER -> {
                    item { PlaceSection(config, withMethod = true) { config = it } }
                    item { PrayerAdjustSection { adjustTick++ } }
                }
                GlassWidgetKind.QIBLA -> item { PlaceSection(config, withMethod = false) { config = it } }
                GlassWidgetKind.PHOTO -> item { PhotoSection(widgetId, config) { config = it } }
                GlassWidgetKind.MEDIA, GlassWidgetKind.SOUNDFX -> item { MediaSection() }
                GlassWidgetKind.TODO -> item {
                    val context = LocalContext.current
                    Section(stringResource(R.string.todo_title)) {
                        OutlinedTextField(
                            value = config.caption,
                            onValueChange = { config = config.copy(caption = it.take(60)) },
                            label = { Text(stringResource(R.string.todo_note_title)) },
                            placeholder = { Text(stringResource(R.string.todo_title)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.todo_note_color), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        SwatchRow(
                            GlassPalette.noteColors.map { it.argb },
                            selected = if (config.ownLook) config.style.tint else 0,
                        ) { c -> config = config.copy(style = GlassPalette.noteStyle(c), ownLook = true) }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = {
                            context.startActivity(android.content.Intent(context, com.shortcutalter.app.todo.TodoActivity::class.java))
                        }) { Text(stringResource(R.string.todo_open_list)) }
                    }
                }
                GlassWidgetKind.WORLDCLOCK -> item { WorldClockSection(config) { config = it } }
                GlassWidgetKind.WEATHER -> {
                    item { PlaceSection(config, withMethod = false) { config = it } }
                    item { WeatherSection(config) { adjustTick++ } }
                }
                else -> Unit
            }

            if (kind == GlassWidgetKind.COUNTDOWN) {
                item { CountdownSection(config) { config = it } }
            }
            if (kind == GlassWidgetKind.APPS || kind == GlassWidgetKind.LAUNCHER) {
                item { AppsSection(config, if (kind == GlassWidgetKind.LAUNCHER) 1 else GlassWidgetConfig.DOCK_SLOTS) { config = it } }
            } else if (kind == GlassWidgetKind.CONTACTS) {
                item { ContactsSection(config) { config = it } }
            } else if (kind == GlassWidgetKind.DOCK) {
                item { DockSection(config, shortcuts) { config = it } }
            } else {
                item { TapSection(config, shortcuts) { config = it } }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountdownSection(config: GlassWidgetConfig, onChange: (GlassWidgetConfig) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val target = config.countdownEpochDay?.let(LocalDate::ofEpochDay) ?: GlassWidgetMath.nextNewYear(LocalDate.now())
    Section(stringResource(R.string.glass_config_countdown)) {
        OutlinedTextField(
            value = config.countdownTitle,
            onValueChange = { onChange(config.copy(countdownTitle = it.take(40))) },
            label = { Text(stringResource(R.string.glass_config_countdown_title)) },
            placeholder = { Text(stringResource(R.string.glass_countdown_default_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.DateRange, null)
            Spacer(Modifier.width(8.dp))
            Text(GlassWidgetRenderer.formatDate(target))
        }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = target.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onChange(config.copy(countdownEpochDay = day.toEpochDay()))
                    }
                    picking = false
                }) { Text(stringResource(R.string.common_ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.common_cancel)) } },
        ) {
            DatePicker(state)
        }
    }
}

@Composable
private fun DockSection(config: GlassWidgetConfig, shortcuts: List<Shortcut>, onChange: (GlassWidgetConfig) -> Unit) {
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    val slots = List(GlassWidgetConfig.DOCK_SLOTS) { config.dockShortcutIds.getOrNull(it).orEmpty() }
    Section(stringResource(R.string.glass_config_dock)) {
        slots.forEachIndexed { index, id ->
            val shortcut = shortcuts.find { it.id == id }
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    if (shortcut != null) ShortcutGlyphBadge(shortcut, size = 36.dp)
                    else Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(36.dp))
                },
                headlineContent = { Text(shortcut?.name ?: stringResource(R.string.glass_config_dock_slot_empty, index + 1)) },
                modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { pickingSlot = index },
            )
        }
    }
    pickingSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { pickingSlot = null },
            title = { Text(stringResource(R.string.glass_config_dock_pick)) },
            text = {
                LazyColumn {
                    item {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.glass_config_dock_clear)) },
                            modifier = Modifier.clickable {
                                onChange(config.copy(dockShortcutIds = slots.toMutableList().also { it[slot] = "" }))
                                pickingSlot = null
                            },
                        )
                    }
                    items(shortcuts, key = { it.id }) { shortcut ->
                        ListItem(
                            leadingContent = { ShortcutGlyphBadge(shortcut, size = 32.dp) },
                            headlineContent = { Text(shortcut.name) },
                            modifier = Modifier.clickable {
                                onChange(config.copy(dockShortcutIds = slots.toMutableList().also { it[slot] = shortcut.id }))
                                pickingSlot = null
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingSlot = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun SlotRow(index: Int, title: String?, leading: @Composable () -> Unit, onClick: () -> Unit, onClear: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = leading,
        headlineContent = { Text(title ?: stringResource(R.string.glass_config_slot_empty, index + 1)) },
        trailingContent = if (title != null) {
            { TextButton(onClick = onClear) { Text(stringResource(R.string.glass_config_slot_clear)) } }
        } else {
            null
        },
        modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
    )
}

/** APPS: pick up to four launchable apps (icon + name list, no package typing). */
@Composable
private fun AppsSection(config: GlassWidgetConfig, count: Int, onChange: (GlassWidgetConfig) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    val slots = List(GlassWidgetConfig.DOCK_SLOTS) { config.appPackages.getOrNull(it).orEmpty() }
    fun set(slot: Int, value: String) = onChange(config.copy(appPackages = slots.toMutableList().also { it[slot] = value }))
    Section(stringResource(R.string.glass_config_apps)) {
        slots.take(count).forEachIndexed { index, pkg ->
            val pm = context.packageManager
            val label = remember(pkg) {
                if (pkg.isBlank()) null else runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
            }
            val icon = remember(pkg) {
                if (pkg.isBlank()) null else runCatching {
                    pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
                }.getOrNull()
            }
            SlotRow(
                index, label,
                leading = {
                    if (icon != null) ScaledIcons { androidx.compose.foundation.Image(icon, null, Modifier.size(36.dp)) }
                    else Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(36.dp))
                },
                onClick = { pickingSlot = index },
                onClear = { set(index, "") },
            )
        }
    }
    pickingSlot?.let { slot ->
        com.shortcutalter.app.ui.editor.AppPickerDialog(
            onPick = { set(slot, it); pickingSlot = null },
            onDismiss = { pickingSlot = null },
            returnPackage = true,
        )
    }
}

/**
 * CONTACTS: pick up to four people from the system contact picker. Picking a phone row
 * grants read access to just that row, so no contacts permission is needed; the name and
 * number are kept with the widget.
 */
@Composable
private fun ContactsSection(config: GlassWidgetConfig, onChange: (GlassWidgetConfig) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    val slots = List(GlassWidgetConfig.DOCK_SLOTS) { config.contacts.getOrNull(it).orEmpty() }
    fun set(slot: Int, value: String) = onChange(config.copy(contacts = slots.toMutableList().also { it[slot] = value }))
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val slot = pickingSlot
        pickingSlot = null
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        if (slot == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0).orEmpty().replace(GlassWidgetRenderer.CONTACT_SEP, " ").replace("|", " ")
                    val number = c.getString(1).orEmpty().replace("|", "")
                    if (number.isNotBlank()) set(slot, name + GlassWidgetRenderer.CONTACT_SEP + number)
                }
            }
        }
    }
    Section(stringResource(R.string.glass_config_contacts)) {
        slots.forEachIndexed { index, entry ->
            val name = entry.substringBefore(GlassWidgetRenderer.CONTACT_SEP).takeIf { entry.isNotBlank() }
            SlotRow(
                index, name?.ifBlank { entry.substringAfter(GlassWidgetRenderer.CONTACT_SEP) },
                leading = {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(name?.firstOrNull()?.toString() ?: "+", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                },
                onClick = {
                    pickingSlot = index
                    runCatching {
                        picker.launch(Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                    }.onFailure { pickingSlot = null }
                },
                onClear = { set(index, "") },
            )
        }
    }
}

/** Per-prayer correction in minutes (app-wide: every prayer widget and voice answers). */
@Composable
private fun PrayerAdjustSection(onChanged: () -> Unit) {
    val context = LocalContext.current
    var offsets by remember { mutableStateOf(PrayerAdjustments.get(context)) }
    Section(stringResource(R.string.prayer_adjust_title)) {
        Text(
            stringResource(R.string.prayer_adjust_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        com.shortcutalter.core.prayer.Prayer.entries.forEach { prayer ->
            val value = offsets[prayer] ?: 0
            fun change(delta: Int) {
                PrayerAdjustments.set(context, prayer, value + delta)
                offsets = PrayerAdjustments.get(context)
                GlassWidgets.refreshKind(context, GlassWidgetKind.PRAYER)
                onChanged()
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(GlassWidgetRenderer.prayerName(context, prayer), modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { change(-1) }, enabled = value > -60, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("−") }
                Text(
                    if (value == 0) "0" else (if (value > 0) "+" else "−") + kotlin.math.abs(value),
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.width(56.dp),
                )
                OutlinedButton(onClick = { change(1) }, enabled = value < 60, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("+") }
            }
        }
    }
}

@Composable
private fun TextSection(config: GlassWidgetConfig, title: Int, captionLabel: Int, placeholder: Int, onChange: (GlassWidgetConfig) -> Unit) {
    Section(stringResource(title)) {
        OutlinedTextField(
            value = config.text,
            onValueChange = { onChange(config.copy(text = it.take(400))) },
            placeholder = { Text(stringResource(placeholder)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = config.caption,
            onValueChange = { onChange(config.copy(caption = it.take(60))) },
            label = { Text(stringResource(captionLabel)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlaceSection(config: GlassWidgetConfig, withMethod: Boolean, onChange: (GlassWidgetConfig) -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val place = remember(config.cityId) { WidgetPlace.resolve(context, config.cityId) }
    Section(stringResource(R.string.glass_config_city)) {
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text(place.name) }
        if (withMethod) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.glass_config_method), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrayerMethod.entries.forEach { method ->
                    FilterChip(
                        selected = config.prayerMethod == method.name,
                        onClick = { onChange(config.copy(prayerMethod = method.name)) },
                        label = { Text(stringResource(methodName(method))) },
                    )
                }
            }
        }
    }
    if (picking) {
        CityPickerDialog(selected = config.cityId, onPick = { onChange(config.copy(cityId = it)); picking = false }, onDismiss = { picking = false })
    }
}

private fun methodName(method: PrayerMethod): Int = when (method) {
    PrayerMethod.MWL -> R.string.prayer_method_mwl
    PrayerMethod.ISNA -> R.string.prayer_method_isna
    PrayerMethod.EGYPT -> R.string.prayer_method_egypt
    PrayerMethod.UMM_AL_QURA -> R.string.prayer_method_umm_al_qura
    PrayerMethod.KARACHI -> R.string.prayer_method_karachi
    PrayerMethod.TEHRAN -> R.string.prayer_method_tehran
    PrayerMethod.JAFARI -> R.string.prayer_method_jafari
}

@Composable
private fun PhotoSection(widgetId: Int, config: GlassWidgetConfig, onChange: (GlassWidgetConfig) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { WidgetPhotos.importPhoto(context, widgetId, uri) }
                if (path != null) onChange(config.copy(photoPath = path))
            }
        }
    }
    Section(stringResource(R.string.glass_config_photo)) {
        Button(
            onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.glass_config_photo_pick)) }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = config.caption,
            onValueChange = { onChange(config.copy(caption = it.take(40))) },
            label = { Text(stringResource(R.string.glass_config_photo_caption)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** "When tapped": the kind's own action, or run one of the user's shortcuts. */
@Composable
private fun TapSection(config: GlassWidgetConfig, shortcuts: List<Shortcut>, onChange: (GlassWidgetConfig) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val chosen = shortcuts.find { it.id == config.tapShortcutId }
    Section(stringResource(R.string.glass_config_tap)) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { if (chosen != null) ShortcutGlyphBadge(chosen, size = 36.dp) },
            headlineContent = { Text(chosen?.name ?: stringResource(R.string.glass_config_tap_default)) },
            supportingContent = { Text(stringResource(R.string.glass_config_tap_hint)) },
            modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { picking = true },
        )
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.glass_config_tap)) },
            text = {
                LazyColumn {
                    item {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.glass_config_tap_default)) },
                            modifier = Modifier.clickable { onChange(config.copy(tapShortcutId = "")); picking = false },
                        )
                    }
                    items(shortcuts, key = { it.id }) { shortcut ->
                        ListItem(
                            leadingContent = { ShortcutGlyphBadge(shortcut, size = 32.dp) },
                            headlineContent = { Text(shortcut.name) },
                            modifier = Modifier.clickable { onChange(config.copy(tapShortcutId = shortcut.id)); picking = false },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

/** Media widgets: optional notification access (to show other apps' song and seek in it)
 * and a shortcut to the sound effects screen. */
@Composable
private fun MediaSection() {
    val context = LocalContext.current
    val granted = remember { com.shortcutalter.app.trigger.NotificationTriggerService.isEnabled(context) }
    Section(stringResource(R.string.glass_media_section)) {
        Text(
            stringResource(if (granted) R.string.glass_media_access_on else R.string.glass_media_access_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!granted) {
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }) { Text(stringResource(R.string.glass_media_grant)) }
            }
            Button(onClick = {
                context.startActivity(android.content.Intent(context, com.shortcutalter.app.audio.SoundFxActivity::class.java))
            }) { Text(stringResource(R.string.fx_title)) }
        }
    }
}

/** Up to three cities after "here"; defaults to Mecca, London and New York. */
@Composable
private fun WorldClockSection(config: GlassWidgetConfig, onChange: (GlassWidgetConfig) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val arabic = java.util.Locale.getDefault().language == "ar"
    val ids = config.cities.ifEmpty { GlassWidgetRenderer.DEFAULT_WORLD_CITIES }
    Section(stringResource(R.string.worldclock_cities)) {
        ids.forEach { id ->
            val city = WidgetCities.byId(id) ?: return@forEach
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (arabic) city.ar else city.en, Modifier.weight(1f))
                TextButton(onClick = { onChange(config.copy(cities = ids - id)) }) { Text(stringResource(R.string.worldclock_remove)) }
            }
        }
        if (ids.size < 3) {
            OutlinedButton(onClick = { picking = true }) { Text(stringResource(R.string.worldclock_add_city)) }
        }
    }
    if (picking) {
        com.shortcutalter.app.ui.qibla.CityPickerDialog(
            selected = "",
            onPick = { id -> if (id.isNotBlank() && id !in ids) onChange(config.copy(cities = ids + id)); picking = false },
            onDismiss = { picking = false },
        )
    }
}

/** Units, a manual refresh and the data credit (Open-Meteo, CC BY 4.0). Opening it
 * fetches the chosen place so the preview shows real weather. */
@Composable
private fun WeatherSection(config: GlassWidgetConfig, onUpdated: () -> Unit) {
    val context = LocalContext.current
    var fahrenheit by remember { mutableStateOf(com.shortcutalter.app.weather.WeatherStore.unit(context) == com.shortcutalter.core.weather.TempUnit.FAHRENHEIT) }
    var loading by remember { mutableStateOf(false) }
    val main = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    fun refresh() {
        loading = true
        val place = WidgetPlace.resolve(context, config.cityId)
        com.shortcutalter.app.weather.WeatherStore.fetchAsync(context, place) { main.post { loading = false; onUpdated() } }
    }
    androidx.compose.runtime.LaunchedEffect(config.cityId) { refresh() }
    Section(stringResource(R.string.weather_section)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.weather_fahrenheit), Modifier.weight(1f))
            Switch(checked = fahrenheit, onCheckedChange = {
                fahrenheit = it
                com.shortcutalter.app.weather.WeatherStore.setFahrenheit(context, it)
                onUpdated()
            })
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { refresh() }, enabled = !loading) {
            Text(stringResource(if (loading) R.string.weather_loading else R.string.weather_refresh))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.weather_attribution),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Every layout of the kind as a small live preview: tap one to use it. */
@Composable
private fun LayoutPicker(kind: GlassWidgetKind, config: GlassWidgetConfig, onPick: (Int) -> Unit) {
    // Same order as the gallery, opened at the current design.
    val order = remember(kind) { (WidgetDesigns.of(kind).map { it.layout } + (0 until kind.layoutCount)).distinct() }
    val list = androidx.compose.foundation.lazy.rememberLazyListState(order.indexOf(config.layout).coerceAtLeast(0))
    LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(order.size, key = { order[it] }) { index ->
            val i = order[index]
            // Drawn at its size on the home screen, then scaled down as one picture.
            val natural = com.shortcutalter.app.ui.glasswidgets.previewHeight(kind, i).let { h ->
                androidx.compose.ui.unit.DpSize(if (com.shortcutalter.app.ui.glasswidgets.wide(kind, i)) 300.dp else h, h)
            }
            val scale = minOf(92f / natural.height.value, 168f / natural.width.value)
            val selected = config.layout == i
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(width = (natural.width * scale + 12.dp).coerceAtLeast(104.dp), height = 104.dp)
                        .clip(com.shortcutalter.app.ui.theme.SmoothCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF2E4A62), Color(0xFF5B4B73), Color(0xFF9A6A55))))
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f),
                            com.shortcutalter.app.ui.theme.SmoothCornerShape(18.dp),
                        )
                        .clickable { onPick(i) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    com.shortcutalter.app.ui.glasswidgets.RemoteWidgetPreview(
                        kind, config.copy(layout = i),
                        Modifier.requiredSize(natural).graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                    // The preview is a real widget view that would take the tap; this layer gives it to the picker.
                    Box(Modifier.fillMaxSize().clickable { onPick(i) })
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    com.shortcutalter.app.ui.glasswidgets.designName(kind, i),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Where this widget's colours come from, and the way there. */
@Composable
private fun LookSection(own: Boolean, onFollow: () -> Unit) {
    val context = LocalContext.current
    Section(stringResource(R.string.studio_look)) {
        Text(
            stringResource(if (own) R.string.studio_own_look else R.string.studio_shared_look),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        if (own) OutlinedButton(onClick = onFollow, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.studio_follow)) }
        else OutlinedButton(
            onClick = { context.startActivity(Intent(context, com.shortcutalter.app.MainActivity::class.java).putExtra(com.shortcutalter.app.MainActivity.EXTRA_OPEN_TAB, com.shortcutalter.app.MainActivity.TAB_STUDIO)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.studio_open)) }
    }
}
