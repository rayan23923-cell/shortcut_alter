@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.shortcutalter.app.ui.wallpapers

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.FilterChip
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.lockscreen.LockIconAction
import com.shortcutalter.app.lockscreen.LockIconsNotification
import com.shortcutalter.app.lockscreen.LockIconsStore
import com.shortcutalter.app.themes.ThemeApplier
import com.shortcutalter.app.themes.ThemeArt
import com.shortcutalter.app.themes.WamidTheme
import com.shortcutalter.app.themes.WamidThemes
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.wallpapers.LockText
import com.shortcutalter.app.wallpapers.LockTextPosition
import com.shortcutalter.app.wallpapers.OnlineWallpaper
import com.shortcutalter.app.wallpapers.PictureOfTheDay
import com.shortcutalter.app.wallpapers.WallTarget
import com.shortcutalter.app.wallpapers.WallpaperSetter
import com.shortcutalter.app.wallpapers.WamidCollection
import com.shortcutalter.app.wallpapers.RibbedGlass
import com.shortcutalter.app.wallpapers.ThumbLoader
import com.shortcutalter.app.widget.glass.WidgetFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Something the user picked to preview: ribbed glass, a generated theme wallpaper, an online one, or a photo. */
private sealed interface Pick {
    data class Generated(val theme: WamidTheme) : Pick
    data class Ribbed(val glass: RibbedGlass) : Pick
    data class Online(val wallpaper: OnlineWallpaper) : Pick
    data class Photo(val uri: Uri) : Pick
}

/**
 * The Design tab's Wallpapers page (generated in the theme colours, Wamid's own collection
 * read from GitHub through a free CDN, Wikipedia's picture of the day, or the user's own
 * photos) and, with [lock], its Lock screen page (a wallpaper with your own text drawn in,
 * and a row of lock-screen icons).
 */
@Composable
fun WallpapersScreen(lock: Boolean, onOpenLock: () -> Unit, header: @Composable () -> Unit) {
    // A wallpaper sent from the gallery to the lock-screen designer.
    var lockBase by remember { mutableStateOf<Pick?>(null) }
    Scaffold(containerColor = Color.Transparent, topBar = header) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (lock) {
                LockPane(lockBase, onBaseChange = { lockBase = it })
            } else {
                WallpapersPane(onDesignLock = { lockBase = it; onOpenLock() })
            }
        }
    }
}

// ---------------------------------------------------------------- wallpapers

@Composable
private fun WallpapersPane(onDesignLock: (Pick) -> Unit) {
    val context = LocalContext.current
    val arabic = Locale.getDefault().language == "ar"
    var preview by remember { mutableStateOf<Pick?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val collection by produceState<List<OnlineWallpaper>?>(null, reload) {
        value = WamidCollection.load(context, arabic, force = reload > 0)
    }
    val daily by produceState<List<OnlineWallpaper>?>(null) { value = PictureOfTheDay.recent(context) }
    var category by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) preview = Pick.Photo(uri)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Default.PhotoLibrary, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.wall_from_photos))
            }
            val scope = rememberCoroutineScope()
            OutlinedButton(onClick = {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { ThemeApplier.resetWallpaper(context) }
                    Toast.makeText(context, if (ok) R.string.themes_wallpaper_reset else R.string.themes_failed, Toast.LENGTH_SHORT).show()
                }
            }) { Text(stringResource(R.string.themes_default_wallpaper)) }
        }

        SectionTitle(stringResource(R.string.wall_ribbed), stringResource(R.string.wall_generated_desc))
        RibbedGlass.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { glass ->
                    val art by produceState<ImageBitmap?>(null, glass) {
                        value = withContext(Dispatchers.Default) { glass.draw(360, 520).asImageBitmap() }
                    }
                    val name = stringResource(glass.label)
                    Box(
                        Modifier.weight(1f).aspectRatio(9f / 13f).clip(SmoothCornerShape(28.dp)).background(Color(glass.base))
                            .clickable(onClickLabel = name) { preview = Pick.Ribbed(glass) },
                    ) {
                        art?.let { Image(it, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
        }

        SectionTitle(stringResource(R.string.wall_generated), stringResource(R.string.wall_generated_desc))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WamidThemes.all.forEach { theme ->
                val art by produceState<ImageBitmap?>(null, theme.key) {
                    value = withContext(Dispatchers.Default) { ThemeArt.wallpaper(theme, 216, 468).asImageBitmap() }
                }
                Thumb(Modifier.width(96.dp), if (arabic) theme.nameAr else theme.nameEn, onClick = { preview = Pick.Generated(theme) }) {
                    art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.wall_collection), stringResource(R.string.wall_collection_desc)) }
            IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, stringResource(R.string.wall_refresh)) }
        }
        val items = collection
        when {
            items == null -> Loading()
            items.isEmpty() -> Text(stringResource(R.string.wall_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val categories = items.map { it.category }.distinct()
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text(stringResource(R.string.wall_all)) })
                    categories.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                items.filter { category == null || it.category == category }.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { w ->
                            Thumb(Modifier.weight(1f), null, background = Color(w.color), onClick = { preview = Pick.Online(w) }) {
                                NetImage(w.thumbUrl)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        SectionTitle(stringResource(R.string.wall_daily), stringResource(R.string.wall_daily_desc))
        val days = daily
        when {
            days == null -> Loading()
            days.isEmpty() -> Text(stringResource(R.string.wall_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                days.forEach { w ->
                    Thumb(Modifier.width(110.dp), w.category, onClick = { preview = Pick.Online(w) }) {
                        NetImage(w.thumbUrl)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    preview?.let { pick ->
        PreviewDialog(pick, onDismiss = { preview = null }, onDesignLock = { preview = null; onDesignLock(pick) })
    }
}

/** A network image loaded by [ThumbLoader] (own User-Agent, retry, disk cache). */
@Composable
private fun NetImage(url: String, maxSide: Int = 480) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, url) {
        value = ThumbLoader.load(context, url, maxSide)?.asImageBitmap()
    }
    bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
}

@Composable
private fun SectionTitle(title: String, subtitle: String?) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Loading() {
    com.shortcutalter.app.ui.theme.SkeletonGrid(rows = 2)
}

@Composable
private fun Thumb(
    modifier: Modifier,
    label: String?,
    background: Color = Color(0x22000000),
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = SmoothCornerShape(16.dp)
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(9f / 19.5f).clip(shape).background(background)
                .border(1.dp, Color.White.copy(alpha = 0.18f), shape).clickable(onClick = onClick),
        ) { content() }
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Loads the full-size bitmap for a pick (blocking work happens off the main thread). */
private suspend fun loadFull(context: android.content.Context, pick: Pick): Bitmap? = when (pick) {
    is Pick.Generated -> withContext(Dispatchers.Default) {
        val (w, h) = WallpaperSetter.screenSize(context)
        ThemeArt.wallpaper(pick.theme, w, h)
    }
    is Pick.Ribbed -> withContext(Dispatchers.Default) {
        val (w, h) = WallpaperSetter.screenSize(context)
        pick.glass.draw(w, h)
    }
    is Pick.Online -> WallpaperSetter.download(context, pick.wallpaper)
    is Pick.Photo -> WallpaperSetter.decodeUri(context, pick.uri)
}

@Composable
private fun PreviewDialog(pick: Pick, onDismiss: () -> Unit, onDesignLock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val generated by produceState<ImageBitmap?>(null, pick) {
        value = when (pick) {
            is Pick.Generated -> withContext(Dispatchers.Default) { ThemeArt.wallpaper(pick.theme, 540, 1170).asImageBitmap() }
            is Pick.Ribbed -> withContext(Dispatchers.Default) { pick.glass.draw(540, 1170).asImageBitmap() }
            is Pick.Photo -> WallpaperSetter.decodeUri(context, pick.uri)?.asImageBitmap()
            is Pick.Online -> null
        }
    }
    val apply: (WallTarget) -> Unit = { target ->
        busy = true
        scope.launch {
            val bmp = loadFull(context, pick)
            val ok = bmp != null && withContext(Dispatchers.IO) { WallpaperSetter.set(context, bmp, target) }
            busy = false
            Toast.makeText(context, if (ok) R.string.wall_applied else R.string.wall_failed, Toast.LENGTH_SHORT).show()
            if (ok) onDismiss()
        }
    }
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            when (pick) {
                is Pick.Online -> NetImage(pick.wallpaper.thumbUrl)
                else -> generated?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            if (pick is Pick.Online) {
                // The sharper image replaces the thumbnail once it's in.
                NetImage(pick.wallpaper.sizedUrl ?: pick.wallpaper.imageUrl, maxSide = 2400)
            }
            Column(Modifier.align(Alignment.TopCenter).padding(top = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("٩:٤١", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light)
                Text(stringResource(R.string.wall_preview_date), color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp)
            }
            IconButton(onClick = { if (!busy) onDismiss() }, modifier = Modifier.align(Alignment.TopStart).padding(top = 36.dp, start = 8.dp)) {
                Icon(Icons.Default.Close, stringResource(R.string.common_cancel), tint = Color.White)
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (pick is Pick.Online && (pick.wallpaper.author.isNotBlank() || pick.wallpaper.license.isNotBlank())) {
                    Text(
                        listOf(pick.wallpaper.title, pick.wallpaper.author, pick.wallpaper.license).filter { it.isNotBlank() }.joinToString(" · "),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.wall_applying), color = Color.White)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { apply(WallTarget.HOME) }, Modifier.weight(1f)) { Text(stringResource(R.string.wall_set_home), maxLines = 1) }
                        Button(onClick = { apply(WallTarget.LOCK) }, Modifier.weight(1f)) { Text(stringResource(R.string.wall_set_lock), maxLines = 1) }
                        Button(onClick = { apply(WallTarget.BOTH) }, Modifier.weight(1f)) { Text(stringResource(R.string.wall_set_both), maxLines = 1) }
                    }
                    OutlinedButton(onClick = onDesignLock, Modifier.fillMaxWidth()) { Text(stringResource(R.string.wall_design_lock), color = Color.White) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- lock screen

@Composable
private fun LockPane(base: Pick?, onBaseChange: (Pick) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LockTextCard(base, onBaseChange)
        LockIconsCard()
        SystemLockCard()
        Spacer(Modifier.height(24.dp))
    }
}

private val phrases = listOf("الحمدلله", "سبحان الله وبحمده", "لا إله إلا الله", "أستغفر الله", "توكلت على الله", "ما شاء الله", "اللهم صل على محمد")
private val textColors = listOf(0xFFFFFFFF, 0xFFE8C987, 0xFFDFF3E6, 0xFFB4D8FF, 0xFFFFD1E0, 0xFF111111).map { it.toInt() }

@Composable
private fun LockTextCard(base: Pick?, onBaseChange: (Pick) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arabic = Locale.getDefault().language == "ar"
    var text by remember { mutableStateOf("الحمدلله") }
    var fontKey by remember { mutableStateOf("aref_ruqaa") }
    var color by remember { mutableIntStateOf(textColors.first()) }
    var size by remember { mutableFloatStateOf(0.09f) }
    var position by remember { mutableStateOf(LockTextPosition.BOTTOM) }
    var busy by remember { mutableStateOf(false) }
    val chosen = base ?: Pick.Generated(WamidThemes.byKey(ThemeApplier.activeKey(context)) ?: WamidThemes.all.first())
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onBaseChange(Pick.Photo(uri)) }
    val baseArt by produceState<ImageBitmap?>(null, chosen) {
        value = when (chosen) {
            is Pick.Generated -> withContext(Dispatchers.Default) { ThemeArt.wallpaper(chosen.theme, 360, 780).asImageBitmap() }
            is Pick.Ribbed -> withContext(Dispatchers.Default) { chosen.glass.draw(360, 780).asImageBitmap() }
            is Pick.Photo -> WallpaperSetter.decodeUri(context, chosen.uri)?.asImageBitmap()
            is Pick.Online -> null
        }
    }
    val font = WidgetFonts.byKey(fontKey)
    val family = remember(fontKey) { FontFamily(WidgetFonts.typeface(context, font)) }

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(stringResource(R.string.lock_text_title), stringResource(R.string.lock_text_desc))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live preview, same proportions as a phone.
                val shape = SmoothCornerShape(18.dp)
                Box(Modifier.width(132.dp).aspectRatio(9f / 19.5f).clip(shape).background(Color(0xFF202024)).border(1.dp, Color.White.copy(alpha = 0.2f), shape)) {
                    if (chosen is Pick.Online) {
                        NetImage(chosen.wallpaper.thumbUrl)
                    } else {
                        baseArt?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    Text("٩:٤١", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp))
                    Box(Modifier.fillMaxSize()) {
                        Text(
                            text,
                            color = Color(color),
                            fontFamily = family,
                            fontSize = (132 * size * 1.05f).sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().align(
                                when (position) {
                                    LockTextPosition.TOP -> Alignment.TopCenter
                                    LockTextPosition.MIDDLE -> Alignment.Center
                                    LockTextPosition.BOTTOM -> Alignment.BottomCenter
                                },
                            ).padding(
                                top = if (position == LockTextPosition.TOP) 82.dp else 0.dp,
                                bottom = if (position == LockTextPosition.BOTTOM) 46.dp else 0.dp,
                            ),
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.lock_text_background), style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(stringResource(R.string.wall_from_photos), maxLines = 1)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WamidThemes.all.forEach { t ->
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(Color(t.wall[1]))
                                    .border(if ((chosen as? Pick.Generated)?.theme == t) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    .clickable { onBaseChange(Pick.Generated(t)) },
                            )
                        }
                    }
                    Text(stringResource(R.string.lock_text_position), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LockTextPosition.entries.forEach { p ->
                            FilterChip(
                                selected = position == p,
                                onClick = { position = p },
                                label = {
                                    Text(stringResource(when (p) {
                                        LockTextPosition.TOP -> R.string.lock_pos_top
                                        LockTextPosition.MIDDLE -> R.string.lock_pos_middle
                                        LockTextPosition.BOTTOM -> R.string.lock_pos_bottom
                                    }), maxLines = 1)
                                },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(value = text, onValueChange = { text = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.lock_text_field)) })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                phrases.forEach { p -> FilterChip(selected = text == p, onClick = { text = p }, label = { Text(p) }) }
            }
            Text(stringResource(R.string.lock_text_font), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WidgetFonts.all.forEach { f ->
                    val fam = remember(f.key) { FontFamily(WidgetFonts.typeface(context, f)) }
                    FilterChip(selected = fontKey == f.key, onClick = { fontKey = f.key }, label = { Text(if (arabic) f.nameAr else f.nameEn, fontFamily = fam) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                textColors.forEach { c ->
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(Color(c))
                            .border(if (color == c) 2.dp else 1.dp, if (color == c) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                            .clickable { color = c },
                    )
                }
            }
            Text(stringResource(R.string.lock_text_size), style = MaterialTheme.typography.labelLarge)
            Slider(value = size, onValueChange = { size = it }, valueRange = 0.05f..0.16f)
            Button(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    val bmp = loadFull(context, chosen)
                    val ok = bmp != null && withContext(Dispatchers.IO) {
                        val (w, h) = WallpaperSetter.screenSize(context)
                        val composed = WallpaperSetter.withLockText(
                            WallpaperSetter.cover(bmp, w, h),
                            LockText(text, WidgetFonts.typeface(context, font), color, size, position),
                        )
                        WallpaperSetter.set(context, composed, WallTarget.LOCK)
                    }
                    busy = false
                    Toast.makeText(context, if (ok) R.string.wall_applied else R.string.wall_failed, Toast.LENGTH_SHORT).show()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(if (busy) R.string.wall_applying else R.string.lock_text_apply)) }
        }
    }
}

@Composable
private fun LockIconsCard() {
    val context = LocalContext.current
    val store = remember { LockIconsStore(context) }
    var enabled by remember { mutableStateOf(store.enabled) }
    var slots by remember { mutableStateOf(store.slots) }
    var adding by remember { mutableStateOf(false) }
    val shortcuts = (context.applicationContext as ShortcutAlterApp).container.repository.shortcuts.value
    val style = remember { ThemeApplier.activeIconStyle(context) ?: LockIconsNotification.DEFAULT_STYLE }

    val save: (Boolean, List<String>) -> Unit = { on, list ->
        store.enabled = on
        store.slots = list
        enabled = on
        slots = list
        LockIconsNotification.refresh(context)
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) save(true, slots) else Toast.makeText(context, R.string.lock_icons_need_notifications, Toast.LENGTH_LONG).show()
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.lock_icons_title), stringResource(R.string.lock_icons_desc)) }
                Switch(checked = enabled, onCheckedChange = { on ->
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        save(on, slots)
                    }
                })
            }
            // Preview row, drawn exactly like the notification.
            Row(Modifier.fillMaxWidth().clip(SmoothCornerShape(18.dp)).background(Color(0xFF1E1E22)).padding(10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                slots.forEach { slot ->
                    val glyph = if (slot.startsWith(LockIconsStore.SHORTCUT_PREFIX)) R.drawable.glyph_bolt
                    else LockIconAction.entries.firstOrNull { it.name == slot }?.glyph ?: R.drawable.glyph_bolt
                    val bmp = remember(slot, style) { LockIconsNotification.plate(context, glyph, style, 120).asImageBitmap() }
                    Image(bmp, null, Modifier.size(40.dp))
                }
            }
            slots.forEachIndexed { index, slot ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(slotLabel(context, slot, shortcuts), Modifier.weight(1f))
                    IconButton(onClick = { save(enabled, slots.filterIndexed { i, _ -> i != index }) }) {
                        Icon(Icons.Default.Close, stringResource(R.string.lock_icons_remove))
                    }
                }
            }
            if (slots.size < LockIconsStore.MAX) {
                OutlinedButton(onClick = { adding = true }) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.lock_icons_add))
                }
            }
            Text(stringResource(R.string.lock_icons_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (enabled) {
                Text(stringResource(R.string.lock_icons_hidden_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(LockIconsNotification.channelSettingsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text(stringResource(R.string.lock_icons_open_settings)) }
            }
        }
    }

    if (adding) {
        val options = LockIconAction.entries.map { it.name }.filter { it !in slots } +
            shortcuts.map { LockIconsStore.SHORTCUT_PREFIX + it.id }.filter { it !in slots }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.lock_icons_add)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { option ->
                        Text(
                            slotLabel(context, option, shortcuts),
                            Modifier.fillMaxWidth().clickable { adding = false; save(enabled, slots + option) }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

private fun slotLabel(context: android.content.Context, slot: String, shortcuts: List<com.shortcutalter.core.model.Shortcut>): String {
    if (slot.startsWith(LockIconsStore.SHORTCUT_PREFIX)) {
        val id = slot.removePrefix(LockIconsStore.SHORTCUT_PREFIX)
        return "⚡ " + (shortcuts.firstOrNull { it.id == id }?.name ?: id)
    }
    return LockIconAction.entries.firstOrNull { it.name == slot }?.let { context.getString(it.label) } ?: slot
}

@Composable
private fun SystemLockCard() {
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(stringResource(R.string.lock_system_title), stringResource(R.string.lock_system_desc))
            OutlinedButton(onClick = {
                val candidates = listOf(
                    Intent("android.settings.LOCK_SCREEN_SETTINGS"),
                    Intent(Settings.ACTION_SECURITY_SETTINGS),
                    Intent(Settings.ACTION_DISPLAY_SETTINGS),
                )
                val opened = candidates.any { intent ->
                    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
                }
                if (!opened) Toast.makeText(context, R.string.themes_failed, Toast.LENGTH_SHORT).show()
            }) { Text(stringResource(R.string.lock_system_open)) }
        }
    }
}
