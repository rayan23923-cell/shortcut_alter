package com.shortcutalter.app.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Contacts
import com.shortcutalter.app.ui.automation.SectionCaption
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.ui.text.style.TextAlign
import com.shortcutalter.app.ui.automation.IconTile
import com.shortcutalter.app.ui.theme.Advanced
import com.shortcutalter.app.ui.theme.TabHeader
import com.shortcutalter.app.ReleaseFeatures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.ui.theme.HairlineDivider
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glassFor
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import kotlin.math.round
import kotlin.math.roundToInt

/** The pages Settings opens; each keeps to one subject. */
enum class SettingsPage(@StringRes val title: Int) {
    SIZE(R.string.settings_size_title),
    LOOK(R.string.settings_page_look),
    VOICE(R.string.settings_page_voice),
    EMERGENCY(R.string.settings_section_emergency),
    PERMISSIONS(R.string.settings_permissions_title),
    AI(R.string.settings_page_ai),
}

/**
 * The Settings tab: text size right at the top, then one short list of pages. Nothing here
 * is a setting of its own besides the size, so the whole tab fits on one screen.
 */
@Composable
fun SettingsHome(
    themeLabel: String,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenIsland: () -> Unit,
    onOpenHostedWidgets: () -> Unit,
) {
    val context = LocalContext.current
    val island by com.shortcutalter.app.island.IslandStore.get(context).config.collectAsStateWithLifecycle()
    val privacyUrl = stringResource(R.string.privacy_policy_url)
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TabHeader(stringResource(R.string.settings_title)) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = com.shortcutalter.app.ui.theme.LocalBarRoom.current),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            QuickSizeCard(onMore = { onOpenPage(SettingsPage.SIZE) })
            SettingsGroup {
                SettingsRow(Icons.Default.Palette, TileClay, stringResource(SettingsPage.LOOK.title), themeLabel, onClick = { onOpenPage(SettingsPage.LOOK) })
                RowDivider()
                SettingsRow(
                    Icons.Default.RecordVoiceOver, TileBlue, stringResource(SettingsPage.VOICE.title), stringResource(R.string.settings_page_voice_desc),
                    onClick = { onOpenPage(SettingsPage.VOICE) },
                )
                RowDivider()
                SettingsRow(
                    Icons.Default.Notifications, TileMauve, stringResource(R.string.island_title),
                    stringResource(if (island.enabled) R.string.island_entry_on else R.string.island_entry_off),
                    onClick = onOpenIsland,
                )
            }
            SettingsGroup {
                SettingsRow(Icons.Default.Sos, TileRed, stringResource(SettingsPage.EMERGENCY.title), onClick = { onOpenPage(SettingsPage.EMERGENCY) })
                RowDivider()
                SettingsRow(Icons.Default.AutoAwesome, TileTeal, stringResource(SettingsPage.AI.title), onClick = { onOpenPage(SettingsPage.AI) })
                RowDivider()
                SettingsRow(Icons.Default.Shield, TileGray, stringResource(SettingsPage.PERMISSIONS.title), onClick = { onOpenPage(SettingsPage.PERMISSIONS) })
            }
            SettingsGroup {
                SettingsRow(Icons.Default.Widgets, TileSage, stringResource(R.string.more_hosted_widgets_title), onClick = onOpenHostedWidgets)
                RowDivider()
                SettingsRow(
                    Icons.Default.PrivacyTip, TileOchre, stringResource(R.string.more_privacy_policy),
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                )
            }
            Text(
                stringResource(R.string.settings_version, stringResource(R.string.app_name), version),
                Modifier.fillMaxWidth().padding(bottom = 24.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** One settings page, reached from [SettingsHome]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPageScreen(page: SettingsPage, viewModel: SettingsViewModel, onBack: () -> Unit, onOpenVoiceCommandsCatalog: () -> Unit) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(page.title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (page) {
                SettingsPage.SIZE -> SizeGroup()
                SettingsPage.LOOK -> LookPage(viewModel)
                SettingsPage.VOICE -> VoicePage(viewModel, onOpenVoiceCommandsCatalog)
                SettingsPage.EMERGENCY -> EmergencySection(viewModel)
                SettingsPage.PERMISSIONS -> PermissionsPage(viewModel)
                SettingsPage.AI -> AiPage(viewModel)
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

// ---- Grouped list building blocks -------------------------------------------------------

@Composable
fun SettingsGroup(title: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        if (title != null) {
            SectionCaption(title)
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
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Quiet icons, so the accent is left to what is switched on; the one that matters in a hurry keeps its red.
            val scheme = MaterialTheme.colorScheme
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(24.dp), tint = if (color == TileRed) color else scheme.onSurface)
            }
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
            Column(Modifier.padding(start = 48.dp, top = 8.dp), content = below)
        }
    }
}

@Composable
internal fun RowDivider() = HairlineDivider(inset = 64.dp)

@Composable
internal fun <T> ChoiceChips(options: List<T>, isSelected: (T) -> Boolean, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = isSelected(option), onClick = { onPick(option) }, label = { Text(label(option)) })
        }
    }
}

// The vivid disc colours, the same family the widgets use.
internal val TileBlue = Color(0xFF1283FF)
internal val TileSage = Color(0xFF00B84A)
internal val TileClay = Color(0xFFFF8F00)
internal val TileOchre = Color(0xFFE0B000)
internal val TileMauve = Color(0xFF8F5BFF)
internal val TileTeal = Color(0xFF00BF95)
internal val TileRose = Color(0xFFFF4A9E)
internal val TileGray = Color(0xFF5B5E66)
internal val TileRed = Color(0xFFFF2D55)

// ---- Tabs ---------------------------------------------------------------------------------

@Composable
private fun LookPage(viewModel: SettingsViewModel) {
    val current = viewModel.themeMode
    val (main, more) = AppThemeMode.entries.partition { it in MAIN_THEMES || it == current }
    SettingsGroup(stringResource(R.string.settings_theme_title)) {
        Column {
            ThemeCards(main, viewModel)
            Advanced(stringResource(R.string.settings_more_colors)) { ThemeCards(more, viewModel) }
        }
    }
    val fonts = com.shortcutalter.app.ui.theme.AppFonts
    val (mainFonts, moreFonts) = fonts.all.partition { it.key in MAIN_FONTS || it.key == fonts.currentKey }
    SettingsGroup(stringResource(R.string.settings_font_title), footer = stringResource(R.string.settings_font_desc)) {
        Column {
            FontCards(mainFonts)
            Advanced(stringResource(R.string.settings_more_fonts)) { FontCards(moreFonts) }
        }
    }
}

private val MAIN_THEMES = setOf(AppThemeMode.AUTO, AppThemeMode.PAPER, AppThemeMode.MIDNIGHT)
private val MAIN_FONTS = setOf(com.shortcutalter.app.ui.theme.AppFonts.DEFAULT, com.shortcutalter.app.ui.theme.AppFonts.SYSTEM, "cairo", "tajawal")

@Composable
private fun ThemeCards(modes: List<AppThemeMode>, viewModel: SettingsViewModel) {
    val context = LocalContext.current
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

/** App-wide UI fonts: each option is a card set in its own face. */
@Composable
private fun FontCards(fonts: List<com.shortcutalter.app.ui.theme.AppFont>) {
    val context = LocalContext.current
    val arabic = java.util.Locale.getDefault().language == "ar"
    val current = com.shortcutalter.app.ui.theme.AppFonts.currentKey
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fonts.chunked(2).forEach { pair ->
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

/** The theme on a tiny screen of the app: a title, a card and a button in its own colours. */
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
            val ink = if (g.isDark) Color.White else Color.Black
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.width(30.dp).height(6.dp).clip(CircleShape).background(ink.copy(alpha = 0.75f)))
                Box(Modifier.fillMaxWidth().weight(1f).clip(SmoothCornerShape(8.dp)).background(Brush.verticalGradient(listOf(g.fillTop, g.fillBottom))))
                Box(Modifier.width(38.dp).height(9.dp).clip(CircleShape).background(g.accent))
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp)) }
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
private fun VoicePage(viewModel: SettingsViewModel, onOpenVoiceCommandsCatalog: () -> Unit) {
    val context = LocalContext.current
    SettingsGroup {
        AssistantBasics()
        if (ReleaseFeatures.SPECIAL_FGS) {
            RowDivider()
            SettingsRow(
                Icons.Default.TouchApp, TileClay, stringResource(R.string.settings_floating_button_title), stringResource(R.string.settings_floating_button_short),
                trailing = { Switch(checked = viewModel.floatingButtonEnabled, onCheckedChange = viewModel::setFloatingButtonEnabled) },
            )
        }
    }
    SettingsGroup {
        SettingsRow(Icons.Default.RecordVoiceOver, TileOchre, stringResource(R.string.settings_tts_voice_title)) {
            ChoiceChips(TtsVoiceGender.entries, { viewModel.ttsVoiceGender == it }, { it.localizedLabel(context) }) { viewModel.chooseTtsVoiceGender(it) }
        }
        RowDivider()
        SettingsRow(
            Icons.Default.MenuBook, TileTeal, stringResource(R.string.voice_catalog_title),
            onClick = onOpenVoiceCommandsCatalog,
        )
        RowDivider()
        CommandLogRow()
    }
    Advanced {
        AssistantAdvanced()
        MatchingGroup(viewModel)
        ListeningGroup(viewModel)
    }
}

/** How loosely names are matched, and in which dialects. */
@Composable
private fun MatchingGroup(viewModel: SettingsViewModel) = SettingsGroup(stringResource(R.string.settings_section_voice_language)) {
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
}

/** The spoken voice's speed and pitch, the listening ring, and the headset and shake triggers. */
@Composable
private fun ListeningGroup(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    SettingsGroup(stringResource(R.string.settings_group_speech)) {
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
                Icons.Default.Headphones, TileSage, stringResource(R.string.settings_headset_title), stringResource(R.string.settings_headset_desc),
                trailing = { Switch(checked = viewModel.headsetButtonEnabled, onCheckedChange = viewModel::toggleHeadsetButtonEnabled) },
            )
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

private fun permissionIcon(label: Int): ImageVector = when (label) {
    R.string.permission_name_location -> Icons.Default.LocationOn
    R.string.permission_name_contacts -> Icons.Default.Contacts
    R.string.permission_name_phone -> Icons.Default.Call
    R.string.permission_name_camera -> Icons.Default.PhotoCamera
    R.string.permission_name_microphone -> Icons.Default.Mic
    R.string.permission_name_calendar -> Icons.Default.CalendarMonth
    R.string.permission_name_notifications -> Icons.Default.Notifications
    R.string.permission_name_bluetooth -> Icons.Default.Bluetooth
    R.string.permission_name_storage -> Icons.Default.Folder
    else -> Icons.Default.Key
}

@Composable
private fun PermissionsPage(viewModel: SettingsViewModel) {
    LaunchedEffect(Unit) { viewModel.refreshPermissions() }
    // Status only, no "grant all": Play wants each permission asked for when the shortcut
    // that needs it runs, with its explanation first (PermissionGate does that).
    SettingsGroup(footer = stringResource(R.string.settings_permissions_desc)) {
        viewModel.permissionStatus.forEach { (label, granted) ->
            SettingsRow(
                permissionIcon(label),
                TileGray,
                stringResource(label).replaceFirstChar { it.titlecase() },
                stringResource(if (granted) R.string.settings_permission_granted else R.string.settings_permission_missing),
                trailing = if (granted) { { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary) } } else null,
            )
            RowDivider()
        }
        SettingsRow(
            Icons.Default.NotificationsOff, TileMauve, stringResource(R.string.settings_ringer_title),
            stringResource(if (viewModel.ringerAccessEnabled()) R.string.settings_permission_granted else R.string.settings_permission_missing),
            onClick = viewModel::openRingerAccessSettings,
        )
    }
}

@Composable
private fun AiPage(viewModel: SettingsViewModel) {
    SettingsGroup(footer = stringResource(R.string.settings_ai_key_desc)) {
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
    SettingsGroup(footer = stringResource(R.string.settings_emergency_message_caveat)) {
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
