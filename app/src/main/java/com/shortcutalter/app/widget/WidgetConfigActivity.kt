package com.shortcutalter.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * Launched by the system (not by this app) when the user drags this app's widget onto
 * the home screen — required to be `android:exported="true"` for that reason, the one
 * deliberate exception to every other Activity here. Its only job is letting them pick
 * which shortcut this widget instance runs, then handing the widget id back with
 * RESULT_OK so the system finishes placing it (RESULT_CANCELED — the default we set
 * up front — aborts placement if the user backs out).
 */
class WidgetConfigActivity : ScaledActivity() {
    private var widgetId = INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID) ?: INVALID_APPWIDGET_ID
        if (widgetId == INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val container = (application as ShortcutAlterApp).container
        setContent {
            ShortcutAlterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val shortcuts by container.repository.shortcuts.collectAsState()
                    PickShortcutForWidget(shortcuts) { shortcut ->
                        WidgetShortcutStore(this).assign(widgetId, shortcut.id)
                        ShortcutWidgetProvider.redraw(this, widgetId)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickShortcutForWidget(shortcuts: List<Shortcut>, onPick: (Shortcut) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.widget_config_pick_shortcut), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
        LazyColumn {
            items(shortcuts, key = { it.id }) { shortcut ->
                ListItem(
                    headlineContent = { Text(shortcut.name) },
                    leadingContent = { ShortcutGlyphBadge(shortcut) },
                    modifier = Modifier.clickable { onPick(shortcut) },
                )
            }
        }
    }
}
