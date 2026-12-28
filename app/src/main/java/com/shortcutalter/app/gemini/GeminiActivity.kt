package com.shortcutalter.app.gemini

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ai.AiRouter
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.ai.AiReviewBanner
import com.shortcutalter.app.ui.automation.InstalledApps
import com.shortcutalter.app.ui.glasswidgets.designName
import com.shortcutalter.app.ui.settings.SettingsGroup
import com.shortcutalter.app.ui.settings.SettingsRow
import com.shortcutalter.app.ui.settings.TileBlue
import com.shortcutalter.app.ui.settings.TileMauve
import com.shortcutalter.app.ui.settings.TileTeal
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings > Voice & assistant > Gemini. Two halves: the names Gemini can open
 * ([GeminiNames]), and designing with Gemini ([GeminiDesign]): with the user's own Gemini key
 * the request goes straight from here; without one, the lesson and the request are copied for
 * the Gemini app, and its answer comes back pasted or shared. A design is always reviewed here
 * before it is saved.
 */
class GeminiActivity : ScaledActivity() {
    private var design by mutableStateOf<DesignResult?>(null)
    private var request by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private val hasKey get() = container.aiSettingsStore.geminiApiKey.isNotBlank()
    private val container get() = (application as ShortcutAlterApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        GeminiNames.sync(this)
        if (savedInstanceState == null) {
            intent.getStringExtra(EXTRA_REPLY)?.let(::read)
            // Asked for by voice or in the command box: start on it straight away.
            intent.getStringExtra(EXTRA_REQUEST)?.let { request = it.take(500); if (request.isNotBlank()) make() }
        } else {
            request = savedInstanceState.getString(EXTRA_REQUEST).orEmpty()
        }
        val themeMode = container.themeStore.mode.value
        setContent { ShortcutAlterTheme(mode = themeMode) { Screen() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_REQUEST, request)
    }

    /** Designs [request] here: with Gemini when there is a key, else alone when it is simple. */
    private fun make() {
        if (busy) return
        busy = true
        lifecycleScope.launch {
            val asked = request.trim()
            val reply = if (hasKey) withContext(Dispatchers.IO) {
                runCatching { AiRouter.sendMessageVia(AiProvider.GEMINI, container.aiSettingsStore, lesson(), asked, maxTokens = 8192) }
            } else null
            val fromGemini = reply?.getOrNull()?.let { GeminiDesign.parse(it, container.actionRegistry::definition) }
            val result = fromGemini?.takeIf { !it.isEmpty } ?: withContext(Dispatchers.Default) {
                val matcher = runCatching { IraqiIntentMatcher.load(this@GeminiActivity) }.getOrNull()
                LocalDesign.build(asked, matcher, { container.actionRegistry.definition(it) != null })
            }
            busy = false
            if (result != null) design = result else {
                val why = reply?.exceptionOrNull()?.message ?: getString(if (hasKey) R.string.gemini_unusable else R.string.gemini_needs_gemini)
                Toast.makeText(this@GeminiActivity, why, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun read(reply: String) {
        val result = GeminiDesign.parse(reply, container.actionRegistry::definition)
        if (result.isEmpty) {
            val why = if (result.broken.isEmpty() && result.skipped.isEmpty()) R.string.gemini_nothing_found else R.string.gemini_unusable
            Toast.makeText(this, why, Toast.LENGTH_LONG).show()
        } else {
            design = result
        }
    }

    private fun lesson() = GeminiDesign.lesson(container.actionRegistry.catalog, container.repository.shortcuts.value.map { it.name })

    private fun copyAndOpen(request: String) {
        val text = lesson() + "\n\nMY REQUEST\n" + request.trim().ifBlank { getString(R.string.gemini_ask_me) }
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Wamid", text))
        Toast.makeText(this, R.string.gemini_copied, Toast.LENGTH_LONG).show()
        val open = packageManager.getLaunchIntentForPackage(GEMINI_PACKAGE) ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app"))
        runCatching { startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun paste() {
        val clip = getSystemService(ClipboardManager::class.java).primaryClip
        read(clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty())
    }

    /** Opens the widget customizer already filled in; the user places the widget from there. */
    private suspend fun customize(widget: DesignedWidget) {
        val apps = if (widget.apps.isEmpty()) emptyList() else withContext(Dispatchers.IO) { InstalledApps.load(this@GeminiActivity) }
        val find = InstalledApps.resolver(apps)
        val config = GeminiDesign.resolve(widget, container.repository.shortcuts.value) { find(it)?.packageName }
        startActivity(GlassWidgetConfigActivity.draftIntent(this, widget.kind, config))
    }

    @Composable
    private fun Screen() {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (design != null) design = null else finish() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                }
                Text(stringResource(R.string.gemini_title), style = MaterialTheme.typography.titleLarge)
            }
            val shown = design
            if (shown != null) Review(shown) else {
                Designer()
                Names()
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    @Composable
    private fun Designer() {
        SettingsGroup(
            stringResource(R.string.gemini_design_group),
            footer = stringResource(if (hasKey) R.string.gemini_design_key_footer else R.string.gemini_design_footer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = request,
                    onValueChange = { request = it.take(500) },
                    label = { Text(stringResource(R.string.gemini_request_label)) },
                    placeholder = { Text(stringResource(R.string.gemini_request_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { make() }, enabled = request.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (busy) R.string.gemini_working else R.string.gemini_design_now))
                }
                OutlinedButton(onClick = { copyAndOpen(request) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.gemini_copy_open))
                }
                OutlinedButton(onClick = { paste() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.gemini_paste))
                }
            }
        }
    }

    @Composable
    private fun Review(result: DesignResult) {
        val scope = rememberCoroutineScope()
        var saved by remember(result) { mutableStateOf(false) }
        suspend fun save() {
            if (saved) return
            saved = true
            result.shortcuts.forEach { container.repository.save(it) }
        }
        AiReviewBanner(
            result.shortcuts.joinToString { it.name }.ifBlank { stringResource(R.string.gemini_title) },
            result.shortcuts.flatMap { it.actions }.joinToString { it.type },
        )
        result.shortcuts.forEach { shortcut ->
            SettingsGroup(shortcut.name) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    shortcut.actions.forEachIndexed { i, step ->
                        val title = container.actionRegistry.definition(step.type)?.localizedTitle(this@GeminiActivity) ?: step.type
                        val values = step.params.values.filter { it.isNotBlank() }.joinToString("، ")
                        Text("${i + 1}. $title" + if (values.isEmpty()) "" else ": $values", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (result.skipped.isNotEmpty() || result.broken.isNotEmpty()) {
            Text(
                stringResource(R.string.gemini_left_out, (result.skipped + result.broken).joinToString("، ")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (result.shortcuts.isNotEmpty()) {
            Button(onClick = { scope.launch { save() } }, enabled = !saved, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (saved) R.string.gemini_saved else R.string.gemini_save))
            }
        }
        if (result.widgets.isNotEmpty()) {
            SettingsGroup(stringResource(R.string.gemini_widgets_group), footer = stringResource(R.string.gemini_widgets_footer)) {
                result.widgets.forEach { widget ->
                    SettingsRow(
                        Icons.Default.Widgets, TileTeal, designName(widget.kind, widget.config.layout),
                        listOf(widget.config.countdownTitle, widget.config.caption, widget.config.text, widget.tap).firstOrNull { it.isNotBlank() },
                        // A widget may run a shortcut from the same design, so that is saved first.
                        onClick = { scope.launch { save(); customize(widget) } },
                    )
                }
            }
        }
    }

    @Composable
    private fun Names() {
        val shortcuts by container.repository.shortcuts.collectAsState()
        var links by remember { mutableStateOf(GeminiNames.forShortcuts.associateWith { GeminiNames.shortcutId(this, it) }) }
        var assistant by remember { mutableStateOf(GeminiNames.assistantOn(this)) }
        var picking by remember { mutableStateOf<GeminiName?>(null) }
        SettingsGroup(stringResource(R.string.gemini_names_group), footer = stringResource(R.string.gemini_names_footer)) {
            SettingsRow(
                Icons.Default.Mic, TileMauve,
                stringResource(R.string.gemini_say_open, stringResource(R.string.gemini_name_assistant)),
                stringResource(R.string.gemini_assistant_desc),
                trailing = { Switch(checked = assistant, onCheckedChange = { GeminiNames.setAssistantOn(this@GeminiActivity, it); assistant = it }) },
            )
            GeminiNames.forShortcuts.forEach { name ->
                val linked = links[name]?.let { id -> shortcuts.firstOrNull { it.id == id } }
                SettingsRow(
                    ImageVector.vectorResource(name.icon), TileBlue,
                    stringResource(R.string.gemini_say_open, stringResource(name.label)),
                    linked?.name ?: stringResource(R.string.gemini_name_free),
                    onClick = { picking = name },
                )
            }
        }
        picking?.let { name ->
            PickShortcut(shortcuts, linked = links[name] != null, onDismiss = { picking = null }) { shortcut ->
                GeminiNames.link(this, name, shortcut?.id)
                links = links + (name to shortcut?.id)
                picking = null
            }
        }
    }

    @Composable
    private fun PickShortcut(shortcuts: List<Shortcut>, linked: Boolean, onDismiss: () -> Unit, onPick: (Shortcut?) -> Unit) = AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gemini_pick_shortcut)) },
        text = {
            if (shortcuts.isEmpty()) Text(stringResource(R.string.gemini_no_shortcuts)) else LazyColumn {
                items(shortcuts, key = { it.id }) { s ->
                    ListItem(
                        headlineContent = { Text(s.name) },
                        leadingContent = { ShortcutGlyphBadge(s) },
                        modifier = Modifier.clickable { onPick(s) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        dismissButton = { if (linked) TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.gemini_unlink)) } },
    )

    companion object {
        private const val EXTRA_REPLY = "gemini_reply"
        private const val EXTRA_REQUEST = "gemini_request"
        private const val GEMINI_PACKAGE = "com.google.android.apps.bard"

        /** Opens the page already working on [request] ("سويلي اختصار ..." said to the assistant). */
        fun designIntent(context: Context, request: String): Intent =
            Intent(context, GeminiActivity::class.java).putExtra(EXTRA_REQUEST, request).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /** Opens the review of a Gemini answer that reached Wamid through the share sheet. */
        fun reviewIntent(context: Context, reply: String): Intent =
            Intent(context, GeminiActivity::class.java).putExtra(EXTRA_REPLY, reply)
    }
}
