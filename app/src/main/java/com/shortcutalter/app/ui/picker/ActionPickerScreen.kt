package com.shortcutalter.app.ui.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedDescription
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/** One color + Material icon per [ActionCategory] — every action in "Web" shows the same
 * blue globe badge, every action in "Math" the same green calculator badge, and so on. This
 * is the same idea as iOS Shortcuts' category-colored action icons: a shared style per
 * category is what scales to this catalog's ~90 actions, versus hand-picking a unique icon
 * for each one. Used for both the category filter chips and each [ActionRow]'s leading badge. */
private data class CategoryStyle(val icon: ImageVector, val color: Color)

private val CATEGORY_STYLES: Map<ActionCategory, CategoryStyle> = mapOf(
    ActionCategory.SCRIPTING to CategoryStyle(Icons.Default.Code, Color(0xFF8E44AD)),
    ActionCategory.VARIABLES to CategoryStyle(Icons.Default.DataObject, Color(0xFF3F51B5)),
    ActionCategory.DATA to CategoryStyle(Icons.Default.Storage, Color(0xFF009688)),
    ActionCategory.TEXT to CategoryStyle(Icons.Default.TextFields, Color(0xFFFF9800)),
    ActionCategory.MATH to CategoryStyle(Icons.Default.Calculate, Color(0xFF4CAF50)),
    ActionCategory.INTERACTION to CategoryStyle(Icons.Default.TouchApp, Color(0xFFE91E63)),
    ActionCategory.WEB to CategoryStyle(Icons.Default.Public, Color(0xFF2196F3)),
    ActionCategory.APPS to CategoryStyle(Icons.Default.Apps, Color(0xFFF44336)),
    ActionCategory.DEVICE to CategoryStyle(Icons.Default.PhoneAndroid, Color(0xFF607D8B)),
    ActionCategory.COMMUNICATION to CategoryStyle(Icons.Default.Chat, Color(0xFF00BCD4)),
)

private fun ActionCategory.style(): CategoryStyle = CATEGORY_STYLES.getValue(this)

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
        icon = { it?.style()?.icon },
        onSelect = onSelect,
    )
}

@Composable
private fun <T> LazyRowChips(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    icon: (T) -> ImageVector? = { null },
    onSelect: (T) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items) { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item)) },
                leadingIcon = icon(item)?.let { ic -> { Icon(ic, contentDescription = null, modifier = Modifier.size(18.dp)) } },
            )
        }
    }
}

@Composable
private fun ActionRow(action: ActionDefinition, onClick: () -> Unit) {
    val context = LocalContext.current
    val style = action.category.style()
    ListItem(
        leadingContent = {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(style.color),
                contentAlignment = Alignment.Center,
            ) {
                Icon(style.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        },
        headlineContent = { Text(action.localizedTitle(context)) },
        supportingContent = { Text(action.localizedDescription(context)) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
