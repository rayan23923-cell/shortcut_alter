package com.shortcutalter.app.ui.messages

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.shortcutalter.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledApp(val label: String, val packageName: String, val icon: ImageBitmap?)

/** Well-known messaging/social apps' package names, sorted first in the list (then
 * alphabetically by label within each group) — this is exactly what a "run a shortcut when
 * WhatsApp/Telegram/Instagram notifies me" rule is almost always filtering on, so it
 * shouldn't be buried in a full, unsorted list of every app on the device. Matched by
 * package prefix rather than an exact set so a variant (WhatsApp Business, a regional
 * build) still sorts to the top. Not exhaustive — anything else is still just as pickable,
 * only further down the (searchable) list. */
private val SUGGESTED_PACKAGE_PREFIXES = listOf(
    "com.whatsapp", "org.telegram", "com.facebook.orca", "com.facebook.katana",
    "com.instagram.android", "com.snapchat.android", "com.viber.voip",
    "org.thoughtcrime.securesms", "com.twitter.android", "com.zhiliaoapp.musically",
    "com.discord", "com.tencent.mm", "com.linecorp.line", "com.google.android.apps.messaging",
    "com.samsung.android.messaging", "com.skype.raider", "com.microsoft.teams",
    "com.kakao.talk", "com.android.mms",
)

private fun isSuggested(packageName: String) = SUGGESTED_PACKAGE_PREFIXES.any { packageName.startsWith(it) }

/**
 * Lets the user pick several apps at once for a [com.shortcutalter.core.model.NotificationRule]
 * ("run this shortcut when WhatsApp *or* Telegram notifies me") instead of typing one exact
 * package name by hand — the free-text field this replaced required knowing (and spelling
 * correctly) an app's internal package id, which almost no one does from memory.
 *
 * Same installed-apps query [com.shortcutalter.app.ui.editor.AppPickerDialog] uses, but
 * multi-select (checkboxes, not tap-to-pick-and-close) and returning package names — what
 * [com.shortcutalter.core.model.NotificationRule.appPackages] actually matches notifications
 * against — rather than a display label.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppMultiPickerDialog(initialSelection: Set<String>, onSet: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<InstalledApp>?>(initialValue = null) {
        value = withContext(Dispatchers.Default) {
            val packageManager = context.packageManager
            val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(launchable, 0)
                .distinctBy { it.activityInfo.packageName }
                .map { info ->
                    val label = info.loadLabel(packageManager).toString()
                    val icon = runCatching { info.loadIcon(packageManager).toBitmap().asImageBitmap() }.getOrNull()
                    InstalledApp(label, info.activityInfo.packageName, icon)
                }
                .sortedWith(compareBy({ !isSuggested(it.packageName) }, { it.label.lowercase() }))
        }
    }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelection) }
    val filtered = remember(query, apps) {
        val loaded = apps ?: return@remember null
        if (query.isBlank()) loaded else loaded.filter { it.label.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_multi_picker_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.app_picker_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selected.isNotEmpty()) {
                    Text(
                        stringResource(R.string.app_multi_picker_selected_count, selected.size),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                }
                if (filtered == null) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (filtered.isEmpty()) {
                    Text(
                        stringResource(R.string.app_picker_no_matches),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        val (suggested, others) = filtered.partition { isSuggested(it.packageName) }
                        if (query.isBlank() && suggested.isNotEmpty()) {
                            item { SectionHeader(stringResource(R.string.app_multi_picker_suggested)) }
                            items(suggested, key = { it.packageName }) { app ->
                                AppRow(app, app.packageName in selected) { checked ->
                                    selected = if (checked) selected + app.packageName else selected - app.packageName
                                }
                            }
                            if (others.isNotEmpty()) item { SectionHeader(stringResource(R.string.app_multi_picker_all_apps)) }
                            items(others, key = { it.packageName }) { app ->
                                AppRow(app, app.packageName in selected) { checked ->
                                    selected = if (checked) selected + app.packageName else selected - app.packageName
                                }
                            }
                        } else {
                            items(filtered, key = { it.packageName }) { app ->
                                AppRow(app, app.packageName in selected) { checked ->
                                    selected = if (checked) selected + app.packageName else selected - app.packageName
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSet(selected) }) { Text(stringResource(R.string.common_set)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 4.dp),
    )
}

@Composable
private fun AppRow(app: InstalledApp, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(app.label) },
        leadingContent = {
            if (app.icon != null) Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(32.dp))
        },
        trailingContent = { Checkbox(checked = checked, onCheckedChange = onCheckedChange) },
        modifier = Modifier.clickable { onCheckedChange(!checked) },
    )
}
