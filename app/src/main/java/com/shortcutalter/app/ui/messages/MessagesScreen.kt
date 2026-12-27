package com.shortcutalter.app.ui.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.clickable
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
import com.shortcutalter.app.ui.theme.Icon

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

@Composable
private fun ruleDescription(rule: NotificationRule): String {
    val appPackage = rule.appPackage
    val keyword = rule.keyword
    val parts = buildList {
        if (!appPackage.isNullOrBlank()) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val name = remember(appPackage) {
                runCatching {
                    val pm = context.packageManager
                    pm.getApplicationLabel(pm.getApplicationInfo(appPackage, 0)).toString()
                }.getOrDefault(appPackage)
            }
            add(stringResource(R.string.messages_rule_app, name))
        }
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
                // Pick the app from a list (icon + name) instead of typing its package name.
                var pickingApp by remember { mutableStateOf(false) }
                val context = androidx.compose.ui.platform.LocalContext.current
                val appName = remember(appPackage) {
                    if (appPackage.isBlank()) "" else runCatching {
                        val pm = context.packageManager
                        pm.getApplicationLabel(pm.getApplicationInfo(appPackage, 0)).toString()
                    }.getOrDefault(appPackage)
                }
                Box {
                    OutlinedTextField(
                        value = appName.ifBlank { stringResource(R.string.app_picker_any) },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.messages_app_label)) },
                        trailingIcon = {
                            if (appPackage.isNotBlank()) {
                                IconButton(onClick = { appPackage = "" }) { Icon(Icons.Default.Close, stringResource(R.string.common_remove)) }
                            } else {
                                Icon(Icons.Default.Apps, null)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Transparent layer so a tap anywhere on the field opens the list.
                    Box(
                        Modifier.matchParentSize().padding(end = 48.dp)
                            .clickable { pickingApp = true },
                    )
                }
                if (pickingApp) {
                    com.shortcutalter.app.ui.editor.AppPickerDialog(
                        onPick = { appPackage = it; pickingApp = false },
                        onDismiss = { pickingApp = false },
                        returnPackage = true,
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
                if (appPackage.isBlank() && keyword.isBlank()) {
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
                onClick = { selectedShortcutId?.let { onSet(it, appPackage.ifBlank { null }, keyword.ifBlank { null }) } },
                enabled = selectedShortcutId != null,
            ) { Text(stringResource(R.string.common_set)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
