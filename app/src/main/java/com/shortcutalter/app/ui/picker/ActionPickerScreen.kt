package com.shortcutalter.app.ui.picker

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.model.ActionDefinition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPickerScreen(
    registry: ActionRegistry,
    onPick: (ActionDefinition) -> Unit,
    onBack: () -> Unit,
) {
    val grouped = registry.catalog.groupBy { it.category }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Action") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            grouped.forEach { (category, actions) ->
                item {
                    Text(
                        category.title,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp),
                    )
                }
                items(actions) { action ->
                    ListItem(
                        headlineContent = { Text(action.title) },
                        supportingContent = { Text(action.description) },
                        modifier = Modifier.clickable { onPick(action) },
                    )
                }
            }
        }
    }
}
