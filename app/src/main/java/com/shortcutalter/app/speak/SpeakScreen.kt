package com.shortcutalter.app.speak

import com.shortcutalter.app.ui.theme.drawGlassOrb
import com.shortcutalter.app.ui.theme.pressScale
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.automation.AutomationNeeds
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.gemini.GeminiActivity
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.ai.AiReviewBanner
import com.shortcutalter.app.ui.automation.NeedsSheet
import com.shortcutalter.app.ui.automation.PrimaryCapsule
import com.shortcutalter.app.ui.automation.RuleSentence
import com.shortcutalter.app.ui.home.RunOutcomes
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.widget.SignatureOrb
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.model.Shortcut

/**
 * Where Wamid opens: say (or type) what you want, see it in plain words, save it. Making,
 * changing, deleting and running shortcuts and automations all happen here; the rest of the app
 * is behind the corner button. [SpeakModel] holds the conversation, this only shows it.
 */
@Composable
fun SpeakScreen(
    library: LibraryViewModel,
    shown: Boolean,
    said: String?,
    onSaidTaken: () -> Unit,
    onOpenRest: () -> Unit,
    onOpenAutomations: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    val context = LocalContext.current
    val model: SpeakModel = viewModel(
        factory = viewModelFactory { initializer { SpeakModel(AndroidSpeakPhone(context.applicationContext as ShortcutAlterApp)) } },
    )
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(model, context, shown, lifecycle) {
        val phone = model.phone as? AndroidSpeakPhone
        phone?.screen = context
        phone?.onRun = library::run
        model.visible = shown
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) model.visible = false
            if (event == Lifecycle.Event.ON_START) model.visible = shown
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            model.visible = false
            phone?.screen = null
        }
    }
    LaunchedEffect(said, shown) {
        if (said != null && shown) {
            onSaidTaken()
            model.hand(said)
        }
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) model.press() }
    val shortcuts by library.shortcuts.collectAsStateWithLifecycle()
    val runCounts by library.runCounts.collectAsStateWithLifecycle(initialValue = emptyMap())
    val store = remember { AutomationStore.get(context) }
    val rules by store.rules.collectAsStateWithLifecycle()

    SpeakContent(
        model = model,
        shortcuts = shortcuts.sortedByDescending { runCounts[it.id] ?: 0 },
        rules = rules.filter { it.enabled },
        onPress = {
            val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted || model.mic != Mic.OFF) model.press() else askMic.launch(Manifest.permission.RECORD_AUDIO)
        },
        onOpenRest = onOpenRest,
        onOpenAutomations = onOpenAutomations,
        onRun = library::run,
        onOpenDetail = onOpenDetail,
        onOpenAiSettings = onOpenAiSettings,
        onOpenGemini = { context.startActivity(GeminiActivity.designIntent(context, context.getString(R.string.speak_design_request, it))) },
    )

    if (shown) RunOutcomes(library)
    model.savedRule?.let { rule ->
        val steps = (rule.action as? AutoAction.RunShortcut)?.let { a -> shortcuts.firstOrNull { it.id == a.shortcutId }?.actions }.orEmpty()
        NeedsSheet(remember(rule) { AutomationNeeds.of(context, rule.trigger, rule.action, steps) }, onDone = model::permissionsAsked)
    }
}

@Composable
internal fun SpeakContent(
    model: SpeakModel,
    shortcuts: List<Shortcut>,
    rules: List<AutomationRule>,
    onPress: () -> Unit,
    onOpenRest: () -> Unit,
    onOpenAutomations: () -> Unit,
    onRun: (Shortcut) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenGemini: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = onOpenRest) { Icon(Icons.Default.Apps, stringResource(R.string.speak_open_rest)) }
        }
        val quiet = model.heard.isBlank() && model.answer.isBlank() && model.draft == null && model.mic == Mic.OFF
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!quiet) Conversation(model, onOpenAiSettings, onOpenGemini)
            if (quiet) Examples(model::write)
            if (model.draft == null && model.mic == Mic.OFF) Library(shortcuts, rules, onRun, onOpenDetail, onOpenAutomations)
            Spacer(Modifier.size(8.dp))
        }
        TalkBar(model, onPress)
    }
}

@Composable
private fun Conversation(model: SpeakModel, onOpenAiSettings: () -> Unit, onOpenGemini: (String) -> Unit) {
    if (model.heard.isNotBlank()) {
        Text(
            stringResource(R.string.quoted, model.heard),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
    if (model.answer.isNotBlank()) {
        Text(
            model.answer,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    model.draft?.let { DraftCard(it, model) }
    if (model.question is Question.Delete || model.question is Question.Run) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryCapsule(stringResource(R.string.speak_yes), Modifier.weight(1f)) { model.confirm(true) }
            TextButton(onClick = { model.confirm(false) }) { Text(stringResource(R.string.speak_no)) }
        }
    }
    if (model.choices.isNotEmpty()) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                model.choices.forEach { p ->
                    val (title, detail) = remember(p) { model.phone.title(p) }
                    Line(listOf(title, detail).filter { it.isNotBlank() }.joinToString(" · ")) { model.choose(p) }
                }
            }
        }
    }
    model.needsGemini?.let { request ->
        PrimaryCapsule(stringResource(R.string.speak_add_key), Modifier.fillMaxWidth(), onClick = onOpenAiSettings)
        TextButton(onClick = { onOpenGemini(request) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.speak_use_gemini_app)) }
    }
}

/** What will be saved, step by step, with the same choices as buttons that can be said. */
@Composable
private fun DraftCard(draft: Draft, model: SpeakModel) {
    val shortcut = draft.shortcut
    if (draft.byGemini && shortcut != null) AiReviewBanner(shortcut.name, shortcut.actions.joinToString { it.type })
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(if (draft.saved) R.string.speak_edit_draft else R.string.speak_new_draft),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            draft.trigger?.let { RuleSentence(it, draft.action ?: shortcut?.let { s -> AutoAction.RunShortcut(s.id, s.name) }) }
            if (shortcut != null) {
                if (draft.trigger == null) Text(shortcut.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                shortcut.actions.forEachIndexed { i, step ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. ${remember(step) { model.phone.describe(step) }}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        if (shortcut.actions.size > 1) {
                            IconButton(onClick = { model.removeStep(i) }) {
                                Icon(Icons.Default.Close, stringResource(R.string.speak_remove_step), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            if (draft.note.isNotBlank()) Text(draft.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryCapsule(stringResource(R.string.speak_save), Modifier.weight(1f), onClick = model::save)
                if (shortcut != null) TextButton(onClick = model::tryOut) { Text(stringResource(R.string.speak_try)) }
                TextButton(onClick = model::discard) { Text(stringResource(R.string.speak_discard)) }
            }
        }
    }
    if (shortcut != null) {
        Text(
            stringResource(R.string.speak_change_hint),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun Examples(onSay: (String) -> Unit) {
    Heading(stringResource(R.string.speak_examples))
    GlassCard(Modifier.fillMaxWidth()) {
        Column {
            listOf(R.string.speak_ex_shortcut, R.string.speak_ex_rule, R.string.speak_ex_daily).forEachIndexed { i, id ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                val text = stringResource(id)
                Line(stringResource(R.string.quoted, text)) { onSay(text) }
            }
        }
    }
}

@Composable
private fun Library(
    shortcuts: List<Shortcut>,
    rules: List<AutomationRule>,
    onRun: (Shortcut) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenAutomations: () -> Unit,
) {
    if (shortcuts.isNotEmpty()) {
        Heading(stringResource(R.string.speak_yours))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp)) {
                shortcuts.take(LIBRARY_ROWS).forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenDetail(s.id) }.padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShortcutGlyphBadge(s, size = 36.dp)
                        Text(s.name, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { onRun(s) }) {
                            Icon(Icons.Default.PlayArrow, stringResource(R.string.common_run) + " " + s.name, tint = LocalGlass.current.accent)
                        }
                    }
                }
            }
        }
    }
    if (rules.isNotEmpty()) {
        Heading(stringResource(R.string.speak_by_itself), stringResource(R.string.speak_all), onOpenAutomations)
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                rules.take(LIBRARY_ROWS).forEach { r ->
                    RuleSentence(r.trigger, r.action, Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenAutomations).padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun Line(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** The orb, always in the same place, and the keyboard for when talking doesn't suit. */
@Composable
private fun TalkBar(model: SpeakModel, onPress: () -> Unit) {
    var typing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    fun send() {
        if (text.isBlank()) return
        model.write(text)
        text = ""
    }
    val label = stringResource(
        when (model.mic) {
            Mic.LISTENING -> R.string.speak_listening
            Mic.THINKING -> R.string.speak_thinking
            Mic.OFF -> R.string.speak_prompt_hint
        },
    )
    if (typing) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(500) },
                placeholder = { Text(stringResource(R.string.speak_type_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                maxLines = 3,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = ::send, enabled = text.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.speak_send)) }
        }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val size = if (typing || model.draft != null) 84.dp else 132.dp
        val source = remember { MutableInteractionSource() }
        val press = Modifier.size(size).pressScale(source, 0.95f).clip(CircleShape).clickable(source, ripple(), onClickLabel = label, role = Role.Button, onClick = onPress)
        val name = stringResource(R.string.home_press_and_talk)
        val described = press.semantics { this.contentDescription = name }
        if (model.mic == Mic.OFF) {
            val accent = LocalGlass.current.accent
            Canvas(described) { drawGlassOrb(accent) }
        } else {
            SignatureOrb(model.level, active = model.mic == Mic.LISTENING, colors = listOf(LocalGlass.current.accent), modifier = described)
        }
        if (model.mic == Mic.OFF && model.draft == null && model.answer.isBlank()) {
            Text(stringResource(R.string.speak_prompt), style = MaterialTheme.typography.titleLarge)
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        TextButton(onClick = { typing = !typing }) {
            Icon(Icons.Default.Keyboard, null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.speak_type), Modifier.padding(start = 8.dp))
        }
    }
}

private const val LIBRARY_ROWS = 6
