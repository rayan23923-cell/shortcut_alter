package com.shortcutalter.app.themes

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.ScaledIcons

private class PickApp(val label: String, val pkg: String, val icon: ImageBitmap?)

/** Lets the user tick several apps (with their themed icons previewed) to add at once. */
@Composable
fun ThemedIconPicker(style: IconStyle, onAdd: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<PickApp>?>(initialValue = null, style) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != context.packageName }
                .map { info ->
                    val icon = runCatching { ThemeArt.themedIcon(info.loadIcon(pm), style, 96).asImageBitmap() }.getOrNull()
                    PickApp(info.loadLabel(pm).toString(), info.activityInfo.packageName, icon)
                }
                .sortedBy { it.label.lowercase() }
        }
    }
    val selected = remember { mutableStateListOf<String>() }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, apps) {
        val loaded = apps ?: return@remember null
        if (query.isBlank()) loaded else loaded.filter { it.label.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.themes_icons_pick_title)) },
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
                val list = filtered
                if (list == null) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val all = list.isNotEmpty() && list.all { it.pkg in selected }
                        TextButton(onClick = {
                            if (all) selected.removeAll(list.map { it.pkg }.toSet())
                            else list.forEach { if (it.pkg !in selected) selected.add(it.pkg) }
                        }) {
                            Text(stringResource(if (all) R.string.themes_icons_select_none else R.string.themes_icons_select_all))
                        }
                    }
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(list, key = { it.pkg }) { app ->
                            val checked = app.pkg in selected
                            val toggle = { if (checked) selected.remove(app.pkg) else selected.add(app.pkg); Unit }
                            ListItem(
                                headlineContent = { Text(app.label) },
                                leadingContent = {
                                    app.icon?.let { ScaledIcons { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(36.dp)) } }
                                },
                                trailingContent = { Checkbox(checked = checked, onCheckedChange = { toggle() }) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable(onClick = toggle),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = selected.isNotEmpty(), onClick = { onAdd(selected.toList()) }) {
                Text(stringResource(R.string.themes_icons_add_count, selected.size))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
