package com.shortcutalter.app.ui.picker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedDescription
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPickerScreen(
    registry: ActionRegistry,
    recentTypes: List<String>,
    onPick: (ActionDefinition) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    // Only categories with at least one registered action get a tab, same idea as iOS
    // Shortcuts' app/category filter row in its own "Add Action" search sheet.
    val categories = remember(registry) { registry.catalog.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }
    val recent = remember(recentTypes) { recentTypes.mapNotNull { registry.definition(it) } }

    val searching = query.isNotBlank()
    val byCategory = remember(selectedCategory, registry) {
        selectedCategory?.let { cat -> registry.catalog.filter { it.category == cat } } ?: registry.catalog
    }
    val results = remember(query, byCategory, context) {
        val q = query.trim()
        if (q.isEmpty()) null else byCategory.filter {
            it.localizedTitle(context).contains(q, true) || it.localizedDescription(context).contains(q, true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.picker_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.picker_search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp),
            )

            CategoryTabs(
                categories = categories,
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
            )

            LazyColumn(Modifier.fillMaxSize()) {
                if (searching) {
                    val matches = results.orEmpty()
                    if (matches.isEmpty()) {
                        item { Text(stringResource(R.string.picker_no_matches, query), modifier = Modifier.padding(16.dp)) }
                    } else {
                        items(matches) { action -> ActionRow(action) { onPick(action) } }
                    }
                } else if (selectedCategory != null) {
                    items(byCategory) { action -> ActionRow(action) { onPick(action) } }
                } else {
                    if (recent.isNotEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.picker_recent),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp),
                            )
                        }
                        items(recent) { action -> ActionRow(action) { onPick(action) } }
                    }
                    registry.catalog.groupBy { it.category }.forEach { (category, actions) ->
                        item {
                            Text(
                                category.localizedTitle(context),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp),
                            )
                        }
                        items(actions) { action -> ActionRow(action) { onPick(action) } }
                    }
                    // UI Redesign Phase ح (docs/UI_REDESIGN_PLAN.md): the mockup's tip footer,
                    // shown only on the default browse view (not while searching/filtering).
                    item { TipFooter() }
                }
            }
        }
    }
}

@Composable
private fun TipFooter() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Lightbulb, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.picker_tip_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A horizontally scrollable row of category filter chips, same shape as iOS Shortcuts'
 * "Web / Documents / Share / …" pills above its action list — "All" clears the filter. */
@Composable
private fun CategoryTabs(
    categories: List<ActionCategory>,
    selected: ActionCategory?,
    onSelect: (ActionCategory?) -> Unit,
) {
    val context = LocalContext.current
    val allLabel = stringResource(R.string.picker_category_all)
    LazyRowChips(
        items = listOf(null) + categories,
        selected = selected,
        label = { it?.localizedTitle(context) ?: allLabel },
        onSelect = onSelect,
    )
}

@Composable
private fun <T> LazyRowChips(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items) { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item)) },
            )
        }
    }
}

@Composable
private fun ActionRow(action: ActionDefinition, onClick: () -> Unit) {
    val context = LocalContext.current
    ListItem(
        headlineContent = { Text(action.localizedTitle(context)) },
        supportingContent = { Text(action.localizedDescription(context)) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
