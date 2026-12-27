package com.shortcutalter.app.ui.automation

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.automation.AutomationNeed
import com.shortcutalter.app.automation.AutomationNeeds
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.automation.AutomationTemplate
import com.shortcutalter.app.automation.AutomationTemplates
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule

private sealed interface Sheet {
    data class Edit(val rule: AutomationRule?, val trigger: AutoTrigger? = null, val action: AutoAction? = null) : Sheet
    data object Voice : Sheet
    data class PickAppFor(val template: AutomationTemplate) : Sheet
    data class Needs(val needs: List<AutomationNeed>) : Sheet
}

/**
 * Automations: the user's own rules on top, ready-made templates below, and two ways to
 * make a new one (build it, or just say it). A rule reads as a sentence and is switched
 * on and off in place, like a setting.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { AutomationStore.get(context) }
    val rules by store.rules.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<Sheet?>(null) }

    fun addRule(rule: AutomationRule) {
        store.add(rule)
        val needs = AutomationNeeds.of(context, rule.trigger, rule.action)
        sheet = if (needs.isEmpty()) null else Sheet.Needs(needs)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.auto_title), fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrimaryCapsule(stringResource(R.string.auto_new_rule), Modifier.weight(1f), leading = Icons.Default.Add) { sheet = Sheet.Edit(null) }
                Spacer(Modifier.size(12.dp))
                Box(
                    Modifier.size(52.dp).glass(CircleShape) { sheet = Sheet.Voice },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Mic, stringResource(R.string.auto_voice_title), tint = LocalGlass.current.accent) }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.auto_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 14.dp),
                )
            }
            item { SectionCaption(stringResource(R.string.auto_yours)) }
            item {
                GlassCard(Modifier.fillMaxWidth().animateContentSize()) {
                    if (rules.isEmpty()) {
                        Text(
                            stringResource(R.string.auto_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                        )
                    } else {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            rules.forEachIndexed { i, rule ->
                                RuleRow(rule, onToggle = { store.setEnabled(rule.id, it) }, onClick = { sheet = Sheet.Edit(rule) })
                                if (i != rules.lastIndex) Hairline()
                            }
                        }
                    }
                }
            }
            AutomationTemplate.Category.entries.forEach { category ->
                val templates = AutomationTemplates.all.filter { it.category == category }
                item { Spacer(Modifier.height(14.dp)); SectionCaption(stringResource(category.title)) }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            templates.forEachIndexed { i, template ->
                                val added = !template.needsApp && rules.any { it.templateId == template.id }
                                TemplateRow(template, added) {
                                    if (template.needsApp) sheet = Sheet.PickAppFor(template) else addRule(template.toRule(context))
                                }
                                if (i != templates.lastIndex) Hairline()
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    when (val s = sheet) {
        is Sheet.Edit -> RuleEditorSheet(
            existing = s.rule,
            startTrigger = s.trigger,
            startAction = s.action,
            onSave = { rule ->
                if (s.rule == null) addRule(rule) else {
                    store.update(rule)
                    val needs = AutomationNeeds.of(context, rule.trigger, rule.action)
                    sheet = if (needs.isEmpty()) null else Sheet.Needs(needs)
                }
            },
            onDelete = s.rule?.let { r -> { store.remove(r.id); sheet = null } },
            onDismiss = { sheet = null },
        )
        Sheet.Voice -> VoiceRuleSheet(
            onResult = { draft -> sheet = Sheet.Edit(null, draft.trigger, draft.action) },
            onDismiss = { sheet = null },
        )
        is Sheet.PickAppFor -> AppPickerDialog(
            onPick = { app -> addRule(s.template.toRule(context, AutoAction.OpenApp(app.packageName, app.label))) },
            onDismiss = { sheet = null },
        )
        is Sheet.Needs -> NeedsSheet(s.needs, onDone = { sheet = null })
        null -> {}
    }
}

@Composable
private fun Hairline() {
    HorizontalDivider(Modifier.padding(start = 112.dp, end = 16.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RuleRow(rule: AutomationRule, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(SmoothCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RuleSentence(rule.trigger, rule.action, Modifier.weight(1f).alpha(if (rule.enabled) 1f else 0.45f))
        Spacer(Modifier.size(8.dp))
        Switch(
            checked = rule.enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = LocalGlass.current.accent, checkedBorderColor = Color.Transparent),
        )
    }
}

@Composable
private fun TemplateRow(template: AutomationTemplate, added: Boolean, onAdd: () -> Unit) {
    val context = LocalContext.current
    val action = template.action(context)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RuleSentence(
            template.trigger,
            action,
            Modifier.weight(1f),
        )
        Spacer(Modifier.size(10.dp))
        TonalPill(stringResource(if (added) R.string.auto_added else R.string.auto_add), done = added, onClick = onAdd)
    }
}
