package com.shortcutalter.app.player

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.audio.SoundFxActivity
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

/**
 * The audio player, styled as a blend of the Mac's Music app (sidebar-like "Up next" list,
 * toolbar volume), the iPhone's Now Playing (big artwork on a colour-matched backdrop,
 * large round controls) and SoundCloud (a waveform you tap or drag to seek).
 */
@Composable
fun NowPlayingPane() {
    val context = LocalContext.current
    val state by PlayerState.state.collectAsStateWithLifecycle()
    val track = state.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uris.forEach { runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        val added = uris.map { Track(it.toString(), nameOf(context, it)) }
        PlayerService.play(context, state.queue + added, state.queue.size)
    }
    val meta by produceState(TrackMeta(null, null), track?.uri) { value = track?.let { loadMeta(context, it.uri) } ?: TrackMeta(null, null) }
    val palette = remember(track?.title) { paletteFor(track?.title ?: "wamid") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(SmoothCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(palette.first, palette.second, Color(0xFF111216)))),
            ) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Artwork(meta.art, palette, state.playing, Modifier.fillMaxWidth(0.78f).aspectRatio(1f))
                    Spacer(Modifier.height(22.dp))
                    Text(
                        track?.title ?: stringResource(R.string.player_empty_title),
                        color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                    Text(
                        meta.artist ?: if (state.queue.isEmpty()) stringResource(R.string.player_empty_subtitle)
                        else stringResource(R.string.player_track_of, state.index + 1, state.queue.size),
                        color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(18.dp))
                    // Timelines run left to right in every language.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column {
                            Waveform(
                                seed = (track?.title ?: "").hashCode(),
                                fraction = if (state.durationMs > 0) state.positionMs / state.durationMs.toFloat() else 0f,
                                enabled = state.active && state.durationMs > 0,
                                onSeek = { f ->
                                    PlayerService.command(context, PlayerService.ACTION_SEEK) {
                                        putExtra(PlayerService.EXTRA_POSITION, (f * state.durationMs).toInt())
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                            )
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Text(time(state.positionMs), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text(
                                    if (state.durationMs > 0) "-" + time(state.durationMs - state.positionMs) else "--:--",
                                    color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Controls(state.playing, state.queue.isNotEmpty(), state.positionMs, state.durationMs)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Toolbar()
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.player_up_next), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                )
                if (state.active) {
                    IconButton(onClick = { PlayerService.command(context, PlayerService.ACTION_STOP) }) {
                        Icon(Icons.Default.Stop, stringResource(R.string.player_stop))
                    }
                }
                TextButton(onClick = { pick.launch(arrayOf("audio/*")) }) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.player_add_audio))
                }
            }
        }
        if (state.queue.isEmpty()) {
            item {
                Box(
                    Modifier.fillMaxWidth().height(120.dp).clip(SmoothCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .clickable { pick.launch(arrayOf("audio/*")) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.player_empty_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
        itemsIndexed(state.queue) { i, t ->
            val current = i == state.index
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(SmoothCornerShape(16.dp))
                    .background(if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { PlayerService.play(context, state.queue, i) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val p = remember(t.title) { paletteFor(t.title) }
                Box(
                    Modifier.size(44.dp).clip(SmoothCornerShape(10.dp)).background(Brush.linearGradient(listOf(p.first, p.second))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (current && state.playing) EqBars(Modifier.size(20.dp)) else Icon(Icons.Default.MusicNote, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        t.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Artwork(art: ImageBitmap?, palette: Pair<Color, Color>, playing: Boolean, modifier: Modifier) {
    // iPhone-style: the artwork is full size while playing and eases back a little when paused.
    val scale by animateFloatAsState(if (playing) 1f else 0.86f, tween(450), label = "art")
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize(scale)
                .shadow(24.dp, SmoothCornerShape(26.dp))
                .clip(SmoothCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(palette.second, palette.first))),
            contentAlignment = Alignment.Center,
        ) {
            if (art != null) {
                Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.MusicNote, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.fillMaxSize(0.4f))
            }
        }
    }
}

/** SoundCloud-style waveform: played bars bright, the rest dim; tap or drag to seek. */
@Composable
private fun Waveform(seed: Int, fraction: Float, enabled: Boolean, onSeek: (Float) -> Unit, modifier: Modifier) {
    val bars = remember(seed) {
        FloatArray(72) { i ->
            val a = 0.5f + 0.5f * sin(i * 0.37f + seed * 0.011f)
            val b = (abs((seed xor (i * 2654435761L).toInt())) % 1000) / 1000f
            (0.18f + 0.82f * (0.55f * a + 0.45f * b)).coerceIn(0.12f, 1f)
        }
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: fraction
    Canvas(
        modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let(onSeek); drag = null },
                    onDragCancel = { drag = null },
                ) { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
    ) {
        val n = bars.size
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        val mid = size.height * 0.62f
        bars.forEachIndexed { i, v ->
            val x = i * (w + gap)
            val played = (i + 0.5f) / n <= shown
            val top = Color.White.copy(alpha = if (played) 1f else 0.35f)
            val reflect = Color.White.copy(alpha = if (played) 0.45f else 0.15f)
            val up = mid * v
            drawRoundRect(top, Offset(x, mid - up), Size(w, up), CornerRadius(w / 2))
            drawRoundRect(reflect, Offset(x, mid + 2.dp.toPx()), Size(w, (size.height - mid) * v * 0.8f), CornerRadius(w / 2))
        }
    }
}

@Composable
private fun Controls(playing: Boolean, hasQueue: Boolean, position: Int, duration: Int) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        IconButton(enabled = hasQueue, onClick = {
            PlayerService.command(context, PlayerService.ACTION_SEEK) { putExtra(PlayerService.EXTRA_POSITION, (position - 10_000).coerceAtLeast(0)) }
        }) { Icon(Icons.Default.Replay10, null, tint = Color.White.copy(alpha = 0.85f)) }
        IconButton(enabled = hasQueue, onClick = { PlayerService.command(context, PlayerService.ACTION_PREVIOUS) }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.SkipPrevious, stringResource(R.string.player_previous), tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(Color.White)
                .clickable(enabled = hasQueue) { PlayerService.command(context, PlayerService.ACTION_TOGGLE) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                stringResource(if (playing) R.string.player_pause else R.string.player_play),
                tint = Color(0xFF111216), modifier = Modifier.size(40.dp),
            )
        }
        IconButton(enabled = hasQueue, onClick = { PlayerService.command(context, PlayerService.ACTION_NEXT) }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.SkipNext, stringResource(R.string.player_next), tint = Color.White, modifier = Modifier.size(38.dp))
        }
        IconButton(enabled = hasQueue, onClick = {
            PlayerService.command(context, PlayerService.ACTION_SEEK) {
                putExtra(PlayerService.EXTRA_POSITION, (position + 10_000).coerceAtMost(duration.coerceAtLeast(0)))
            }
        }) { Icon(Icons.Default.Forward10, null, tint = Color.White.copy(alpha = 0.85f)) }
    }
}

/** Mac-style bottom bar: volume slider and the sound effects button. */
@Composable
private fun Toolbar() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val max = remember { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1 }
    var vol by remember { mutableFloatStateOf(audio?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 0f) }
    Row(
        Modifier.fillMaxWidth().clip(SmoothCornerShape(18.dp)).background(Color.White.copy(alpha = 0.10f)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.VolumeDown, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
        Slider(
            value = vol,
            onValueChange = { v -> vol = v; runCatching { audio?.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt(), 0) } },
            valueRange = 0f..max.toFloat(),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
        )
        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
        IconButton(onClick = { context.startActivity(Intent(context, SoundFxActivity::class.java)) }) {
            Icon(painterResource(R.drawable.sym_graphic_eq), stringResource(R.string.fx_title), tint = Color.White)
        }
    }
}

@Composable
private fun EqBars(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "eq")
    val a by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(530), RepeatMode.Reverse), label = "b")
    val c by t.animateFloat(0.5f, 0.9f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "c")
    Canvas(modifier) {
        val w = size.width / 5
        listOf(a, b, c).forEachIndexed { i, v ->
            val h = size.height * v
            drawRoundRect(Color.White, Offset(w * (i * 2), size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    }
}

private data class TrackMeta(val art: ImageBitmap?, val artist: String?)

private suspend fun loadMeta(context: Context, uri: String): TrackMeta = withContext(Dispatchers.IO) {
    runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, Uri.parse(uri))
            val bytes = r.embeddedPicture
            val art = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
            TrackMeta(art, r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
        } finally {
            r.release()
        }
    }.getOrDefault(TrackMeta(null, null))
}

/** Two calm colours picked from the title, for the backdrop and placeholder artwork. */
private fun paletteFor(title: String): Pair<Color, Color> {
    val hues = floatArrayOf(205f, 260f, 330f, 20f, 160f, 40f, 290f, 190f)
    val h = hues[abs(title.hashCode()) % hues.size]
    return Color.hsv(h, 0.55f, 0.62f) to Color.hsv((h + 35f) % 360f, 0.6f, 0.38f)
}

private fun time(ms: Int): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

private fun nameOf(context: Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.') ?: uri.lastPathSegment.orEmpty()
