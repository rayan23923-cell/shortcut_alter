package com.shortcutalter.app.themes

import androidx.compose.foundation.background
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.theme.AppFonts
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.shortcutalter.app.ui.theme.ScaledActivity

/** Wamid themes: pick a look, choose which parts to apply, undo; plus system text size and
 * themed home-screen icons. */
class ThemesActivity : ScaledActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) {
                ThemesScreen {
                    TopAppBar(
                        title = { Text(stringResource(R.string.themes_title)) },
                        navigationIcon = { IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) } },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    )
                }
            }
        }
    }
}

/** Also the Themes page of the Studio tab, which passes its own [header]. */
@Composable
fun ThemesScreen(header: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arabic = Locale.getDefault().language == "ar"
    var tick by remember { mutableIntStateOf(0) }
    val active = remember(tick) { ThemeApplier.activeKey(context) }
    var applying by remember { mutableStateOf<WamidTheme?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pickingIcon by remember { mutableStateOf(false) }
    // Android asks the user to confirm each placed widget, so several icons are offered one
    // after another: the next request goes out when the launcher's dialog closes (resume).
    var pinQueue by remember { mutableStateOf(emptyList<String>()) }
    var pinTotal by remember { mutableIntStateOf(0) }
    var waitingForDialog by remember { mutableStateOf(false) }
    val pinNext: () -> Unit = {
        val next = pinQueue.firstOrNull()
        if (next != null) {
            pinQueue = pinQueue.drop(1)
            val step = pinTotal - pinQueue.size
            if (pinTotal > 1) {
                Toast.makeText(context, context.getString(R.string.themes_icons_progress, step, pinTotal), Toast.LENGTH_SHORT).show()
            }
            waitingForDialog = ThemedIconWidget.requestPin(context, next)
            if (!waitingForDialog) pinQueue = emptyList()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingForDialog) {
                waitingForDialog = false
                if (pinQueue.isNotEmpty()) scope.launch { delay(450); pinNext() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val sampleApps by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            runCatching {
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .map { it.activityInfo.packageName }.filter { it != context.packageName }.distinct().take(4)
            }.getOrDefault(emptyList())
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = header,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = com.shortcutalter.app.ui.theme.LocalBarRoom.current),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.themes_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WamidThemes.all.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { theme ->
                        ThemeCard(theme, if (arabic) theme.nameAr else theme.nameEn, theme.key == active, sampleApps, Modifier.weight(1f)) { applying = theme }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (ThemeApplier.canUndo(context) || tick >= 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ThemeApplier.canUndo(context)) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { ThemeApplier.undo(context) }
                                tick++
                                Toast.makeText(context, R.string.themes_undone, Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(stringResource(R.string.themes_undo)) }
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { ThemeApplier.resetWallpaper(context) }
                            Toast.makeText(context, if (ok) R.string.themes_wallpaper_reset else R.string.themes_failed, Toast.LENGTH_SHORT).show()
                        }
                    }) { Text(stringResource(R.string.themes_default_wallpaper)) }
                }
            }
            FontScaleCard(tick) { tick++ }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.themes_icons_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.themes_icons_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { pickingIcon = true }) { Text(stringResource(R.string.themes_icons_add)) }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.themes_system_font_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.themes_system_font_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text(stringResource(R.string.themes_open_display)) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    applying?.let { theme ->
        ApplyDialog(theme, if (arabic) theme.nameAr else theme.nameEn, busy, onDismiss = { if (!busy) applying = null }) { parts ->
            if (parts.fontScale && !ThemeApplier.canWriteSystemSettings(context)) {
                context.startActivity(ThemeApplier.writeSettingsIntent(context))
                Toast.makeText(context, R.string.themes_need_write_settings, Toast.LENGTH_LONG).show()
                return@ApplyDialog
            }
            busy = true
            scope.launch {
                val failed = withContext(Dispatchers.IO) { ThemeApplier.apply(context, theme, parts) }
                busy = false
                applying = null
                tick++
                Toast.makeText(context, if (failed.isEmpty()) R.string.themes_applied else R.string.themes_partly_applied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (pickingIcon) {
        val style = ThemeApplier.activeIconStyle(context) ?: WamidThemes.all.first().icon
        ThemedIconPicker(
            style = style,
            onAdd = { pkgs ->
                pickingIcon = false
                if (!ThemedIconWidget.isPinSupported(context)) {
                    Toast.makeText(context, R.string.themes_pin_unsupported, Toast.LENGTH_LONG).show()
                } else {
                    pinTotal = pkgs.size
                    pinQueue = pkgs
                    pinNext()
                }
            },
            onDismiss = { pickingIcon = false },
        )
    }
}

@Composable
private fun ThemeCard(theme: WamidTheme, name: String, active: Boolean, apps: List<String>, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val wall by produceState<ImageBitmap?>(null, theme.key) {
        value = withContext(Dispatchers.Default) { ThemeArt.wallpaper(theme, 270, 480).asImageBitmap() }
    }
    val icons by produceState(emptyList<ImageBitmap>(), theme.key, apps) {
        value = withContext(Dispatchers.Default) { apps.mapNotNull { ThemeArt.themedIcon(context, it, theme.icon, 96)?.asImageBitmap() } }
    }
    val family = remember(theme.appFont) { AppFonts.family(theme.appFont) }
    val shape = SmoothCornerShape(22.dp)
    Column(
        modifier.clip(shape)
            .border(if (active) 2.dp else 1.dp, if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.62f)) {
            wall?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("٩:٤١", color = Color.White, fontSize = 30.sp, fontFamily = family, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    icons.forEach { Image(it, null, Modifier.size(28.dp)) }
                }
            }
            if (active) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(10.dp).size(24.dp).clip(SmoothCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
            }
        }
        Text(
            name,
            fontFamily = family,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ApplyDialog(theme: WamidTheme, name: String, busy: Boolean, onDismiss: () -> Unit, onApply: (ThemeParts) -> Unit) {
    var parts by remember(theme.key) { mutableStateOf(ThemeParts(fontScale = theme.fontScale != 1f)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.themes_apply_title, name)) },
        text = {
            Column {
                PartRow(R.string.themes_part_wallpaper, parts.wallpaper) { parts = parts.copy(wallpaper = it) }
                PartRow(R.string.themes_part_lock, parts.lockScreen) { parts = parts.copy(lockScreen = it) }
                PartRow(R.string.themes_part_app, parts.app) { parts = parts.copy(app = it) }
                PartRow(R.string.themes_part_widgets, parts.widgets) { parts = parts.copy(widgets = it) }
                PartRow(R.string.themes_part_icons, parts.icons) { parts = parts.copy(icons = it) }
                PartRow(R.string.themes_part_font_scale, parts.fontScale) { parts = parts.copy(fontScale = it) }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.themes_apply_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(enabled = !busy, onClick = { onApply(parts) }) { Text(stringResource(if (busy) R.string.themes_applying else R.string.themes_apply)) } },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun PartRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** System-wide text size, with a live sample. */
@Composable
private fun FontScaleCard(tick: Int, onApplied: () -> Unit) {
    val context = LocalContext.current
    val current = remember(tick) { ThemeApplier.systemFontScale(context) }
    var scale by remember(tick) { mutableFloatStateOf(current) }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.themes_font_scale_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.themes_font_scale_sample),
                fontSize = (15 * scale / current.coerceAtLeast(0.5f)).sp,
            )
            Slider(value = scale, onValueChange = { scale = (Math.round(it * 20) / 20f) }, valueRange = 0.85f..1.3f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${Math.round(scale * 100)}%", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Button(onClick = {
                    if (!ThemeApplier.canWriteSystemSettings(context)) {
                        context.startActivity(ThemeApplier.writeSettingsIntent(context))
                        Toast.makeText(context, R.string.themes_need_write_settings, Toast.LENGTH_LONG).show()
                    } else if (ThemeApplier.setSystemFontScale(context, scale)) {
                        onApplied()
                    } else {
                        Toast.makeText(context, R.string.themes_failed, Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(R.string.themes_apply)) }
            }
        }
    }
}
