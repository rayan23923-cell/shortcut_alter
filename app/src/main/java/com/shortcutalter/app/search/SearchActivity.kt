package com.shortcutalter.app.search

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.nlu.ContextualSearchCommand
import com.shortcutalter.app.trigger.QuickRunReceiver
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.widget.RunShortcutActivity
import com.shortcutalter.app.widget.VoiceRunActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ScaledIcons

/**
 * One box for everything, opened from the search-bar widget: installed apps, your Wamid
 * shortcuts, contextual commands ("يوتيوب الصيصان"), any Wamid voice command, and the web.
 * Empty query shows the apps you open most from here.
 */
class SearchActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) { SearchScreen(onDone = { finish() }) }
        }
    }
}

private data class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap?)

@Composable
private fun SearchScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as ShortcutAlterApp).container
    val shortcuts by container.repository.shortcuts.collectAsStateWithLifecycle()
    val apps by produceState<List<AppEntry>>(initialValue = emptyList()) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != context.packageName }
                .map { info ->
                    AppEntry(
                        info.loadLabel(pm).toString(),
                        info.activityInfo.packageName,
                        runCatching { info.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
                    )
                }
                .sortedBy { it.label.lowercase() }
        }
    }
    val recents = remember { SearchHistory.recentApps(context) }
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun launchApp(pkg: String) {
        SearchHistory.noteApp(context, pkg)
        context.packageManager.getLaunchIntentForPackage(pkg)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        onDone()
    }
    fun web(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        onDone()
    }
    fun runCommand(text: String) {
        context.sendBroadcast(Intent(context, QuickRunReceiver::class.java).putExtra(QuickRunReceiver.EXTRA_QUERY, text))
        onDone()
    }

    val q = query.trim()
    val matchedApps = if (q.isEmpty()) {
        recents.mapNotNull { pkg -> apps.find { it.pkg == pkg } }.ifEmpty { apps.take(8) }
    } else {
        apps.filter { it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true) }
            .sortedBy { if (it.label.startsWith(q, ignoreCase = true)) 0 else 1 }
    }.take(8)
    val matchedShortcuts = if (q.isEmpty()) emptyList() else shortcuts.filter { it.name.contains(q, ignoreCase = true) }.take(6)
    val contextual = if (q.isEmpty()) null else ContextualSearchCommand.parse(q)

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    IconButton(onClick = {
                        context.startActivity(Intent(context, VoiceRunActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        onDone()
                    }) { Icon(Icons.Filled.Mic, stringResource(R.string.search_voice)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    when {
                        q.isEmpty() -> Unit
                        matchedApps.size == 1 -> launchApp(matchedApps.first().pkg)
                        contextual != null -> { ContextualSearchCommand.launch(context, contextual); onDone() }
                        else -> web(SEARCH_URL + Uri.encode(q))
                    }
                }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        Spacer(Modifier.height(14.dp))
        if (matchedApps.isNotEmpty()) {
            Text(stringResource(if (q.isEmpty()) R.string.search_recent_apps else R.string.search_apps), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.height(if (matchedApps.size > 4) 200.dp else 100.dp), userScrollEnabled = false) {
                items(matchedApps, key = { it.pkg }) { app ->
                    Column(
                        Modifier.clickable { launchApp(app.pkg) }.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (app.icon != null) ScaledIcons { Image(app.icon, null, Modifier.size(48.dp)) }
                        Spacer(Modifier.height(4.dp))
                        Text(app.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (q.isNotEmpty()) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (contextual != null) {
                    item {
                        ResultRow(Icons.Filled.PlayCircle, stringResource(R.string.search_contextual, q)) {
                            ContextualSearchCommand.launch(context, contextual); onDone()
                        }
                    }
                }
                items(matchedShortcuts, key = { it.id }) { s ->
                    ResultRow(Icons.Filled.Bolt, s.name) {
                        context.startActivity(
                            Intent(context, RunShortcutActivity::class.java)
                                .putExtra(RunShortcutActivity.EXTRA_SHORTCUT_ID, s.id)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        onDone()
                    }
                }
                item { ResultRow(Icons.Filled.Bolt, stringResource(R.string.search_run_command, q)) { runCommand(q) } }
                item { ResultRow(Icons.Filled.Public, stringResource(R.string.search_web, q)) { web(SEARCH_URL + Uri.encode(q)) } }
                item { ResultRow(Icons.Filled.PlayCircle, stringResource(R.string.search_youtube, q)) { web(YOUTUBE_URL + Uri.encode(q)) } }
            }
        }
    }
}

@Composable
private fun ResultRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(text, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val SEARCH_URL = "https://www.google.com/search?q="
private const val YOUTUBE_URL = "https://www.youtube.com/results?search_query="

/** The last few apps opened from search, newest first (local prefs only). */
object SearchHistory {
    private const val KEY = "recent_apps"
    private fun prefs(context: android.content.Context) = context.getSharedPreferences("search_history", android.content.Context.MODE_PRIVATE)

    fun recentApps(context: android.content.Context): List<String> =
        prefs(context).getString(KEY, "").orEmpty().split('|').filter { it.isNotBlank() }

    fun noteApp(context: android.content.Context, pkg: String) {
        val list = (listOf(pkg) + recentApps(context).filter { it != pkg }).take(8)
        prefs(context).edit().putString(KEY, list.joinToString("|")).apply()
    }
}
