package com.shortcutalter.app.ui.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedDescription
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.app.ui.automation.IconTile
import com.shortcutalter.app.ui.automation.SectionCaption
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/**
 * Picking a step works like picking an automation: a glass search field, one row of
 * category chips, then grouped glass cards where every action is an icon tile, a title,
 * one line of description and a small add mark — the same rows as the templates list
 * on the Automations screen.
 */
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
    val categories = remember(registry) { registry.catalog.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }
    val recent = remember(recentTypes) { recentTypes.mapNotNull { registry.definition(it) } }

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
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.picker_title), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item { GlassSearchField(query, stringResource(R.string.picker_search_placeholder)) { query = it } }
            item {
                LazyRow(
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        CategoryChip(stringResource(R.string.picker_category_all), null, Color.Unspecified, selectedCategory == null) { selectedCategory = null }
                    }
                    items(categories) { c ->
                        CategoryChip(c.localizedTitle(context), ActionStyle.icon(c), ActionStyle.tint(c), selectedCategory == c) {
                            selectedCategory = if (selectedCategory == c) null else c
                        }
                    }
                }
            }

            val matches = results
            when {
                matches != null && matches.isEmpty() -> item {
                    Text(
                        stringResource(R.string.picker_no_matches, query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 24.dp),
                    )
                }
                matches != null -> item { ActionGroup(matches, onPick) }
                selectedCategory != null -> item { ActionGroup(byCategory, onPick) }
                else -> {
                    if (recent.isNotEmpty()) {
                        item { SectionCaption(stringResource(R.string.picker_recent)) }
                        item { ActionGroup(recent, onPick) }
                        item { Spacer(Modifier.height(14.dp)) }
                    }
                    registry.catalog.groupBy { it.category }.forEach { (category, actions) ->
                        item { SectionCaption(category.localizedTitle(context)) }
                        item { ActionGroup(actions, onPick) }
                        item { Spacer(Modifier.height(14.dp)) }
                    }
                    item { TipFooter() }
                }
            }
        }
    }
}

/** A glass search field without the Material outline, as in the Store. */
@Composable
fun GlassSearchField(value: String, placeholder: String, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().glass(SmoothCornerShape(20.dp)),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, stringResource(R.string.common_clear)) }
        },
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** The automation editor's choice chip: quiet when off, accent-tinted and outlined when on. */
@Composable
fun CategoryChip(label: String, icon: ImageVector?, tint: Color, selected: Boolean, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val shape = SmoothCornerShape(12.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) glass.accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .border(if (selected) 1.2.dp else 0.6.dp, if (selected) glass.accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) glass.accent else tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun ActionGroup(actions: List<ActionDefinition>, onPick: (ActionDefinition) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 4.dp)) {
            actions.forEachIndexed { i, action ->
                ActionRow(action) { onPick(action) }
                if (i != actions.lastIndex) {
                    HorizontalDivider(Modifier.padding(start = 64.dp, end = 16.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(action: ActionDefinition, onClick: () -> Unit) {
    val context = LocalContext.current
    val glass = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().clip(SmoothCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(ActionStyle.icon(action.category), ActionStyle.tint(action.category), 34.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(action.localizedTitle(context), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                action.localizedDescription(context),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            Icons.Default.Add, null,
            tint = glass.accent,
            modifier = Modifier.size(28.dp).clip(SmoothCornerShape(9.dp)).background(glass.accent.copy(alpha = 0.14f)).padding(5.dp),
        )
    }
}

@Composable
private fun TipFooter() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Lightbulb, null, tint = LocalGlass.current.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.picker_tip_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
