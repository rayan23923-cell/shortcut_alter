package com.shortcutalter.app.ui.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.core.model.NotificationRule
import com.shortcutalter.core.model.Shortcut

/**
 * Every "when a notification arrives matching this, run that shortcut" rule in one flat,
 * manageable list — see [MessagesViewModel]'s doc comment for why this replaced the old
 * one-slot-per-shortcut dialog. Each row shows the target shortcut plus whichever filters
 * are set (app package, keyword), and can be edited or removed directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(viewModel: MessagesViewModel, onBack: () -> Unit) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    var editingRule by remember { mutableStateOf<NotificationRule?>(null) }
    var addingRule by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Messages") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addingRule = true }) { Icon(Icons.Default.Add, "Add rule") }
        },
    ) { padding ->
        if (rules.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(
                    "Tap + to run a shortcut whenever a matching notification arrives\n" +
                        "(WhatsApp, SMS, Instagram — any app) — even while the screen is locked.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(rules, key = { it.id }) { rule ->
                    val shortcut = shortcuts.find { it.id == rule.shortcutId }
                    ListItem(
                        headlineContent = { Text(shortcut?.name ?: "(deleted shortcut)") },
                        supportingContent = { Text(ruleDescription(rule)) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { editingRule = rule }) { Icon(Icons.Default.Edit, "Edit") }
                                IconButton(onClick = { viewModel.deleteRule(rule.id) }) { Icon(Icons.Default.Delete, "Remove") }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (addingRule) {
        NotificationRuleDialog(
            shortcuts = shortcuts,
            accessEnabled = viewModel.notificationAccessEnabled(),
            onOpenSettings = viewModel::openNotificationAccessSettings,
            onSet = { shortcutId, appPackage, keyword ->
                viewModel.addRule(shortcutId, appPackage, keyword)
                addingRule = false
            },
            onDismiss = { addingRule = false },
        )
    }

    editingRule?.let { rule ->
        NotificationRuleDialog(
            shortcuts = shortcuts,
            accessEnabled = viewModel.notificationAccessEnabled(),
            existingShortcutId = rule.shortcutId,
            existingAppPackage = rule.appPackage,
            existingKeyword = rule.keyword,
            onOpenSettings = viewModel::openNotificationAccessSettings,
            onSet = { shortcutId, appPackage, keyword ->
                viewModel.updateRule(rule, shortcutId, appPackage, keyword)
                editingRule = null
            },
            onDismiss = { editingRule = null },
        )
    }
}

private fun ruleDescription(rule: NotificationRule): String {
    val parts = buildList {
        if (!rule.appPackage.isNullOrBlank()) add("app: ${rule.appPackage}")
        if (!rule.keyword.isNullOrBlank()) add("contains: \"${rule.keyword}\"")
    }
    return if (parts.isEmpty()) "Every notification" else parts.joinToString(", ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationRuleDialog(
    shortcuts: List<Shortcut>,
    accessEnabled: Boolean,
    existingShortcutId: String? = null,
    existingAppPackage: String? = null,
    existingKeyword: String? = null,
    onOpenSettings: () -> Unit,
    onSet: (shortcutId: String, appPackage: String?, keyword: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedShortcutId by remember { mutableStateOf(existingShortcutId ?: shortcuts.firstOrNull()?.id) }
    var shortcutMenuExpanded by remember { mutableStateOf(false) }
    var appPackage by remember { mutableStateOf(existingAppPackage.orEmpty()) }
    var keyword by remember { mutableStateOf(existingKeyword.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingShortcutId == null) "Run a shortcut on notification" else "Edit rule") },
        text = {
            Column {
                Text(
                    "Runs automatically when a matching notification arrives — even while the " +
                        "screen is locked. Needs \"Notification access\", a special permission " +
                        "granted from Settings, not a runtime dialog.",
                )
                if (!accessEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Notification access isn't granted yet.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onOpenSettings) { Text("Open Settings") }
                }
                Spacer(Modifier.height(12.dp))
                if (shortcuts.isEmpty()) {
                    Text("Create a shortcut first.", style = MaterialTheme.typography.bodySmall)
                } else {
                    ExposedDropdownMenuBox(
                        expanded = shortcutMenuExpanded,
                        onExpandedChange = { shortcutMenuExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = shortcuts.find { it.id == selectedShortcutId }?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Shortcut") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = shortcutMenuExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                        )
                        ExposedDropdownMenu(expanded = shortcutMenuExpanded, onDismissRequest = { shortcutMenuExpanded = false }) {
                            shortcuts.forEach { shortcut ->
                                DropdownMenuItem(
                                    text = { Text(shortcut.name) },
                                    onClick = { selectedShortcutId = shortcut.id; shortcutMenuExpanded = false },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appPackage,
                    onValueChange = { appPackage = it },
                    label = { Text("App package (optional, e.g. com.whatsapp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Contains text (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (appPackage.isBlank() && keyword.isBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "With no filter, this fires on every notification on the device.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedShortcutId?.let { onSet(it, appPackage.ifBlank { null }, keyword.ifBlank { null }) } },
                enabled = selectedShortcutId != null,
            ) { Text("Set") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
