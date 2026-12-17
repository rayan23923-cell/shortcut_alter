package com.shortcutalter.app.widget.glass

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.glasswidgets.GlassAccentSwatches
import com.shortcutalter.app.ui.glasswidgets.GlassTintSwatches
import com.shortcutalter.app.ui.glasswidgets.GlassWidgetPreview
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.model.Shortcut
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Customization for every glass widget kind: launched by the launcher when a widget is
 * placed (APPWIDGET_CONFIGURE), from the widget's own "Customize"/reconfigure action, or
 * by tapping a countdown/empty dock slot. Shows a live preview at the top that follows
 * every change, then the shared style controls (tint, opacity, text, accent) and the
 * kind-specific ones (countdown title/date, dock slots).
 */
class GlassWidgetConfigActivity : ComponentActivity() {
    private var widgetId = INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Placement is aborted if the user backs out of a first-time configure; a widget
        // being re-customized is already placed, so cancelling just keeps its old look.
        setResult(RESULT_CANCELED)

        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID) ?: INVALID_APPWIDGET_ID
        val kind = if (widgetId == INVALID_APPWIDGET_ID) null else GlassWidgets.kindOf(this, widgetId)
        if (kind == null) {
            finish()
            return
        }

        val store = GlassWidgetStore(this)
        val container = (application as ShortcutAlterApp).container
        val initial = store.get(widgetId)

        setContent {
            val themeMode by container.themeStore.mode.collectAsState()
            ShortcutAlterTheme(mode = themeMode) {
                val shortcuts by container.repository.shortcuts.collectAsState()
                GlassWidgetCustomizer(
                    kind = kind,
                    initial = initial,
                    shortcuts = shortcuts,
                    onSave = { config ->
                        store.save(widgetId, config)
                        GlassWidgets.redraw(this, widgetId)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    },
                    onCancel = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_RECONFIGURE = "glass_reconfigure"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassWidgetCustomizer(
    kind: GlassWidgetKind,
    initial: GlassWidgetConfig,
    shortcuts: List<Shortcut>,
    onSave: (GlassWidgetConfig) -> Unit,
    onCancel: () -> Unit,
) {
    var config by remember { mutableStateOf(initial) }
    fun updateStyle(transform: (GlassWidgetStyle) -> GlassWidgetStyle) {
        config = config.copy(style = transform(config.style))
    }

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
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text(stringResource(R.string.common_cancel))
                }
                Button(onClick = { onSave(config) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text(stringResource(R.string.glass_config_save), fontWeight = FontWeight.Bold)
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
                GlassWidgetPreview(
                    kind = kind,
                    config = config,
                    shortcuts = shortcuts,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                )
            }

            if (kind == GlassWidgetKind.COUNTDOWN) {
                item { CountdownSection(config) { config = it } }
            }
            if (kind == GlassWidgetKind.DOCK) {
                item { DockSection(config, shortcuts) { config = it } }
            }

            item {
                Section(stringResource(R.string.glass_config_tint)) {
                    SwatchRow(GlassTintSwatches.map { it.argb }, selected = config.style.tint) { c -> updateStyle { it.copy(tint = c) } }
                }
            }
            item {
                Section(stringResource(R.string.glass_config_opacity, config.style.opacity)) {
                    Slider(
                        value = config.style.opacity.toFloat(),
                        onValueChange = { v -> updateStyle { it.copy(opacity = v.toInt()) } },
                        valueRange = 0f..100f,
                    )
                }
            }
            item {
                Section(stringResource(R.string.glass_config_text)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = config.style.lightText,
                            onClick = { updateStyle { it.copy(lightText = true) } },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                        ) { Text(stringResource(R.string.glass_config_text_light)) }
                        SegmentedButton(
                            selected = !config.style.lightText,
                            onClick = { updateStyle { it.copy(lightText = false) } },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                        ) { Text(stringResource(R.string.glass_config_text_dark)) }
                    }
                }
            }
            if (kind != GlassWidgetKind.CLOCK && kind != GlassWidgetKind.DOCK) {
                item {
                    Section(stringResource(R.string.glass_config_accent)) {
                        SwatchRow(GlassAccentSwatches.map { it.argb }, selected = config.style.accent) { c -> updateStyle { it.copy(accent = c) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SwatchRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(colors) { argb ->
            val isSelected = argb == selected
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(if (isSelected) 3.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f), CircleShape)
                    .clickable { onPick(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    val luminance = (Color(argb).red * 0.299f + Color(argb).green * 0.587f + Color(argb).blue * 0.114f)
                    Icon(Icons.Default.Check, null, tint = if (luminance > 0.6f) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                }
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
