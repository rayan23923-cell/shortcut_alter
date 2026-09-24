package com.shortcutalter.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            ListItem(
                headlineContent = { Text("Floating shortcut button") },
                supportingContent = {
                    Text(
                        "A draggable bubble you can put anywhere on screen, in any app — like " +
                            "iPhone's AssistiveTouch — to type or say a shortcut's name.",
                    )
                },
                trailingContent = {
                    Switch(checked = viewModel.floatingButtonEnabled, onCheckedChange = viewModel::setFloatingButtonEnabled)
                },
            )
            ListItem(
                headlineContent = { Text("Screenshot access") },
                supportingContent = {
                    Column {
                        Text("Lets the \"Take Screenshot\" action capture the screen.")
                        if (!viewModel.screenshotAccessEnabled()) {
                            Text(
                                "Not turned on yet.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                trailingContent = {
                    TextButton(onClick = viewModel::openAccessibilitySettings) { Text("Open Settings") }
                },
            )
        }
    }

    viewModel.overlayPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissOverlayPermissionError,
            title = { Text("Couldn't turn on the floating button") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissOverlayPermissionError) { Text("OK") } },
        )
    }
}
