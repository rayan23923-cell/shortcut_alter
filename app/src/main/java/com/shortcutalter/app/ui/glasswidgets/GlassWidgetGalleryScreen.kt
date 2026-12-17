package com.shortcutalter.app.ui.glasswidgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import kotlinx.coroutines.launch

private data class GalleryEntry(
    /** null = the classic one-shortcut widget (ShortcutWidgetProvider). */
    val kind: GlassWidgetKind?,
    val name: Int,
    val description: Int,
    val previewHeight: Dp,
)

private val entries = listOf(
    GalleryEntry(GlassWidgetKind.CLOCK, R.string.glass_widget_clock_name, R.string.glass_widget_clock_desc, 150.dp),
    GalleryEntry(GlassWidgetKind.DOCK, R.string.glass_widget_dock_name, R.string.glass_widget_dock_desc, 110.dp),
    GalleryEntry(GlassWidgetKind.PROGRESS, R.string.glass_widget_progress_name, R.string.glass_widget_progress_desc, 230.dp),
    GalleryEntry(GlassWidgetKind.SYSTEM, R.string.glass_widget_system_name, R.string.glass_widget_system_desc, 190.dp),
    GalleryEntry(GlassWidgetKind.COUNTDOWN, R.string.glass_widget_countdown_name, R.string.glass_widget_countdown_desc, 170.dp),
    GalleryEntry(null, R.string.glass_widget_shortcut_name, R.string.glass_widget_shortcut_desc, 72.dp),
)

/**
 * The Widgets tab: every glass widget this app ships, previewed live with its default
 * look, with a one-tap "Add to home screen" (the launcher's own pin dialog). Per-widget
 * customization happens after placing — tap or long-press → Customize on the widget.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassWidgetGalleryScreen() {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as ShortcutAlterApp).container }
    val shortcuts by container.repository.shortcuts.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val previewConfig = GlassWidgetConfig(dockShortcutIds = shortcuts.take(GlassWidgetConfig.DOCK_SLOTS).map { it.id })
    val pinUnsupported = stringResource(R.string.glass_gallery_pin_unsupported)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.glass_gallery_title), fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.glass_gallery_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(entries, key = { it.name }) { entry ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        GlassWidgetPreview(
                            kind = entry.kind,
                            config = previewConfig,
                            shortcuts = shortcuts,
                            modifier = Modifier.fillMaxWidth().height(entry.previewHeight),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(entry.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(entry.description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val placed = remember(entry.kind) { entry.kind?.let { GlassWidgets.placedCount(context, it) } ?: 0 }
                            if (placed > 0) {
                                Text(
                                    stringResource(R.string.glass_gallery_placed, placed),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Button(onClick = {
                                val ok = entry.kind?.let { GlassWidgets.requestPin(context, it) }
                                    ?: GlassWidgets.requestPinShortcutWidget(context)
                                if (!ok) scope.launch { snackbar.showSnackbar(pinUnsupported) }
                            }) {
                                Icon(Icons.Default.Add, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.glass_gallery_add))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
