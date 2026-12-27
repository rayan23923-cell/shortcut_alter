package com.shortcutalter.app.ui.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.nlu.IraqiIntent
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Phase 16 of docs/SMART_AI_PLAN.md — a browsable "what can I say" list over the whole
 * Iraqi voice-command catalog (`IraqiIntentMatcher.intents`, the same ~96-intent asset
 * [com.shortcutalter.app.nlu.IraqiIntentCommand] matches against), so a user can check
 * whether a phrasing they expect (e.g. every way to say "raise the volume") is actually
 * recognized instead of guessing from trial and error. Read-only — this screen doesn't add
 * or edit patterns itself, it just surfaces the bundled asset's own content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCommandsCatalogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var intents by remember { mutableStateOf<List<IraqiIntent>>(emptyList()) }
    LaunchedEffect(Unit) {
        intents = withContext(Dispatchers.IO) { IraqiIntentMatcher.load(context).intents }
    }

    var query by remember { mutableStateOf("") }
    val filtered = remember(intents, query) {
        val q = query.trim()
        if (q.isBlank()) {
            intents
        } else {
            intents.filter { intent ->
                intent.nameAr.contains(q, ignoreCase = true) ||
                    intent.id.contains(q, ignoreCase = true) ||
                    intent.patterns.any { it.contains(q) }
            }
        }.sortedBy { it.nameAr.ifBlank { it.id } }
    }

    var expandedIntentId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.voice_catalog_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.voice_catalog_search_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Text(
                stringResource(R.string.voice_catalog_count, filtered.size, intents.size),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(filtered, key = { it.id }) { intent ->
                    val expanded = expandedIntentId == intent.id
                    ListItem(
                        headlineContent = { Text(intent.nameAr.ifBlank { intent.id }) },
                        supportingContent = {
                            Text(
                                stringResource(R.string.voice_catalog_pattern_count, intent.id, intent.patterns.size),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        trailingContent = { Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null) },
                        modifier = Modifier.clickable { expandedIntentId = if (expanded) null else intent.id },
                    )
                    if (expanded) {
                        Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 16.dp, bottom = 12.dp)) {
                            intent.patterns.forEach { pattern ->
                                Text("• $pattern", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
