package com.shortcutalter.app.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shortcutalter.app.R

/**
 * UI Redesign Phase ب (docs/UI_REDESIGN_PLAN.md) — the third bottom-nav tab, a hub for
 * screens that don't need their own permanent tab: Widgets, Messages, Settings. Import/
 * Backup/Restore stay on the Shortcuts tab's own app bar for now (their result dialogs live
 * in LibraryViewModel/LibraryScreen — moving the trigger here without moving those dialogs
 * too would show nothing if the action finishes while this tab is the one on screen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    onOpenWidgets: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.more_title)) }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.lib_widgets)) },
                leadingContent = { Icon(Icons.Default.Widgets, null) },
                modifier = Modifier.clickable(onClick = onOpenWidgets),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.lib_messages)) },
                supportingContent = { Text(stringResource(R.string.more_messages_desc)) },
                leadingContent = { Icon(Icons.Default.Notifications, null) },
                modifier = Modifier.clickable(onClick = onOpenMessages),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.common_settings)) },
                leadingContent = { Icon(Icons.Default.Settings, null) },
                modifier = Modifier.clickable(onClick = onOpenSettings),
            )
        }
    }
}
