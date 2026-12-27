package com.shortcutalter.app.ui.settings

import com.shortcutalter.app.ReleaseFeatures
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BorderStyle
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LineWeight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedLabel
import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.ShakeTriggerStore
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.ui.more.HairlineDivider
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glassFor
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import kotlin.math.round
import kotlin.math.roundToInt
import com.shortcutalter.app.ui.theme.ScaledIcons

private enum class SettingsTab(val title: Int, val icon: ImageVector) {
    APPEARANCE(R.string.settings_section_appearance, Icons.Default.Palette),
    VOICE(R.string.settings_section_voice_language, Icons.Default.RecordVoiceOver),
    GENERAL(R.string.settings_section_general, Icons.Default.Tune),
    EMERGENCY(R.string.settings_section_emergency, Icons.Default.Sos),
}

/**
 * Settings, redesigned: a Telegram-style header card for the app, macOS-style segmented
 * tabs (one capsule sliding between sections), and every setting in grouped glass lists
 * with tinted icon tiles and hairline separators, the way macOS System Settings and
 * Telegram both lay them out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, onOpenVoiceCommandsCatalog: () -> Unit, onOpenIsland: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(SettingsTab.APPEARANCE) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppHeaderCard()
            IslandEntry(onOpenIsland)
            SegmentedTabs(SettingsTab.entries, tab) { tab = it }
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "settingsTab",
            ) { current ->
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (current) {
                        SettingsTab.APPEARANCE -> AppearanceTab(viewModel)
                        SettingsTab.VOICE -> VoiceTab(viewModel, onOpenVoiceCommandsCatalog)
                        SettingsTab.GENERAL -> GeneralTab(viewModel)
                        SettingsTab.EMERGENCY -> EmergencySection(viewModel)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    viewModel.overlayPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissOverlayPermissionError,
            title = { Text(stringResource(R.string.settings_floating_button_error_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissOverlayPermissionError) { Text(stringResource(R.string.common_ok)) } },
        )
    }
}

@Composable
private fun AppHeaderCard() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(SmoothCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2B2F36), Color(0xFF15171B)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.settings_header_subtitle, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The way into the Wamid Island page, above the tabs so it's always in sight. */
@Composable
private fun IslandEntry(onOpen: () -> Unit) {
    val config by com.shortcutalter.app.island.IslandStore.get(LocalContext.current).config.collectAsStateWithLifecycle()
    SettingsGroup {
        SettingsRow(
            Icons.Default.Notifications, TileMauve, stringResource(R.string.island_title),
            stringResource(if (config.enabled) R.string.island_entry_on else R.string.island_entry_off),
            onClick = onOpen,
        )
    }
}

/** macOS segmented control: one capsule that slides under the selected segment. */
@Composable
private fun SegmentedTabs(tabs: List<SettingsTab>, selected: SettingsTab, onSelect: (SettingsTab) -> Unit) {
    val shape = SmoothCornerShape(16.dp)
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), shape)
            .padding(4.dp),
    ) {
        val segment = maxWidth / tabs.size
        val offset by animateDpAsState(segment * tabs.indexOf(selected), animationSpec = spring(stiffness = Spring.StiffnessMediumLow), label = "seg")
        Box(
            Modifier.offset(x = offset).width(segment).height(52.dp)
                .shadow(2.dp, SmoothCornerShape(12.dp))
                .clip(SmoothCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEach { t ->
                val active = t == selected
                val tint by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "segTint",
                )
                Column(
                    Modifier.weight(1f).height(52.dp).clip(SmoothCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(t.icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(t.title),
                        color = tint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ---- Grouped list building blocks -------------------------------------------------------

@Composable
fun SettingsGroup(title: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        if (title != null) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.6.sp,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
            )
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp), content = content)
        }
        if (footer != null) {
            Text(
                footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
            )
        }
    }
}

/** Telegram-style tinted icon tile. */
@Composable
fun IconTile(icon: ImageVector, color: Color) = ScaledIcons {
    Box(
        Modifier.size(30.dp).clip(SmoothCornerShape(8.dp)).background(color),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, color)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            } else if (onClick != null) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (below != null) {
            Column(Modifier.padding(start = 44.dp, top = 8.dp), content = below)
        }
    }
}

@Composable
internal fun RowDivider() = HairlineDivider(inset = 60.dp)

@Composable
internal fun <T> ChoiceChips(options: List<T>, isSelected: (T) -> Boolean, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = isSelected(option), onClick = { onPick(option) }, label = { Text(label(option)) })
        }
    }
}

// Calm tile colours, shared with the rest of the app's muted palette.
internal val TileBlue = Color(0xFF6F8FAF)
internal val TileSage = Color(0xFF7E9F86)
internal val TileClay = Color(0xFFB98A6E)
internal val TileOchre = Color(0xFFB7A06A)
internal val TileMauve = Color(0xFF8F7F9F)
internal val TileTeal = Color(0xFF5F9A9A)
internal val TileRose = Color(0xFFB07C86)
internal val TileGray = Color(0xFF8A8F98)
internal val TileRed = Color(0xFFC0615A)

// ---- Tabs ---------------------------------------------------------------------------------

@Composable
private fun AppearanceTab(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    SettingsGroup(stringResource(R.string.settings_theme_title), footer = stringResource(R.string.settings_theme_desc)) {
        val modes = AppThemeMode.entries
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            modes.chunked(3).forEach { rowModes ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowModes.forEach { mode ->
                        ThemeCard(mode, mode.localizedLabel(context), viewModel.themeMode == mode, Modifier.weight(1f)) {
                            viewModel.chooseThemeMode(mode)
                        }
                    }
                    repeat(3 - rowModes.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    SizeGroup()
    AppFontGroup()
}

/** App-wide UI font: each option is a card set in its own face. */
@Composable
private fun AppFontGroup() {
    val context = LocalContext.current
    val arabic = java.util.Locale.getDefault().language == "ar"
    val current = com.shortcutalter.app.ui.theme.AppFonts.currentKey
    SettingsGroup(stringResource(R.string.settings_font_title), footer = stringResource(R.string.settings_font_desc)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            com.shortcutalter.app.ui.theme.AppFonts.all.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { font ->
                        val selected = font.key == current
                        val family = androidx.compose.runtime.remember(font.key) { com.shortcutalter.app.ui.theme.AppFonts.family(font.key) }
                        val shape = SmoothCornerShape(14.dp)
                        Column(
                            Modifier.weight(1f).clip(shape)
                                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.3f), shape)
                                .clickable { com.shortcutalter.app.ui.theme.AppFonts.set(context, font.key) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(stringResource(R.string.settings_font_sample), fontFamily = family, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (arabic) font.nameAr else font.nameEn,
                                fontFamily = family,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}


/** A tiny window preview (macOS traffic lights over the theme's backdrop and accent). */
@Composable
private fun ThemeCard(mode: AppThemeMode, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val g = glassFor(mode, isSystemInDarkTheme())
    val shape = SmoothCornerShape(14.dp)
    Column(modifier.clip(shape).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(70.dp).clip(shape)
                .background(Brush.verticalGradient(listOf(g.baseTop, g.baseBottom)))
                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.3f), shape)
                .padding(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(Color(0xFFE0675B), Color(0xFFE2B54F), Color(0xFF6BBF6A)).forEach {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(it))
                }
            }
            Column(Modifier.align(Alignment.BottomStart), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.width(38.dp).height(6.dp).clip(CircleShape).background(g.accent))
                Box(Modifier.width(24.dp).height(5.dp).clip(CircleShape).background(g.edgeBright.copy(alpha = 0.6f)))
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VoiceTab(viewModel: SettingsViewModel, onOpenVoiceCommandsCatalog: () -> Unit) {
    val context = LocalContext.current
    SettingsGroup(stringResource(R.string.settings_section_voice_language)) {
        SettingsRow(
            Icons.Default.MenuBook, TileBlue,
            stringResource(R.string.voice_catalog_title), stringResource(R.string.settings_voice_catalog_desc),
            onClick = onOpenVoiceCommandsCatalog,
        )
        RowDivider()
        SettingsRow(Icons.Default.Translate, TileTeal, stringResource(R.string.settings_voice_packs_title), stringResource(R.string.settings_voice_packs_desc)) {
            ChoiceChips(VoiceLanguageRegistry.packs, { it.code in viewModel.enabledVoicePacks }, { it.displayName }) { pack ->
                viewModel.toggleVoicePack(pack.code, pack.code !in viewModel.enabledVoicePacks)
            }
        }
        RowDivider()
        SettingsRow(
            Icons.Default.Spellcheck, TileMauve, stringResource(R.string.settings_fuzzy_title),
            stringResource(R.string.settings_fuzzy_desc, fuzzySensitivityLabel(viewModel.fuzzySensitivity)),
        ) {
            Slider(
                value = viewModel.fuzzySensitivity.toFloat(),
                onValueChange = { viewModel.changeFuzzySensitivity(it.roundToInt()) },
                valueRange = QuickRunStore.MIN_FUZZY_SENSITIVITY.toFloat()..QuickRunStore.MAX_FUZZY_SENSITIVITY.toFloat(),
                steps = QuickRunStore.MAX_FUZZY_SENSITIVITY - QuickRunStore.MIN_FUZZY_SENSITIVITY - 1,
            )
        }
        if (ReleaseFeatures.SPECIAL_FGS) {
            RowDivider()
            SettingsRow(
                Icons.Default.Headphones, TileSage, stringResource(R.string.settings_headset_title), stringResource(R.string.settings_headset_desc),
                trailing = { Switch(checked = viewModel.headsetButtonEnabled, onCheckedChange = viewModel::toggleHeadsetButtonEnabled) },
            )
        }
    }

    AssistantSettingsGroups()

    SettingsGroup(stringResource(R.string.settings_group_speech)) {
        SettingsRow(Icons.Default.RecordVoiceOver, TileClay, stringResource(R.string.settings_tts_voice_title), stringResource(R.string.settings_tts_voice_desc)) {
            ChoiceChips(TtsVoiceGender.entries, { viewModel.ttsVoiceGender == it }, { it.localizedLabel(context) }) { viewModel.chooseTtsVoiceGender(it) }
        }
        RowDivider()
        SettingsRow(
            Icons.Default.Speed, TileOchre, stringResource(R.string.settings_tts_rate_title),
            stringResource(R.string.settings_tts_rate_desc, formatOneDecimal(viewModel.ttsSpeechRate)),
        ) {
            Slider(value = viewModel.ttsSpeechRate, onValueChange = viewModel::changeTtsSpeechRate, valueRange = TtsStore.MIN_RATE..TtsStore.MAX_RATE)
        }
        RowDivider()
        SettingsRow(
            Icons.Default.GraphicEq, TileRose, stringResource(R.string.settings_tts_pitch_title),
            stringResource(R.string.settings_tts_pitch_desc, formatOneDecimal(viewModel.ttsPitch)),
        ) {
            Slider(value = viewModel.ttsPitch, onValueChange = viewModel::changeTtsPitch, valueRange = TtsStore.MIN_PITCH..TtsStore.MAX_PITCH)
        }
    }

    SettingsGroup(stringResource(R.string.settings_group_listening)) {
        SettingsRow(Icons.Default.BorderStyle, TileBlue, stringResource(R.string.settings_border_style_title), stringResource(R.string.settings_border_style_desc)) {
            ChoiceChips(VoiceBorderStyle.entries, { viewModel.voiceBorderStyle == it }, { it.localizedLabel(context) }) { viewModel.chooseVoiceBorderStyle(it) }
        }
        if (ReleaseFeatures.SPECIAL_FGS) {
            RowDivider()
            SettingsRow(
                Icons.Default.Vibration, TileSage, stringResource(R.string.settings_shake_title),
                stringResource(R.string.settings_shake_desc, formatOneDecimal(viewModel.shakeThresholdG)),
            ) {
                Slider(
                    value = viewModel.shakeThresholdG, onValueChange = viewModel::changeShakeThresholdG,
                    valueRange = ShakeTriggerStore.MIN_THRESHOLD_G..ShakeTriggerStore.MAX_THRESHOLD_G,
                )
            }
        }
    }
}

@Composable
private fun GeneralTab(viewModel: SettingsViewModel) {
    LaunchedEffect(Unit) { viewModel.refreshPermissions() }
    SettingsGroup(stringResource(R.string.settings_permissions_title), footer = stringResource(R.string.settings_permissions_desc)) {
        // Status only, no "grant all": Play wants each permission asked for when the
        // shortcut that needs it runs, with its explanation first (PermissionGate does that).
        val missing = viewModel.permissionStatus.count { !it.second }
        SettingsRow(
            Icons.Default.Shield, TileGray, stringResource(R.string.settings_permissions_title),
            if (missing == 0) stringResource(R.string.settings_permission_granted) else null,
        )
        viewModel.permissionStatus.forEach { (label, granted) ->
            RowDivider()
            SettingsRow(
                if (granted) Icons.Default.Check else Icons.Default.Key,
                if (granted) TileSage else TileGray,
                stringResource(label).replaceFirstChar { it.titlecase() },
                stringResource(if (granted) R.string.settings_permission_granted else R.string.settings_permission_missing),
            )
        }
    }
    SettingsGroup(stringResource(R.string.settings_section_general)) {
        if (ReleaseFeatures.SPECIAL_FGS) {
            SettingsRow(
                Icons.Default.TouchApp, TileBlue, stringResource(R.string.settings_floating_button_title), stringResource(R.string.settings_floating_button_desc),
                trailing = { Switch(checked = viewModel.floatingButtonEnabled, onCheckedChange = viewModel::setFloatingButtonEnabled) },
            )
            RowDivider()
        }
        val ringerOn = viewModel.ringerAccessEnabled()
        SettingsRow(
            Icons.Default.NotificationsOff, TileMauve, stringResource(R.string.settings_ringer_title),
            if (ringerOn) stringResource(R.string.settings_ringer_desc) else stringResource(R.string.settings_not_enabled_yet),
            onClick = viewModel::openRingerAccessSettings,
        )
    }

    SettingsGroup(stringResource(R.string.settings_ai_provider_title), footer = stringResource(R.string.settings_ai_key_desc)) {
        SettingsRow(
            Icons.Default.AutoAwesome, TileTeal, stringResource(R.string.settings_ai_provider_title),
            stringResource(
                if (viewModel.aiProvider == AiProvider.GEMINI) R.string.settings_ai_provider_gemini_desc
                else R.string.settings_ai_provider_anthropic_desc,
            ),
        ) {
            ChoiceChips(
                AiProvider.entries, { viewModel.aiProvider == it },
                { stringResource(if (it == AiProvider.GEMINI) R.string.settings_ai_provider_gemini else R.string.settings_ai_provider_anthropic) },
            ) { viewModel.chooseAiProvider(it) }
        }
        RowDivider()
        var apiKeyInput by remember(viewModel.aiProvider) { mutableStateOf("") }
        SettingsRow(
            Icons.Default.Key, TileOchre, stringResource(R.string.settings_ai_key_title),
            if (viewModel.aiApiKeySet) stringResource(R.string.settings_key_saved) else null,
            trailing = if (viewModel.aiApiKeySet) {
                { TextButton(onClick = viewModel::clearAiApiKey) { Text(stringResource(R.string.common_remove)) } }
            } else null,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text(stringResource(if (viewModel.aiApiKeySet) R.string.settings_ai_key_label_new else R.string.settings_ai_key_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { viewModel.setAiApiKey(apiKeyInput); apiKeyInput = "" },
                    enabled = apiKeyInput.isNotBlank(),
                ) { Text(stringResource(R.string.settings_save)) }
            }
        }
    }
}

/** Emergency SOS setup (docs/SMART_AI_PLAN.md phase 14): the number, the message, which
 * capabilities are on, and granting their permissions up front rather than mid-emergency. */
@Composable
private fun EmergencySection(viewModel: SettingsViewModel) {
    SettingsGroup(stringResource(R.string.settings_section_emergency), footer = stringResource(R.string.settings_emergency_message_caveat)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.settings_emergency_desc), style = MaterialTheme.typography.bodyMedium)
            var numberInput by remember(viewModel.emergencyNumber) { mutableStateOf(viewModel.emergencyNumber) }
            OutlinedTextField(
                value = numberInput,
                onValueChange = { numberInput = it; viewModel.changeEmergencyNumber(it) },
                label = { Text(stringResource(R.string.settings_emergency_number_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            var messageInput by remember(viewModel.emergencyMessage) { mutableStateOf(viewModel.emergencyMessage) }
            OutlinedTextField(
                value = messageInput,
                onValueChange = { messageInput = it; viewModel.changeEmergencyMessage(it) },
                label = { Text(stringResource(R.string.settings_emergency_message_label)) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
    SettingsGroup {
        SettingsRow(
            Icons.Default.Call, TileRed, stringResource(R.string.settings_emergency_call_title),
            trailing = { Switch(checked = viewModel.emergencyCallEnabled, onCheckedChange = viewModel::toggleEmergencyCall) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.Sms, TileBlue, stringResource(R.string.settings_emergency_message_toggle_title),
            trailing = { Switch(checked = viewModel.emergencyMessageEnabled, onCheckedChange = viewModel::toggleEmergencyMessageEnabled) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.Star, TileOchre, stringResource(R.string.settings_emergency_favorites_title), stringResource(R.string.settings_emergency_favorites_desc),
            trailing = { Switch(checked = viewModel.emergencyNotifyFavoritesEnabled, onCheckedChange = viewModel::toggleEmergencyNotifyFavorites) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.LocationOn, TileSage, stringResource(R.string.settings_emergency_location_title),
            trailing = { Switch(checked = viewModel.emergencyIncludeLocationEnabled, onCheckedChange = viewModel::toggleEmergencyIncludeLocation) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.Shield, TileGray, stringResource(R.string.settings_emergency_permissions_title),
            if (!viewModel.emergencyPermissionsGranted) stringResource(R.string.settings_not_enabled_yet) else null,
            trailing = { TextButton(onClick = viewModel::grantEmergencyPermissions) { Text(stringResource(R.string.settings_emergency_grant_permissions)) } },
        )
    }
}

@Composable
private fun fuzzySensitivityLabel(level: Int): String = when (level) {
    0 -> stringResource(R.string.settings_fuzzy_strict)
    1 -> stringResource(R.string.settings_fuzzy_balanced)
    2 -> stringResource(R.string.settings_fuzzy_loose)
    else -> stringResource(R.string.settings_fuzzy_very_loose)
}

private fun formatOneDecimal(value: Float): String = (round(value * 10) / 10).toString()
