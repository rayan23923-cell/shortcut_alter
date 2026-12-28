package com.shortcutalter.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LineWeight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Advanced
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ReleaseFeatures
import com.shortcutalter.app.island.IslandConfig
import com.shortcutalter.app.island.IslandContact
import com.shortcutalter.app.island.IslandControl
import com.shortcutalter.app.island.IslandController
import com.shortcutalter.app.island.IslandItem
import com.shortcutalter.app.island.IslandLogic
import com.shortcutalter.app.island.IslandPosition
import com.shortcutalter.app.island.IslandStore
import com.shortcutalter.app.island.IslandTopLayerService
import com.shortcutalter.app.island.IslandView
import com.shortcutalter.app.island.IslandWidget
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.glasswidgets.nameRes
import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.app.widget.glass.WidgetDesigns
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.app.player.NowPlaying
import com.shortcutalter.app.trigger.NotificationTriggerService
import com.shortcutalter.app.ui.automation.InstalledApps
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.shortcutalter.app.ui.theme.RealSize

private enum class IslandSheet { CONTROLS, SHORTCUTS, WIDGETS, MENU_APPS, HIDDEN_APPS, SWAP_APPS }

/**
 * Settings > Wamid Island: everything about the notification island, in the same grouped
 * glass lists as the rest of Settings, under a live preview drawn by the island's own view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandSettingsScreen(
    onBack: () -> Unit,
    ensureOverlay: suspend () -> Boolean,
    openNotificationAccess: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { IslandStore.get(context) }
    val config by store.config.collectAsStateWithLifecycle()
    val set: ((IslandConfig) -> IslandConfig) -> Unit = store::update
    val scope = rememberCoroutineScope()
    var explainTop by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<IslandSheet?>(null) }

    // The three accesses are granted on system screens: look again every time we come back.
    var overlayOk by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notificationsOk by remember { mutableStateOf(NotificationTriggerService.isEnabled(context)) }
    var topOk by remember { mutableStateOf(IslandTopLayerService.isOn(context)) }
    var batteryOk by remember { mutableStateOf(unrestricted(context)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayOk = Settings.canDrawOverlays(context)
                notificationsOk = NotificationTriggerService.isEnabled(context)
                batteryOk = unrestricted(context)
                topOk = IslandTopLayerService.isOn(context)
                IslandController.ensureConnected(context)
                IslandController.recheck()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val askOverlay: () -> Unit = {
        scope.launch {
            overlayOk = ensureOverlay()
            IslandController.recheck()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.island_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            // Stays put while the settings scroll under it, so every change is seen at once.
            RealSize { IslandPreview(config) }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SettingsGroup(footer = stringResource(if (topOk) R.string.island_footer_top else R.string.island_footer)) {
                    SwitchRow(Icons.Default.Notifications, TileMauve, R.string.island_enable, R.string.island_enable_desc, config.enabled) { on ->
                        set { it.copy(enabled = on) }
                        if (on && !overlayOk) askOverlay() else if (on && !notificationsOk) openNotificationAccess()
                    }
                    if (config.enabled) {
                        if ((overlayOk || topOk) && notificationsOk) {
                            RowDivider()
                            StatusRow(openNotificationAccess)
                        }
                        // Only what is still missing: an access already given needs no row.
                        if (!overlayOk) {
                            RowDivider()
                            AccessRow(Icons.Default.Layers, R.string.island_access_overlay, overlayOk, askOverlay)
                        }
                        if (!notificationsOk) {
                            RowDivider()
                            AccessRow(Icons.Default.NotificationsOff, R.string.island_access_notifications, notificationsOk, openNotificationAccess)
                        }
                        if (ReleaseFeatures.ISLAND_TOP) {
                            RowDivider()
                            SettingsRow(
                                Icons.Default.VerticalAlignTop, if (topOk) TileSage else TileBlue, stringResource(R.string.island_top),
                                stringResource(if (topOk) R.string.settings_permission_granted else R.string.island_top_desc),
                                onClick = { if (topOk) IslandControl.open(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) else explainTop = true },
                            )
                        }
                        if (!batteryOk) {
                            RowDivider()
                            AccessRow(Icons.Default.BatteryChargingFull, R.string.island_access_battery, batteryOk) {
                                IslandControl.open(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appInfo(context))
                            }
                        }
                        if (overlayOk && notificationsOk) {
                            RowDivider()
                            SettingsRow(
                                Icons.Default.PlayArrow, TileSage, stringResource(R.string.island_try), stringResource(R.string.island_try_desc),
                                onClick = {
                                    if (!IslandController.showSample(context)) {
                                        IslandController.ensureConnected(context)
                                        android.widget.Toast.makeText(context, R.string.island_starting, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                    }
                }

                SettingsGroup(stringResource(R.string.island_group_assistant)) {
                    SwitchRow(Icons.Default.Mic, TileMauve, R.string.island_orb, R.string.island_orb_desc, config.orb) { on -> set { it.copy(orb = on) } }
                    RowDivider()
                    SwitchRow(Icons.Default.GraphicEq, TileBlue, R.string.island_voice, R.string.island_voice_desc, config.voiceInIsland) { on -> set { it.copy(voiceInIsland = on) } }
                }
                MenuGroup(config, set) { sheet = it }
                Advanced {
                    PositionGroup(config, set)
                    LookGroup(config, set)

                    SettingsGroup(stringResource(R.string.island_group_visibility)) {
                        SwitchRow(Icons.Default.Visibility, TileBlue, R.string.island_always, R.string.island_always_desc, config.showAlways) { on -> set { it.copy(showAlways = on) } }
                        RowDivider()
                        if (!topOk) {
                            SwitchRow(Icons.Default.ExpandMore, TileClay, R.string.island_open_button, R.string.island_open_button_desc, config.openButton) { on -> set { it.copy(openButton = on) } }
                            RowDivider()
                        } else {
                            SwitchRow(Icons.Default.Lock, TileClay, R.string.island_lock, R.string.island_lock_desc, config.showOnLockScreen) { on -> set { it.copy(showOnLockScreen = on) } }
                            RowDivider()
                        }
                        SwitchRow(Icons.Default.OpenInFull, TileTeal, R.string.island_auto_expand, R.string.island_auto_expand_desc, config.autoExpand) { on -> set { it.copy(autoExpand = on) } }
                        RowDivider()
                        SwitchRow(Icons.Default.GraphicEq, TileRose, R.string.island_music_anim, null, config.musicAnimation) { on -> set { it.copy(musicAnimation = on) } }
                        RowDivider()
                        SwitchRow(Icons.Default.Fullscreen, TileOchre, R.string.island_fullscreen, R.string.island_fullscreen_desc, config.showInFullScreen) { on -> set { it.copy(showInFullScreen = on) } }
                        RowDivider()
                        SwitchRow(Icons.Default.ScreenRotation, TileSage, R.string.island_landscape, null, config.hideInLandscape) { on -> set { it.copy(hideInLandscape = on) } }
                        RowDivider()
                        SettingsRow(
                            Icons.Default.Block, TileGray, stringResource(R.string.island_hidden_apps), countText(config.hiddenApps.size, R.string.island_hidden_none),
                            onClick = { sheet = IslandSheet.HIDDEN_APPS },
                        )
                    }

                    SettingsGroup(stringResource(R.string.island_group_calls)) {
                        SwitchRow(Icons.Default.Call, TileSage, R.string.island_calls, R.string.island_calls_desc, config.callCard) { on -> set { it.copy(callCard = on) } }
                        if (config.callCard) {
                            RowDivider()
                            SwitchRow(Icons.Default.NotificationsOff, TileClay, R.string.island_hide_call, R.string.island_hide_call_desc, config.hideSystemCall) { on -> set { it.copy(hideSystemCall = on) } }
                            RowDivider()
                            SettingsRow(
                                Icons.Default.SwapHoriz, TileMauve, stringResource(R.string.island_swap_call),
                                if (config.swapCallApps.isEmpty()) stringResource(R.string.island_swap_call_desc) else countText(config.swapCallApps.size, R.string.island_swap_call_desc),
                                onClick = { sheet = IslandSheet.SWAP_APPS },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (explainTop) {
        AlertDialog(
            onDismissRequest = { explainTop = false },
            title = { Text(stringResource(R.string.island_top)) },
            text = { Text(stringResource(R.string.island_top_explain)) },
            confirmButton = {
                TextButton(onClick = {
                    explainTop = false
                    IslandControl.open(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text(stringResource(R.string.disclosure_continue)) }
            },
            dismissButton = { TextButton(onClick = { explainTop = false }) { Text(stringResource(R.string.disclosure_not_now)) } },
        )
    }

    when (sheet) {
        IslandSheet.CONTROLS -> ControlsSheet(config.menuControls, { list -> set { it.copy(menuControls = list) } }) { sheet = null }
        IslandSheet.SHORTCUTS -> ShortcutsSheet(config.menuShortcuts, { list -> set { it.copy(menuShortcuts = list) } }) { sheet = null }
        IslandSheet.WIDGETS -> WidgetsSheet(config.menuWidgets, { w ->
            set { c -> c.copy(menuWidgets = c.menuWidgets - w) }
            GlassWidgetStore(context).remove(w.id)
        }) { sheet = null }
        IslandSheet.MENU_APPS -> AppsSheet(
            R.string.island_menu_apps, config.menuApps.toSet(), IslandConfig.MAX_MENU_ITEMS,
            // Keeps the order they were picked in.
            { picked -> set { c -> c.copy(menuApps = c.menuApps.filter { it in picked } + picked.filter { it !in c.menuApps }) } },
        ) { sheet = null }
        IslandSheet.HIDDEN_APPS -> AppsSheet(R.string.island_hidden_apps, config.hiddenApps, null, { picked -> set { it.copy(hiddenApps = picked) } }) { sheet = null }
        IslandSheet.SWAP_APPS -> AppsSheet(R.string.island_swap_call, config.swapCallApps, null, { picked -> set { it.copy(swapCallApps = picked) } }) { sheet = null }
        null -> Unit
    }
}

// ---- Groups -----------------------------------------------------------------------------

@Composable
private fun MenuGroup(config: IslandConfig, set: ((IslandConfig) -> IslandConfig) -> Unit, open: (IslandSheet) -> Unit) {
    val context = LocalContext.current
    // The system's own contact picker: it hands over just the chosen number, no contacts permission.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { uri ->
            readContact(context, uri)?.let { picked ->
                set { c -> c.copy(menuContacts = (c.menuContacts.filter { it.number != picked.number } + picked).takeLast(IslandConfig.MAX_MENU_ITEMS)) }
            }
        }
    }
    SettingsGroup(stringResource(R.string.island_group_menu)) {
        SwitchRow(Icons.Default.GridView, TileBlue, R.string.island_menu, R.string.island_menu_desc, config.menuEnabled) { on -> set { it.copy(menuEnabled = on) } }
        if (!config.menuEnabled) return@SettingsGroup
        RowDivider()
        SettingsRow(
            Icons.Default.FlashOn, TileMauve, stringResource(R.string.island_menu_shortcuts), countText(config.menuShortcuts.size, R.string.island_menu_none),
            onClick = { open(IslandSheet.SHORTCUTS) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.Widgets, TileSage, stringResource(R.string.island_menu_widgets), countText(config.menuWidgets.size, R.string.island_menu_none),
            onClick = { open(IslandSheet.WIDGETS) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.Contacts, TileClay, stringResource(R.string.island_menu_contacts), countText(config.menuContacts.size, R.string.island_menu_none),
            onClick = { runCatching { picker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } },
            trailing = { Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary) },
            below = if (config.menuContacts.isEmpty()) null else {
                {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        config.menuContacts.forEach { contact ->
                            RemovableChip(contact.name) { set { c -> c.copy(menuContacts = c.menuContacts - contact) } }
                        }
                    }
                }
            },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.Apps, TileOchre, stringResource(R.string.island_menu_apps), countText(config.menuApps.size, R.string.island_menu_none),
            onClick = { open(IslandSheet.MENU_APPS) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.ToggleOn, TileTeal, stringResource(R.string.island_menu_controls), countText(config.menuControls.size, R.string.island_menu_none),
            onClick = { open(IslandSheet.CONTROLS) },
        )
    }
}

@Composable
private fun PositionGroup(config: IslandConfig, set: ((IslandConfig) -> IslandConfig) -> Unit) {
    val view = LocalView.current
    val context = LocalContext.current
    SettingsGroup(stringResource(R.string.island_group_position)) {
        SettingsRow(
            Icons.Default.AutoFixHigh, TileMauve, stringResource(R.string.island_fit), stringResource(R.string.island_fit_desc),
            onClick = {
                val fitted = fitToCamera(view, config)
                if (fitted != null) set { fitted }
                android.widget.Toast.makeText(context, if (fitted != null) R.string.island_fit_done else R.string.island_fit_none, android.widget.Toast.LENGTH_SHORT).show()
            },
        )
        RowDivider()
        SettingsRow(Icons.Default.CameraFront, TileBlue, stringResource(R.string.island_camera_position)) {
            // Left stays on the left, like the camera itself, also in Arabic.
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                ChoiceChips(IslandPosition.entries, { it == config.position }, {
                    stringResource(
                        when (it) {
                            IslandPosition.LEFT -> R.string.island_left
                            IslandPosition.CENTER -> R.string.island_center
                            IslandPosition.RIGHT -> R.string.island_right
                        },
                    )
                }) { p -> set { it.copy(position = p) } }
            }
        }
        RowDivider()
        SettingsRow(Icons.Default.SpaceBar, TileTeal, stringResource(R.string.island_notch), stringResource(R.string.island_notch_desc)) {
            ChoiceChips(IslandConfig.CAMERAS.toList(), { it == config.cameras }, { "$it" }) { n -> set { it.copy(cameras = n) } }
        }
        RowDivider()
        SliderRow(Icons.Default.SwapVert, TileSage, R.string.island_top_margin, config.topMargin, IslandConfig.TOP_MARGIN) { v -> set { it.copy(topMargin = v) } }
        if (config.position != IslandPosition.CENTER) {
            RowDivider()
            SliderRow(Icons.Default.SwapHoriz, TileClay, R.string.island_side_margin, config.sideMargin, IslandConfig.SIDE_MARGIN) { v -> set { it.copy(sideMargin = v) } }
        }
        RowDivider()
        SliderRow(Icons.Default.Height, TileOchre, R.string.island_height, config.height, IslandConfig.HEIGHT) { v -> set { it.copy(height = v) } }
    }
}

@Composable
private fun LookGroup(config: IslandConfig, set: ((IslandConfig) -> IslandConfig) -> Unit) {
    SettingsGroup(stringResource(R.string.island_group_look)) {
        ColorRow(Icons.Default.FormatColorText, TileBlue, R.string.island_title_color, config.titleColor) { c -> set { it.copy(titleColor = c) } }
        RowDivider()
        SwitchRow(Icons.Default.FlashOn, TileOchre, R.string.island_glow, R.string.island_glow_desc, config.glow) { on -> set { it.copy(glow = on) } }
        if (config.glow) {
            RowDivider()
            SliderRow(Icons.Default.LineWeight, TileSage, R.string.island_glow_width, config.glowWidth, IslandConfig.GLOW_WIDTH) { v -> set { it.copy(glowWidth = v) } }
            RowDivider()
            ColorRow(Icons.Default.Palette, TileMauve, R.string.island_glow_start, config.glowStart) { c -> set { it.copy(glowStart = c) } }
            RowDivider()
            ColorRow(Icons.Default.Palette, TileRose, R.string.island_glow_end, config.glowEnd) { c -> set { it.copy(glowEnd = c) } }
        }
    }
}

// ---- Live preview -----------------------------------------------------------------------

private enum class Demo(val label: Int) {
    NOTE(R.string.island_demo_note),
    MUSIC(R.string.island_demo_music),
    CALL(R.string.island_demo_call),
    CHARGING(R.string.island_demo_charging),
}

/** The top of a phone with the real island view on it. Tapping it opens and closes like the real one. */
@Composable
internal fun IslandPreview(config: IslandConfig) {
    val context = LocalContext.current
    var demo by rememberSaveable { mutableStateOf(Demo.NOTE) }
    val shape = SmoothCornerShape(24.dp)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(224.dp).clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF3B3F63), Color(0xFF5F6E8C), Color(0xFF9A8FA8))))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        AndroidView(
            factory = { ctx -> PreviewFrame(ctx, widthPx, config) },
            modifier = Modifier.fillMaxSize(),
            update = { frame ->
                frame.apply(config)
                frame.show(sample(context, demo))
            },
        )
        Row(
            Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).padding(3.dp),
        ) {
            Demo.entries.forEach { d ->
                Text(
                    stringResource(d.label),
                    color = if (d == demo) Color.Black else Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(CircleShape).background(if (d == demo) Color.White else Color.Transparent)
                        .clickable { demo = d }.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Hosts the island view for the preview: full width, buttons that only close it. */
private class PreviewFrame(context: Context, private val widthPx: Int, private var config: IslandConfig) : android.widget.FrameLayout(context) {
    private var shown: IslandItem? = null
    private val drawing = kotlinx.coroutines.MainScope()
    private val island: IslandView = IslandView(context, config, object : IslandView.Host {
        override fun screenWidth() = widthPx
        override fun resize(spanning: Boolean, height: Int) = Unit
        override fun open(item: IslandItem) = close()
        override fun dismiss(item: IslandItem) = close()
        override fun action(item: IslandItem, action: IslandItem.Action, reply: String?) = close()
        override fun answer(item: IslandItem.Call) = close()
        override fun decline(item: IslandItem.Call) = close()
        override fun media(key: String) = Unit
        override fun control(control: IslandControl) = false
        override fun app(packageName: String) = Unit
        override fun contact(contact: IslandContact) = Unit
        override fun typing(on: Boolean) = Unit
        override fun talk() = Unit
        override fun type() = Unit
        override fun stopTalking() = Unit
        override fun shortcuts(): List<Shortcut> {
            val repository = (context.applicationContext as? ShortcutAlterApp)?.container?.repository ?: return emptyList()
            return config.menuShortcuts.mapNotNull(repository::get)
        }
        override fun run(shortcut: Shortcut) = Unit
        override fun widget(widget: IslandWidget, show: (android.widget.RemoteViews) -> Unit) {
            drawing.launch { IslandController.renderWidget(context, widget)?.let(show) }
        }
    }).also { it.alwaysSpanning = true }

    init {
        addView(island, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        margin()
    }

    private fun close(): Unit = island.collapse()

    private fun margin() {
        // A 24 dp status bar, or as much as the capsule covers: the button always shows here.
        val top = IslandLogic.openButtonTop(config, maxOf(24, config.topMargin + config.height), IslandTopLayerService.isOn(context))
        island.openButtonOffset = top?.let { ((it - config.topMargin) * resources.displayMetrics.density).toInt() }
        val orb = IslandLogic.orbTop(config, maxOf(24, config.topMargin + config.height), IslandTopLayerService.isOn(context))
        island.orbOffset = orb?.let { ((it - config.topMargin) * resources.displayMetrics.density).toInt() }
        island.translationY = config.topMargin * resources.displayMetrics.density - island.pad
    }

    fun apply(new: IslandConfig) {
        if (new == config && shown != null) return
        config = new
        island.setConfig(new)
        island.steadyGlow()
        margin()
    }

    fun show(item: IslandItem) {
        if (item.id == shown?.id) return
        shown = item
        island.setItems(listOf(item), animate = shown != null)
        island.steadyGlow()
    }
}

private fun sample(context: Context, demo: Demo): IslandItem {
    val now = System.currentTimeMillis()
    val icon = IslandView.appIcon(context, context.packageName)
    val app = context.getString(R.string.app_name)
    return when (demo) {
        Demo.NOTE -> IslandItem.Note("demo-note", app, context.getString(R.string.island_sample_title), context.getString(R.string.island_sample_text), icon, now, null, emptyList(), true)
        Demo.MUSIC -> IslandItem.Media(NowPlaying.Info(context.getString(R.string.island_demo_song), app, true, 64_000, 212_000, null, true, app), now, null)
        Demo.CALL -> {
            val nothing = android.app.PendingIntent.getBroadcast(context, 0, Intent("com.shortcutalter.app.ISLAND_DEMO").setPackage(context.packageName), android.app.PendingIntent.FLAG_IMMUTABLE)
            IslandItem.Call("demo-call", app, context.getString(R.string.island_demo_caller), icon, nothing, nothing, null, now)
        }
        Demo.CHARGING -> IslandItem.Charging(82)
    }
}

// ---- Rows -------------------------------------------------------------------------------

@Composable
private fun SwitchRow(icon: ImageVector, color: Color, title: Int, desc: Int?, checked: Boolean, onChange: (Boolean) -> Unit) = SettingsRow(
    icon, color, stringResource(title), desc?.let { stringResource(it) },
    onClick = { onChange(!checked) },
    trailing = { Switch(checked = checked, onCheckedChange = onChange) },
)

@Composable
private fun AccessRow(icon: ImageVector, title: Int, granted: Boolean, onGrant: () -> Unit) = SettingsRow(
    if (granted) Icons.Default.Check else icon, if (granted) TileSage else TileRed, stringResource(title),
    stringResource(if (granted) R.string.settings_permission_granted else R.string.island_access_missing),
    onClick = if (granted) null else onGrant,
)

/** Says what the island is doing now, so a missing island explains itself. */
@Composable
private fun StatusRow(onFix: () -> Unit) {
    val status by produceState(IslandController.status()) {
        while (true) {
            value = IslandController.status()
            delay(1000)
        }
    }
    val broken = status == IslandController.Status.DISCONNECTED || status == IslandController.Status.NO_WINDOW
    val text = when (status) {
        IslandController.Status.DISCONNECTED -> R.string.island_status_disconnected
        IslandController.Status.NO_WINDOW -> R.string.island_status_no_window
        IslandController.Status.EMPTY -> R.string.island_status_empty
        IslandController.Status.HIDDEN -> R.string.island_status_hidden
        IslandController.Status.SHOWN -> R.string.island_status_shown
    }
    SettingsRow(
        Icons.Default.Info, if (broken) TileRed else TileSage, stringResource(R.string.island_status), stringResource(text),
        onClick = if (status == IslandController.Status.DISCONNECTED) onFix else null,
    )
}

@Composable
private fun SliderRow(icon: ImageVector, color: Color, title: Int, value: Int, range: IntRange, onChange: (Int) -> Unit) = SettingsRow(
    icon, color, stringResource(title),
    trailing = { Text("$value", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) },
) {
    Slider(value = value.toFloat(), onValueChange = { v -> v.roundToInt().let { if (it != value) onChange(it) } }, valueRange = range.first.toFloat()..range.last.toFloat())
}

private val Swatches = listOf(
    0xFFFFFFFF, 0xFF7B61FF, 0xFF4F7BFF, 0xFF3EC6FF, 0xFF34C7A5, 0xFF34C759, 0xFFFFD60A, 0xFFFFA94D, 0xFFFF6B5E, 0xFFFF5FA2,
).map { it.toInt() }

/** Ready colours, and a hue bar for anything in between. */
@Composable
private fun ColorRow(icon: ImageVector, tile: Color, title: Int, value: Int, onChange: (Int) -> Unit) = SettingsRow(
    icon, tile, stringResource(title),
    trailing = { Box(Modifier.size(24.dp).clip(CircleShape).background(Color(value)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)) },
) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Swatches.forEach { c ->
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable { onChange(c) },
                contentAlignment = Alignment.Center,
            ) { if (c == value) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp)) }
        }
    }
    Spacer(Modifier.height(10.dp))
    val pick = { x: Float, width: Int -> onChange(Color.hsv((x / width).coerceIn(0f, 1f) * 359f, 0.7f, 1f).toArgb()) }
    Box(
        Modifier.fillMaxWidth().height(22.dp).clip(CircleShape)
            .background(Brush.horizontalGradient((0..6).map { Color.hsv(it * 59.8f, 0.7f, 1f) }))
            .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width) } },
    )
}

@Composable
private fun RemovableChip(text: String, onRemove: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Close, stringResource(R.string.common_remove), modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun countText(count: Int, none: Int): String = if (count == 0) stringResource(none) else stringResource(R.string.island_count, count)

// ---- Pickers ----------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickSheet(title: Int, note: String?, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.island_done)) }
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun CheckRow(leading: @Composable () -> Unit, title: String, subtitle: String?, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(SmoothCornerShape(14.dp)).clickable(enabled = enabled, onClick = onToggle).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled)
    }
}

@Composable
private fun ControlsSheet(picked: List<String>, onChange: (List<String>) -> Unit, onDismiss: () -> Unit) {
    PickSheet(R.string.island_menu_controls, stringResource(R.string.island_controls_note), onDismiss) {
        LazyColumn(Modifier.heightIn(max = 520.dp)) {
            items(IslandControl.entries, key = { it.name }) { c ->
                CheckRow(
                    leading = {
                        Box(Modifier.size(36.dp).clip(SmoothCornerShape(10.dp)).background(TileGray), contentAlignment = Alignment.Center) {
                            Icon(androidx.compose.ui.res.painterResource(c.icon), null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    },
                    title = stringResource(c.label),
                    subtitle = if (c.opensSystem) stringResource(R.string.island_opens_system) else null,
                    checked = c.name in picked, enabled = true,
                ) { onChange(if (c.name in picked) picked - c.name else picked + c.name) }
            }
        }
    }
}

@Composable
private fun ShortcutsSheet(picked: List<String>, onChange: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { (context.applicationContext as? ShortcutAlterApp)?.container?.repository }
    val shortcuts = repository?.shortcuts?.collectAsStateWithLifecycle()?.value.orEmpty()
    // Deleted shortcuts drop out here, so they don't use up a place.
    val alive = picked.filter { id -> shortcuts.any { it.id == id } }
    PickSheet(R.string.island_menu_shortcuts, stringResource(R.string.island_max, IslandConfig.MAX_MENU_ITEMS), onDismiss) {
        if (shortcuts.isEmpty()) Text(stringResource(R.string.island_shortcuts_empty), Modifier.padding(vertical = 32.dp))
        LazyColumn(Modifier.heightIn(max = 520.dp)) {
            items(shortcuts, key = { it.id }) { s ->
                val on = s.id in alive
                CheckRow(
                    leading = {
                        Box(Modifier.size(36.dp).clip(SmoothCornerShape(10.dp)).background(Color(s.color)), contentAlignment = Alignment.Center) {
                            val icon = ShortcutIcons.drawableFor(s.glyph)
                            if (icon != null) Icon(androidx.compose.ui.res.painterResource(icon), null, tint = Color.White, modifier = Modifier.size(20.dp)) else Text(s.glyph)
                        }
                    },
                    title = s.name, subtitle = null, checked = on, enabled = on || alive.size < IslandConfig.MAX_MENU_ITEMS,
                ) { onChange(if (on) alive - s.id else alive + s.id) }
            }
        }
    }
}

/** The widgets on the island's page (tap to change, X to remove), then every kind to add. */
@Composable
private fun WidgetsSheet(widgets: List<IslandWidget>, onRemove: (IslandWidget) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    PickSheet(R.string.island_menu_widgets, stringResource(R.string.island_max, IslandConfig.MAX_WIDGETS), onDismiss) {
        LazyColumn(Modifier.heightIn(max = 520.dp)) {
            items(widgets, key = { "on${it.id}" }) { w ->
                val kind = GlassWidgetKind.entries.firstOrNull { it.name == w.kind }
                Row(
                    Modifier.fillMaxWidth().clip(SmoothCornerShape(14.dp))
                        .clickable { context.startActivity(GlassWidgetConfigActivity.islandIntent(context, w.id)) }.padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(kind?.let { stringResource(it.nameRes()) } ?: w.kind, style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.island_widget_change), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRemove(w) }) { Icon(Icons.Default.Close, stringResource(R.string.common_remove)) }
                }
            }
            if (widgets.size < IslandConfig.MAX_WIDGETS) {
                items(GlassWidgetKind.entries, key = { "add${it.name}" }) { kind ->
                    Row(
                        Modifier.fillMaxWidth().clip(SmoothCornerShape(14.dp)).clickable {
                            context.startActivity(
                                GlassWidgetConfigActivity.draftIntent(context, WidgetDesigns.of(kind).first()).putExtra(GlassWidgetConfigActivity.EXTRA_FOR_ISLAND, true),
                            )
                        }.padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(kind.nameRes()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppsSheet(title: Int, picked: Set<String>, max: Int?, onChange: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<Triple<String, String, ImageBitmap?>>?>(null) {
        value = withContext(Dispatchers.Default) {
            InstalledApps.load(context).map { Triple(it.packageName, it.label, IslandView.appIcon(context, it.packageName)?.asImageBitmap()) }
        }
    }
    var query by remember { mutableStateOf("") }
    PickSheet(title, max?.let { stringResource(R.string.island_max, it) }, onDismiss) {
        com.shortcutalter.app.ui.picker.GlassSearchField(query, stringResource(R.string.app_picker_search_placeholder)) { query = it }
        Spacer(Modifier.height(8.dp))
        val loaded = apps
        if (loaded == null) {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(loaded.filter { it.second.contains(query.trim(), ignoreCase = true) }, key = { it.first }) { (pkg, label, icon) ->
                    val on = pkg in picked
                    CheckRow(
                        leading = { if (icon != null) Image(icon, null, Modifier.size(36.dp)) else Spacer(Modifier.size(36.dp)) },
                        title = label, subtitle = null, checked = on,
                        enabled = on || max == null || picked.size < max,
                    ) { onChange(if (on) picked - pkg else picked + pkg) }
                }
            }
        }
    }
}

// ---- System lookups ---------------------------------------------------------------------

private fun unrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: false

private fun appInfo(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

private fun readContact(context: Context, uri: Uri): IslandContact? = runCatching {
    val columns = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
    context.contentResolver.query(uri, columns, null, null, null)?.use { c ->
        if (c.moveToFirst()) IslandContact(c.getString(0).orEmpty(), c.getString(1).orEmpty()).takeIf { it.number.isNotBlank() } else null
    }
}.getOrNull()

/** [config] moved onto this phone's camera, or null when Android reports no cutout (older phones). */
private fun fitToCamera(view: View, config: IslandConfig): IslandConfig? {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P) return null
    val rect = view.rootWindowInsets?.displayCutout?.boundingRects?.minByOrNull { it.top } ?: return null
    // The phone's own density: this page may be drawn at another one (UiScale), the island never is.
    val density = view.context.applicationContext.resources.displayMetrics.density
    fun dp(px: Int) = (px / density).roundToInt()
    return IslandLogic.fitToCutout(config, dp(rect.left), dp(rect.top), dp(rect.right), dp(rect.bottom), dp(view.rootView.width))
}
