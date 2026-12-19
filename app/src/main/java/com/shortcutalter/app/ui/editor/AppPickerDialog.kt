package com.shortcutalter.app.ui.editor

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

/**
 * Searches installed launchable apps and lets the user pick one by name, instead of typing
 * it (or its exact package name) by hand — feeds `apps.open_app`'s "App name or package"
 * param the same label [com.shortcutalter.app.platform.actions.AppLaunchActions] itself
 * resolves back to a launch intent at runtime, so picking here is guaranteed to match.
 *
 * Same `queryIntentActivities(ACTION_MAIN/CATEGORY_LAUNCHER)` query `AppLaunchActions` uses
 * (not `getInstalledApplications`) — the one Android 11+'s package-visibility model already
 * has a `<queries>` declaration for, so no extra manifest change or broad permission needed.
 *
 * Querying every launchable activity *and* decoding each one's icon to a bitmap is slow
 * enough on a device with a couple hundred installed apps (common on OEM skins) that doing
 * it synchronously inside `remember` froze the dialog on an empty body for several seconds
 * with no feedback — indistinguishable, from the user's side, from the picker not working at
 * all. Loading it in [produceState] off the main thread and showing a spinner in the
 * meantime makes the wait visible instead of silent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerDialog(onPick: (String) -> Unit, onDismiss: () -> Unit, returnPackage: Boolean = false) {
    val context = LocalContext.current
    val apps by produceState<List<Triple<String, String, ImageBitmap?>>?>(initialValue = null) {
        value = withContext(Dispatchers.Default) {
            val packageManager = context.packageManager
            val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(launchable, 0)
                .distinctBy { it.activityInfo.packageName }
                .map { info ->
                    val label = info.loadLabel(packageManager).toString()
                    val icon = runCatching { info.loadIcon(packageManager).toBitmap().asImageBitmap() }.getOrNull()
                    Triple(label, info.activityInfo.packageName, icon)
                }
                .sortedBy { it.first.lowercase() }
        }
    }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, apps) {
        val loaded = apps ?: return@remember null
        if (query.isBlank()) loaded else loaded.filter { it.first.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_picker_title)) },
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
                        items(filtered, key = { it.second }) { (label, pkg, icon) ->
                            ListItem(
                                headlineContent = { Text(label) },
                                leadingContent = {
                                    if (icon != null) {
                                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(32.dp))
                                    }
                                },
                                modifier = Modifier.clickable { onPick(if (returnPackage) pkg else label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
