package com.shortcutalter.app.ui.onboarding

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Widgets
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.shortcutalter.app.R
import com.shortcutalter.app.automation.AutomationNeed
import com.shortcutalter.app.automation.AutomationNeeds
import com.shortcutalter.app.automation.AutomationPermissions
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.automation.AutomationTemplates
import com.shortcutalter.app.automation.AutomationText
import com.shortcutalter.app.themes.ThemesActivity
import com.shortcutalter.app.ui.automation.IconTile
import com.shortcutalter.app.ui.automation.NeedsSheet
import com.shortcutalter.app.ui.automation.PrimaryCapsule
import com.shortcutalter.app.ui.automation.SectionCaption
import com.shortcutalter.app.ui.automation.TonalPill
import com.shortcutalter.app.ui.glasswidgets.RemoteWidgetPreview
import com.shortcutalter.app.ui.glasswidgets.previewHeight
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.WidgetDesigns

/** What the user can say they care about on the second page. */
enum class Interest(val title: Int, val blurb: Int, val icon: ImageVector, val tint: Color) {
    PRAYER(R.string.ob_i_prayer, R.string.ob_i_prayer_sub, Icons.Default.Mosque, Color(0xFF5E9A8C)),
    PRODUCTIVITY(R.string.ob_i_focus, R.string.ob_i_focus_sub, Icons.Default.TaskAlt, Color(0xFF6F8FAF)),
    MUSIC(R.string.ob_i_music, R.string.ob_i_music_sub, Icons.Default.Headphones, Color(0xFFB0707E)),
    LOOKS(R.string.ob_i_looks, R.string.ob_i_looks_sub, Icons.Default.Palette, Color(0xFFB08A5F)),
}

/** One thing the setup page offers to do: add a ready-made rule, or suggest a widget. */
internal sealed interface SetupItem {
    val id: String
    val interest: Interest

    data class Rule(val templateId: String, override val interest: Interest) : SetupItem {
        override val id get() = "rule:$templateId"
    }

    data class Widget(val kind: GlassWidgetKind, val name: Int, override val interest: Interest) : SetupItem {
        override val id get() = "widget:$kind"
    }

    data class Themes(override val interest: Interest) : SetupItem {
        override val id get() = "themes"
    }
}

internal fun itemsFor(interest: Interest): List<SetupItem> = when (interest) {
    Interest.PRAYER -> listOf(
        SetupItem.Rule("prayer_silent", interest),
        SetupItem.Rule("fajr_adhkar", interest),
        SetupItem.Widget(GlassWidgetKind.PRAYER, R.string.ob_w_prayer, interest),
        SetupItem.Widget(GlassWidgetKind.HIJRI, R.string.ob_w_hijri, interest),
    )
    Interest.PRODUCTIVITY -> listOf(
        SetupItem.Rule("night_vibrate", interest),
        SetupItem.Rule("morning_ring", interest),
        SetupItem.Widget(GlassWidgetKind.TODO, R.string.ob_w_todo, interest),
        SetupItem.Widget(GlassWidgetKind.DATE, R.string.ob_w_date, interest),
    )
    Interest.MUSIC -> listOf(
        SetupItem.Rule("headphones_play", interest),
        SetupItem.Rule("headphones_pause", interest),
        SetupItem.Widget(GlassWidgetKind.MEDIA, R.string.ob_w_media, interest),
    )
    Interest.LOOKS -> listOf(
        SetupItem.Widget(GlassWidgetKind.CLOCK, R.string.ob_w_clock, interest),
        SetupItem.Themes(interest),
    )
}

/**
 * First launch, in four quiet steps: what Wamid is, what you care about, what we'll set
 * up for that, and a "ready" page that places widgets and asks for any permission the
 * chosen rules need, one at a time and only if wanted. Nothing is asked up front.
 */
@Composable
fun OnboardingScreen(onStart: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val chosen = rememberSaveable(saver = listSaver()) { mutableStateListOf<String>() }
    val unchecked = rememberSaveable(saver = listSaver()) { mutableStateListOf<String>() }
    val interests = Interest.entries.filter { it.name in chosen }
    val items = interests.flatMap(::itemsFor).distinctBy { it.id }
    val selected = items.filter { it.id !in unchecked }

    fun finish() {
        com.shortcutalter.app.trigger.OnboardingStore(context).interests = chosen.toSet()
        onStart()
    }

    fun applySetup() {
        val store = AutomationStore.get(context)
        selected.filterIsInstance<SetupItem.Rule>().forEach { item ->
            val template = AutomationTemplates.byId(item.templateId) ?: return@forEach
            if (!store.hasTemplate(template.id)) store.add(template.toRule(context))
        }
    }

    BackHandler(enabled = step in 1..2) { step-- }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        TopRow(
            step = step,
            onBack = { step-- },
            onSkip = { finish() },
        )
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                // Pages move the way the reading direction goes: in Arabic, onward is to the left.
                val dir = (if (targetState > initialState) 1 else -1) * (if (rtl) -1 else 1)
                (slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 420f)) { it / 6 * dir } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 420f)) { -it / 6 * dir } + fadeOut(tween(160)))
            },
            label = "onboardingStep",
        ) { page ->
            when (page) {
                0 -> WelcomePage(onNext = { step = 1 })
                1 -> InterestsPage(
                    chosen = chosen,
                    onToggle = { i -> if (i.name in chosen) chosen.remove(i.name) else chosen.add(i.name) },
                    onNext = { step = if (chosen.isEmpty()) 3 else 2 },
                )
                2 -> SetupPage(
                    items = items,
                    unchecked = unchecked,
                    onToggle = { id -> if (id in unchecked) unchecked.remove(id) else unchecked.add(id) },
                    onNext = {
                        applySetup()
                        step = 3
                    },
                )
                else -> ReadyPage(selected = selected, onDone = { finish() })
            }
        }
    }
}

private fun listSaver() = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
)

@Composable
internal fun TopRow(step: Int, onBack: () -> Unit, onSkip: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(88.dp)) {
            Reveal(step in 1..2, fadeIn(), fadeOut()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.ob_back)) }
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
            repeat(4) { i ->
                val w by animateDpAsState(if (i == step) 18.dp else 6.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "dot")
                Box(
                    Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(CircleShape)
                        .background(if (i == step) LocalGlass.current.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }
        }
        Box(Modifier.width(88.dp), contentAlignment = Alignment.CenterEnd) {
            Reveal(step < 3, fadeIn(), fadeOut()) {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.ob_skip), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Text(
        subtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    )
}

// ------------------------------------------------------------------------- 1. welcome

@Composable
internal fun WelcomePage(onNext: () -> Unit) {
    val context = LocalContext.current
    val icon = remember {
        runCatching { context.packageManager.getApplicationIcon(context.packageName).toBitmap(192, 192).asImageBitmap() }.getOrNull()
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            AnimatedVisibility(shown, enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = 300f), initialScale = 0.8f) + fadeIn()) {
                if (icon != null) {
                    Image(icon, null, Modifier.size(84.dp).clip(SmoothCornerShape(22.dp)))
                }
            }
            Spacer(Modifier.height(22.dp))
            PageTitle(stringResource(R.string.ob_welcome_title), stringResource(R.string.ob_welcome_sub))
            Spacer(Modifier.height(36.dp))
            FeatureRow(Icons.Default.Widgets, R.string.ob_f_widgets, R.string.ob_f_widgets_sub)
            FeatureRow(Icons.Default.AutoAwesome, R.string.ob_f_auto, R.string.ob_f_auto_sub)
            FeatureRow(Icons.Default.GraphicEq, R.string.ob_f_voice, R.string.ob_f_voice_sub)
            FeatureRow(Icons.Default.Mosque, R.string.ob_f_faith, R.string.ob_f_faith_sub)
        }
        Text(
            stringResource(R.string.ob_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        )
        PrimaryCapsule(stringResource(R.string.ob_continue), Modifier.fillMaxWidth().padding(bottom = 16.dp), onClick = onNext)
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: Int, body: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = LocalGlass.current.accent, modifier = Modifier.padding(top = 2.dp).size(28.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ----------------------------------------------------------------------- 2. interests

@Composable
internal fun InterestsPage(chosen: List<String>, onToggle: (Interest) -> Unit, onNext: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp))
            PageTitle(stringResource(R.string.ob_interests_title), stringResource(R.string.ob_interests_sub))
            Spacer(Modifier.height(28.dp))
            Interest.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { interest ->
                        InterestCard(interest, interest.name in chosen, Modifier.weight(1f)) { onToggle(interest) }
                    }
                }
            }
        }
        PrimaryCapsule(
            stringResource(if (chosen.isEmpty()) R.string.ob_not_now else R.string.ob_continue),
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            onClick = onNext,
        )
    }
}

@Composable
private fun InterestCard(interest: Interest, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val shape = SmoothCornerShape(22.dp)
    val scale by animateFloatAsState(if (selected) 1f else 0.985f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "pick")
    Box(modifier.scale(scale)) {
        GlassCard(
            Modifier.fillMaxWidth().height(156.dp)
                .border(if (selected) 1.5.dp else 0.dp, if (selected) glass.accent else Color.Transparent, shape),
            shape = shape,
            onClick = onClick,
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                IconTile(interest.icon, interest.tint, 40.dp)
                Spacer(Modifier.weight(1f))
                Text(stringResource(interest.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(interest.blurb),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
        CheckDot(selected, Modifier.align(Alignment.TopEnd).padding(12.dp))
    }
}

/** A round check like a photo-picker selection: hollow ring, then a filled accent dot. */
@Composable
private fun CheckDot(checked: Boolean, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    Box(
        modifier.size(22.dp).clip(CircleShape)
            .border(1.5.dp, if (checked) glass.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(checked, enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = 700f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(glass.accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
            }
        }
    }
}

// --------------------------------------------------------------------------- 3. setup

@Composable
internal fun SetupPage(items: List<SetupItem>, unchecked: List<String>, onToggle: (String) -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp))
            PageTitle(stringResource(R.string.ob_setup_title), stringResource(R.string.ob_setup_sub))
            Spacer(Modifier.height(24.dp))
            items.groupBy { it.interest }.forEach { (interest, group) ->
                SectionCaption(stringResource(interest.title))
                GlassCard(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        group.forEachIndexed { i, item ->
                            val (icon, tint, title, sub) = describe(context, item)
                            Row(
                                Modifier.fillMaxWidth().clip(SmoothCornerShape(18.dp)).clickable { onToggle(item.id) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconTile(icon, tint, 34.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(10.dp))
                                CheckDot(item.id !in unchecked)
                            }
                            if (i != group.lastIndex) {
                                androidx.compose.material3.HorizontalDivider(
                                    Modifier.padding(start = 64.dp, end = 16.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        PrimaryCapsule(stringResource(R.string.ob_setup_go), Modifier.fillMaxWidth().padding(bottom = 16.dp), onClick = onNext)
    }
}

private data class Described(val icon: ImageVector, val tint: Color, val title: String, val sub: String)

private fun describe(context: android.content.Context, item: SetupItem): Described = when (item) {
    is SetupItem.Rule -> {
        val t = AutomationTemplates.byId(item.templateId)!!
        val action = t.action(context)
        Described(AutomationText.icon(t.trigger), AutomationText.tint(t.trigger), AutomationText.trigger(context, t.trigger), AutomationText.action(context, action))
    }
    is SetupItem.Widget -> Described(Icons.Default.Widgets, item.interest.tint, context.getString(item.name), context.getString(R.string.ob_widget_sub))
    is SetupItem.Themes -> Described(Icons.Default.Palette, item.interest.tint, context.getString(R.string.ob_themes), context.getString(R.string.ob_themes_sub))
}

// --------------------------------------------------------------------------- 4. ready

@Composable
internal fun ReadyPage(selected: List<SetupItem>, onDone: () -> Unit) {
    val context = LocalContext.current
    val rules = selected.filterIsInstance<SetupItem.Rule>()
    val widgets = selected.filterIsInstance<SetupItem.Widget>()
    val wantsThemes = selected.any { it is SetupItem.Themes }
    // Permissions the chosen rules need, gathered once and shown as optional rows.
    var refresh by remember { mutableIntStateOf(0) }
    val needs = remember(refresh) {
        rules.mapNotNull { AutomationTemplates.byId(it.templateId) }
            .flatMap { AutomationNeeds.of(context, it.trigger, it.action(context)) }
            .distinct()
    }
    var asking by remember { mutableStateOf<AutomationNeed?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Reveal(shown, scaleIn(spring(dampingRatio = 0.55f, stiffness = 380f), initialScale = 0.6f) + fadeIn()) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(LocalGlass.current.accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Column(Modifier.padding(horizontal = 20.dp)) {
                PageTitle(
                    stringResource(R.string.ob_ready_title),
                    if (rules.isEmpty()) stringResource(R.string.ob_ready_sub_none)
                    else context.resources.getQuantityString(R.plurals.ob_ready_sub, rules.size, rules.size),
                )
            }

            if (needs.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SectionCaption(stringResource(R.string.ob_perms_caption))
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            needs.forEach { need ->
                                val granted = AutomationPermissions.granted(context, need)
                                val (icon, title) = when (need) {
                                    AutomationNeed.DND_ACCESS -> Icons.Default.DoNotDisturbOn to R.string.ob_perm_dnd
                                    AutomationNeed.NOTIFICATIONS -> Icons.Default.Notifications to R.string.ob_perm_notif
                                    AutomationNeed.LOCATION -> Icons.Default.LocationOn to R.string.ob_perm_location
                                    AutomationNeed.OVERLAY -> Icons.Default.Layers to R.string.ob_perm_overlay
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconTile(icon, Color(0xFF8A8F98), 34.dp)
                                    Spacer(Modifier.width(14.dp))
                                    Text(stringResource(title), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(10.dp))
                                    TonalPill(stringResource(if (granted) R.string.ob_perm_done else R.string.auto_need_allow), done = granted) { asking = need }
                                }
                            }
                        }
                    }
                }
            }

            if (widgets.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                SectionCaption(stringResource(R.string.ob_widgets_caption), Modifier.padding(horizontal = 16.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(widgets, key = { it.id }) { w -> WidgetSuggestion(w) }
                }
            }

            if (wantsThemes) {
                Spacer(Modifier.height(20.dp))
                TextButton(
                    onClick = { context.startActivity(Intent(context, ThemesActivity::class.java)) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Default.Palette, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ob_pick_theme))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        PrimaryCapsule(stringResource(R.string.ob_enter), Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), onClick = onDone)
    }

    asking?.let { need ->
        NeedsSheet(listOf(need), onDone = {
            asking = null
            refresh++
        })
    }
}

@Composable
private fun WidgetSuggestion(item: SetupItem.Widget) {
    val context = LocalContext.current
    val design = remember(item.kind) { WidgetDesigns.of(item.kind).first() }
    var requested by remember { mutableStateOf(false) }
    Column(Modifier.width(236.dp)) {
        RemoteWidgetPreview(design.kind, design.config(), Modifier.fillMaxWidth().height(previewHeight(design.kind, design.layout).coerceAtMost(180.dp)))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(item.name), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            TonalPill(stringResource(if (requested) R.string.ob_widget_sent else R.string.auto_add), done = false) {
                requested = true
                if (!GlassWidgets.requestPin(context, design)) {
                    context.startActivity(GlassWidgetConfigActivity.draftIntent(context, design))
                }
            }
        }
    }
}

/** [AnimatedVisibility] outside any Row/Column scope (inside one, Kotlin picks the scoped overload). */
@Composable
private fun Reveal(
    visible: Boolean,
    enter: androidx.compose.animation.EnterTransition,
    exit: androidx.compose.animation.ExitTransition = fadeOut(),
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visible, enter = enter, exit = exit) { content() }
}
