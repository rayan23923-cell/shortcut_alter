package com.shortcutalter.app.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.more.HairlineDivider
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.ui.theme.SmoothCornerShape

/**
 * A light audio and video player. Audio plays through [PlayerService] (keeps going in the
 * background, lock-screen controls, the media widget); video plays in place with the
 * platform VideoView. Files come from the system picker, so no storage permission.
 */
class PlayerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) {
                PlayerScreen(onBack = { finish() })
            }
        }
    }
}

private fun displayName(context: Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.') ?: uri.lastPathSegment.orEmpty()

private fun keepAccess(context: Context, uri: Uri) {
    runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

private fun formatMs(ms: Int): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.player_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) } },
                actions = {
                    val ctx = LocalContext.current
                    IconButton(onClick = { ctx.startActivity(Intent(ctx, com.shortcutalter.app.audio.SoundFxActivity::class.java)) }) {
                        Icon(androidx.compose.ui.res.painterResource(R.drawable.sym_graphic_eq), stringResource(R.string.fx_title))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = tab == 0, onClick = { tab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text(stringResource(R.string.player_tab_audio))
                }
                SegmentedButton(selected = tab == 1, onClick = { tab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text(stringResource(R.string.player_tab_video))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (tab == 0) AudioTab() else VideoTab()
        }
    }
}

@Composable
private fun AudioTab() {
    val context = LocalContext.current
    val state by PlayerState.state.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uris.forEach { keepAccess(context, it) }
        val added = uris.map { Track(it.toString(), displayName(context, it)) }
        val queue = state.queue + added
        PlayerService.play(context, queue, state.queue.size)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(88.dp).clip(SmoothCornerShape(22.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (state.playing) Icons.Default.GraphicEq else Icons.Default.MusicNote, null,
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        state.current?.title ?: stringResource(R.string.player_empty_title),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (state.queue.isEmpty()) stringResource(R.string.player_empty_subtitle)
                        else stringResource(R.string.player_track_of, state.index + 1, state.queue.size),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.active && state.durationMs > 0) {
                        var dragging by remember { mutableStateOf(false) }
                        var dragValue by remember { mutableFloatStateOf(0f) }
                        Slider(
                            value = if (dragging) dragValue else state.positionMs.toFloat().coerceAtMost(state.durationMs.toFloat()),
                            onValueChange = { dragging = true; dragValue = it },
                            onValueChangeFinished = {
                                PlayerService.command(context, PlayerService.ACTION_SEEK) { putExtra(PlayerService.EXTRA_POSITION, dragValue.toInt()) }
                                dragging = false
                            },
                            valueRange = 0f..state.durationMs.toFloat(),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Row(Modifier.fillMaxWidth()) {
                            Text(formatMs(state.positionMs), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            Text(formatMs(state.durationMs), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasQueue = state.queue.isNotEmpty()
                        IconButton(enabled = hasQueue, onClick = { PlayerService.command(context, PlayerService.ACTION_PREVIOUS) }) {
                            Icon(Icons.Default.SkipPrevious, stringResource(R.string.player_previous))
                        }
                        Spacer(Modifier.width(12.dp))
                        FilledIconButton(
                            enabled = hasQueue,
                            onClick = { PlayerService.command(context, PlayerService.ACTION_TOGGLE) },
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(
                                if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                stringResource(if (state.playing) R.string.player_pause else R.string.player_play),
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        IconButton(enabled = hasQueue, onClick = { PlayerService.command(context, PlayerService.ACTION_NEXT) }) {
                            Icon(Icons.Default.SkipNext, stringResource(R.string.player_next))
                        }
                        if (state.active) {
                            Spacer(Modifier.width(12.dp))
                            IconButton(onClick = { PlayerService.command(context, PlayerService.ACTION_STOP) }) {
                                Icon(Icons.Default.Stop, stringResource(R.string.player_stop))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { pick.launch(arrayOf("audio/*")) }) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.player_add_audio))
                    }
                }
            }
        }
        if (state.queue.isNotEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        state.queue.forEachIndexed { i, track ->
                            if (i > 0) HairlineDivider(inset = 54.dp)
                            val current = i == state.index
                            Row(
                                Modifier.fillMaxWidth().clickable { PlayerService.play(context, state.queue, i) }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (current && state.playing) Icons.Default.GraphicEq else Icons.Default.MusicNote, null,
                                    tint = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTab() {
    val context = LocalContext.current
    var video by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            keepAccess(context, uri)
            // One sound at a time: pause background audio when a video starts.
            if (PlayerState.state.value.playing) PlayerService.command(context, PlayerService.ACTION_TOGGLE)
            video = uri.toString()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(SmoothCornerShape(20.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                val uri = video
                if (uri == null) {
                    Icon(Icons.Default.VideoLibrary, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(48.dp))
                } else {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setOnPreparedListener { start() }
                            }
                        },
                        update = { view ->
                            if (view.tag != uri) {
                                view.tag = uri
                                view.setVideoURI(Uri.parse(uri))
                            }
                        },
                        onRelease = { it.stopPlayback() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        if (video != null) {
            Text(displayName(context, Uri.parse(video)), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(onClick = { pick.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.VideoLibrary, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.player_pick_video))
        }
    }
}
