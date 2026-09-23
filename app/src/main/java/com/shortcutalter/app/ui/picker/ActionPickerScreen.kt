package com.shortcutalter.app.ui.picker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.model.ActionDefinition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPickerScreen(
    registry: ActionRegistry,
    recentTypes: List<String>,
    onPick: (ActionDefinition) -> Unit,
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val recent = remember(recentTypes) { recentTypes.mapNotNull { registry.definition(it) } }
    val results = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) null else registry.catalog.filter { it.title.contains(q, true) || it.description.contains(q, true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Action") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search actions") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp),
            )

            val searching = results != null
            LazyColumn(Modifier.fillMaxSize()) {
                if (searching) {
                    val matches = results.orEmpty()
                    if (matches.isEmpty()) {
                        item { Text("No actions match \"$query\"", modifier = Modifier.padding(16.dp)) }
                    } else {
                        items(matches) { action -> ActionRow(action) { onPick(action) } }
                    }
                } else {
                    if (recent.isNotEmpty()) {
                        item {
                            Text(
                                "Recent",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp),
                            )
                        }
                        items(recent) { action -> ActionRow(action) { onPick(action) } }
                    }
                    registry.catalog.groupBy { it.category }.forEach { (category, actions) ->
                        item {
                            Text(
                                category.title,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp),
                            )
                        }
                        items(actions) { action -> ActionRow(action) { onPick(action) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(action: ActionDefinition, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(action.title) },
        supportingContent = { Text(action.description) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
