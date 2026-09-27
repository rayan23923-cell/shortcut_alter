package com.shortcutalter.app.ui.messages

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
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
                title = { Text(stringResource(R.string.messages_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addingRule = true }) { Icon(Icons.Default.Add, stringResource(R.string.messages_add_rule)) }
        },
    ) { padding ->
        if (rules.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(
                    stringResource(R.string.messages_empty),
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
                        headlineContent = { Text(shortcut?.name ?: stringResource(R.string.messages_deleted_shortcut)) },
                        supportingContent = { Text(ruleDescription(rule)) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { editingRule = rule }) { Icon(Icons.Default.Edit, stringResource(R.string.common_edit)) }
                                IconButton(onClick = { viewModel.deleteRule(rule.id) }) { Icon(Icons.Default.Delete, stringResource(R.string.common_remove)) }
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
            onSet = { shortcutId, appPackages, keyword ->
                viewModel.addRule(shortcutId, appPackages, keyword)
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
            existingAppPackages = rule.effectiveAppPackages,
            existingKeyword = rule.keyword,
            onOpenSettings = viewModel::openNotificationAccessSettings,
            onSet = { shortcutId, appPackages, keyword ->
                viewModel.updateRule(rule, shortcutId, appPackages, keyword)
                editingRule = null
            },
            onDismiss = { editingRule = null },
        )
    }
}

@Composable
private fun ruleDescription(rule: NotificationRule): String {
    val appPackages = rule.effectiveAppPackages
    val keyword = rule.keyword
    val parts = buildList {
        if (appPackages.isNotEmpty()) add(stringResource(R.string.messages_rule_app, appPackages.joinToString(", ")))
        if (!keyword.isNullOrBlank()) add(stringResource(R.string.messages_rule_contains, keyword))
    }
    return if (parts.isEmpty()) stringResource(R.string.messages_rule_every_notification) else parts.joinToString(", ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationRuleDialog(
    shortcuts: List<Shortcut>,
    accessEnabled: Boolean,
    existingShortcutId: String? = null,
    existingAppPackages: List<String> = emptyList(),
    existingKeyword: String? = null,
    onOpenSettings: () -> Unit,
    onSet: (shortcutId: String, appPackages: List<String>, keyword: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedShortcutId by remember { mutableStateOf(existingShortcutId ?: shortcuts.firstOrNull()?.id) }
    var shortcutMenuExpanded by remember { mutableStateOf(false) }
    var appPackages by remember { mutableStateOf(existingAppPackages) }
    var showAppPicker by remember { mutableStateOf(false) }
    var keyword by remember { mutableStateOf(existingKeyword.orEmpty()) }
    // Resolved once per selection change, not once per recomposition — each lookup is a
    // PackageManager IPC call, and re-running that on every keystroke elsewhere in this
    // dialog (e.g. typing the keyword) would be wasted work for a value that hasn't changed.
    val appsSummary = remember(appPackages) {
        appPackages.takeIf { it.isNotEmpty() }?.joinToString(", ") { pkg ->
            runCatching {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existingShortcutId == null) R.string.messages_dialog_title_add else R.string.messages_dialog_title_edit)) },
        text = {
            Column {
                Text(stringResource(R.string.messages_dialog_desc))
                if (!accessEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.messages_access_not_granted),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_open_settings)) }
                }
                Spacer(Modifier.height(12.dp))
                if (shortcuts.isEmpty()) {
                    Text(stringResource(R.string.messages_create_shortcut_first), style = MaterialTheme.typography.bodySmall)
                } else {
                    ExposedDropdownMenuBox(
                        expanded = shortcutMenuExpanded,
                        onExpandedChange = { shortcutMenuExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = shortcuts.find { it.id == selectedShortcutId }?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.messages_shortcut_label)) },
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAppPicker = true }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        stringResource(R.string.messages_apps_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        appsSummary ?: stringResource(R.string.messages_apps_none_selected),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text(stringResource(R.string.messages_contains_text_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (appPackages.isEmpty() && keyword.isBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.messages_no_filter_warning),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedShortcutId?.let { onSet(it, appPackages, keyword.ifBlank { null }) } },
                enabled = selectedShortcutId != null,
            ) { Text(stringResource(R.string.common_set)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )

    if (showAppPicker) {
        AppMultiPickerDialog(
            initialSelection = appPackages.toSet(),
            onSet = { appPackages = it.toList(); showAppPicker = false },
            onDismiss = { showAppPicker = false },
        )
    }
}
