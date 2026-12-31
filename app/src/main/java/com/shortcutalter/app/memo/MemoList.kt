package com.shortcutalter.app.memo

import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.theme.EmptyState
import com.shortcutalter.app.ui.theme.GlassDefaults
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.app.ui.theme.pressScale
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.sqrt

/** Every memo, newest first, over one big button that records. */
@Composable
internal fun MemoList(
    entries: List<MemoEntry>?,
    recordingSince: Long?,
    level: () -> Float,
    onOpen: (MemoEntry) -> Unit,
    onRecord: () -> Unit,
    onBack: () -> Unit,
) = Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
        Text(stringResource(R.string.memo_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    }
    Box(Modifier.weight(1f)) {
        if (entries?.isEmpty() == true) {
            EmptyState(stringResource(R.string.memo_none), Modifier.align(Alignment.Center))
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries.orEmpty(), key = { it.name }) { MemoCard(it) { onOpen(it) } }
            }
        }
    }
    Recorder(recordingSince, level, onRecord)
}

@Composable
private fun MemoCard(entry: MemoEntry, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().glass(GlassDefaults.CardShape, onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val work = entry.work
        val text = when {
            work is MemoEntry.Work.Hearing -> stringResource(R.string.memo_hearing_percent, (work.done * 100).toInt())
            entry.memo == null -> stringResource(R.string.memo_tap_for_text)
            else -> entry.memo.text.ifBlank { stringResource(R.string.memo_no_words) }
        }
        Text(
            text, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
            color = if (entry.memo?.words?.isNotEmpty() == true) MaterialTheme.colorScheme.onSurface else muted,
        )
        Text(
            DateUtils.formatDateTime(LocalContext.current, entry.createdAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH) +
                " · " + clock(entry.durationMs),
            style = MaterialTheme.typography.bodySmall, color = muted,
        )
    }
}

/** The record button; while recording, the time and how loud it was, so the user sees that they are heard. */
@Composable
private fun Recorder(since: Long?, level: () -> Float, onRecord: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (since != null) {
            val levels = remember(since) { mutableStateListOf<Float>() }
            var now by remember(since) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
            LaunchedEffect(since) {
                while (true) {
                    // speech sits low on a straight scale; the root spreads it over the bar's height
                    levels += sqrt(level())
                    if (levels.size > LEVELS) levels.removeAt(0)
                    now = SystemClock.elapsedRealtime()
                    delay(80)
                }
            }
            Text(clock((now - since).toInt()), style = MaterialTheme.typography.headlineSmall)
            Canvas(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 32.dp)) {
                val step = size.width / LEVELS
                levels.forEachIndexed { i, v ->
                    val h = (size.height * v).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(scheme.onSurface, Offset(size.width - (levels.size - i) * step, (size.height - h) / 2), Size(step * 0.55f, h), CornerRadius(step))
                }
            }
        }
        val source = remember { MutableInteractionSource() }
        val label = stringResource(if (since == null) R.string.memo_record else R.string.memo_stop)
        Box(
            Modifier.pressScale(source, 0.94f).size(76.dp).clip(CircleShape)
                .background(if (since == null) LocalGlass.current.accent else RECORDING)
                .clickable(source, ripple(), role = Role.Button, onClickLabel = label, onClick = onRecord),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (since == null) Icons.Default.Mic else Icons.Default.Stop, label, Modifier.size(32.dp), tint = if (since == null) scheme.onPrimary else Color.White)
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
    }
}

private val RECORDING = Color(0xFFE5484D)
private const val LEVELS = 48

/** "3:07", always in Western digits and never turned around by the reading direction. */
internal fun clock(ms: Int): String = "\u2066" + String.format(Locale.US, "%d:%02d", ms / 60_000, ms / 1000 % 60) + "\u2069"
