package com.shortcutalter.app.ui.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.host.HostedWidget
import com.shortcutalter.app.widget.host.HostedWidgetStore
import com.shortcutalter.app.widget.host.WidgetHostController
import kotlinx.coroutines.launch
import com.shortcutalter.app.ui.theme.Icon

/**
 * The iOS-Shortcuts-style "browse by app" picker, but for hosting other apps' home-screen
 * widgets inside this app (see [WidgetHostController]'s doc comment for why this is the
 * one Android mechanism that doesn't need the default-launcher role): apps are the outer,
 * collapsible list — same shape as iOS Shortcuts' own per-app action gallery — and each
 * app expands to the widgets it publishes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetsScreen(
    controller: WidgetHostController,
    store: HostedWidgetStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val hosted by store.widgets.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // A static snapshot, not a Flow: AppWidgetManager.installedProviders only needs to be
    // fresh for as long as this picker is open.
    val providers = remember { controller.installedProviders() }
    fun appLabel(packageName: String) = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)
    val grouped = remember(providers) {
        providers.groupBy { it.provider.packageName }.toSortedMap(compareBy { appLabel(it) })
    }
    var expandedPackage by remember { mutableStateOf<String?>(null) }
    var addError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.widgets_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (hosted.isNotEmpty()) {
                item {
                    Text(stringResource(R.string.widgets_my_widgets), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp))
                }
                items(hosted, key = { it.appWidgetId }) { widget ->
                    HostedWidgetRow(
                        controller = controller,
                        widget = widget,
                        onRemove = {
                            controller.removeWidget(widget.appWidgetId)
                            store.remove(widget.appWidgetId)
                        },
                    )
                }
            }

            item {
                Text(stringResource(R.string.widgets_add_a_widget), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp))
            }

            grouped.forEach { (packageName, appProviders) ->
                val expanded = expandedPackage == packageName
                item(key = "app_$packageName") {
                    val countLabel = if (appProviders.size == 1) {
                        stringResource(R.string.widgets_count_one)
                    } else {
                        stringResource(R.string.widgets_count_other, appProviders.size)
                    }
                    ListItem(
                        headlineContent = { Text(appLabel(packageName)) },
                        supportingContent = { Text(countLabel) },
                        trailingContent = { Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null) },
                        modifier = Modifier.clickable { expandedPackage = if (expanded) null else packageName },
                    )
                }
                if (expanded) {
                    items(appProviders, key = { "${packageName}_${it.provider.className}" }) { provider ->
                        val label = provider.loadLabel(packageManager).toString()
                        val addFailedMessage = stringResource(R.string.widgets_add_failed, label)
                        ListItem(
                            headlineContent = { Text(label) },
                            trailingContent = {
                                IconButton(onClick = {
                                    scope.launch {
                                        val appWidgetId = controller.addWidget(provider)
                                        if (appWidgetId != null) {
                                            store.add(HostedWidget(appWidgetId, packageName, label))
                                        } else {
                                            addError = addFailedMessage
                                        }
                                    }
                                }) { Icon(Icons.Default.Add, stringResource(R.string.widgets_add)) }
                            },
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
        }
    }

    addError?.let { message ->
        AlertDialog(
            onDismissRequest = { addError = null },
            title = { Text(stringResource(R.string.widgets_add_failed_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { addError = null }) { Text(stringResource(R.string.common_ok)) } },
        )
    }
}

@Composable
private fun HostedWidgetRow(controller: WidgetHostController, widget: HostedWidget, onRemove: () -> Unit) {
    val providerInfo = remember(widget.appWidgetId) { controller.providerInfo(widget.appWidgetId) }
    Column(Modifier.fillMaxWidth().padding(16.dp, 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(widget.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, stringResource(R.string.common_remove)) }
        }
        if (providerInfo != null) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                factory = { ctx -> controller.host.createView(ctx, widget.appWidgetId, providerInfo) },
            )
        } else {
            Text(stringResource(R.string.widgets_unavailable), style = MaterialTheme.typography.bodySmall)
        }
    }
}
