package com.shortcutalter.app.ui.editor

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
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
import com.shortcutalter.app.ui.theme.Icon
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
import com.shortcutalter.app.ui.theme.ScaledIcons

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
                    val icon = runCatching { info.loadIcon(packageManager).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                    Triple(label, info.activityInfo.packageName, icon)
                }
                .sortedBy { it.first.lowercase() }
        }
    }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, apps) {
        val loaded = apps ?: return@remember null
        val q = query.trim()
        if (q.isBlank()) loaded else loaded.filter { it.first.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true) }
    }

    // A tall sheet with the apps as an icon grid, the way a home screen shows them: easier
    // to find by sight than a list of names, and search narrows it as you type.
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.app_picker_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            com.shortcutalter.app.ui.picker.GlassSearchField(query, stringResource(R.string.app_picker_search_placeholder)) { query = it }
            Spacer(Modifier.height(12.dp))
            when {
                filtered == null -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                filtered.isEmpty() -> Text(
                    stringResource(R.string.app_picker_no_matches),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
                else -> androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered.size, key = { filtered[it].second }) { i ->
                        val (label, pkg, icon) = filtered[i]
                        Column(
                            Modifier
                                .clip(com.shortcutalter.app.ui.theme.SmoothCornerShape(16.dp))
                                .clickable { onPick(if (returnPackage) pkg else label) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (icon != null) {
                                ScaledIcons { Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(48.dp)) }
                            } else {
                                Box(Modifier.size(48.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
