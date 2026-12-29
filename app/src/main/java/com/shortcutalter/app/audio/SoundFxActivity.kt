package com.shortcutalter.app.audio

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.FilterChip
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.audio.EqPreset
import com.shortcutalter.core.audio.SoundFxSettings
import com.shortcutalter.app.ui.theme.ScaledActivity

/** Equalizer, bass, 3D surround, loudness boost and volume, for Wamid's player and (optionally) all apps. */
class SoundFxActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SoundFx.load(this)
        val container = (application as ShortcutAlterApp).container
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) { SoundFxScreen(onBack = { finish() }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundFxScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val s by SoundFx.settings.collectAsStateWithLifecycle()
    var allApps by remember { mutableStateOf(SoundFxService.running) }
    val bands = remember { SoundFx.bands() }
    fun update(t: (SoundFxSettings) -> SoundFxSettings) = SoundFx.update(context, t)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fx_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) } },
                actions = { Switch(checked = s.enabled, onCheckedChange = { on -> update { it.copy(enabled = on) } }, modifier = Modifier.padding(end = 12.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Equalizer
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.fx_equalizer), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    val levels = SoundFx.bandLevels(s)
                    EqCurve(levels, bands.minMb, bands.maxMb, s.enabled)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EqPreset.entries.forEach { p ->
                            FilterChip(
                                selected = s.preset == p,
                                onClick = { update { it.copy(enabled = true, preset = p) } },
                                label = { Text(SoundFx.presetName(context, p)) },
                            )
                        }
                        if (s.preset == null) FilterChip(selected = true, onClick = {}, label = { Text(SoundFx.presetName(context, null)) })
                    }
                    Spacer(Modifier.height(6.dp))
                    levels.forEachIndexed { i, level ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(freq(bands.centersHz[i]), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(56.dp))
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { v ->
                                    update {
                                        val cur = SoundFx.bandLevels(it).copyOf()
                                        cur[i] = v.toInt()
                                        it.copy(enabled = true, preset = null, bands = cur)
                                    }
                                },
                                valueRange = bands.minMb.toFloat()..bands.maxMb.toFloat(),
                                modifier = Modifier.weight(1f),
                            )
                            Text("%+d".format(level / 100), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(36.dp))
                        }
                    }
                }
            }
            // Effects
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    LevelRow(R.drawable.sym_speaker, stringResource(R.string.fx_bass), s.bass / 10, 0f..1000f, s.bass.toFloat()) { v ->
                        update { it.copy(enabled = true, bass = v.toInt()) }
                    }
                    LevelRow(R.drawable.sym_headphones, stringResource(R.string.fx_virtualizer), s.virtualizer / 10, 0f..1000f, s.virtualizer.toFloat()) { v ->
                        update { it.copy(enabled = true, virtualizer = v.toInt()) }
                    }
                    LevelRow(R.drawable.sym_campaign, stringResource(R.string.fx_boost), s.boostPercent, 0f..SoundFxSettings.MAX_BOOST_MB.toFloat(), s.boostMb.toFloat()) { v ->
                        update { it.copy(enabled = true, boostMb = v.toInt()) }
                    }
                    if (s.boostMb > SoundFxSettings.MAX_BOOST_MB / 2) {
                        Text(
                            stringResource(R.string.fx_boost_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    VolumeRow()
                }
            }
            // All apps (needs the specialUse service, which a Play build can leave out)
            if (com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.fx_all_apps), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.fx_all_apps_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = allApps, onCheckedChange = { on ->
                        allApps = on
                        if (on) {
                            update { it.copy(enabled = true) }
                            SoundFxService.start(context)
                        } else {
                            SoundFxService.stop(context)
                        }
                    })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun freq(hz: Int) = if (hz >= 1000) "%.1fk".format(hz / 1000f).replace(".0k", "k") else "$hz"

@Composable
private fun LevelRow(icon: Int, label: String, percent: Int, range: ClosedFloatingPointRange<Float>, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, Modifier.padding(start = 10.dp).weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text("$percent%", style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun VolumeRow() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val max = remember { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1 }
    var vol by remember { mutableFloatStateOf(audio?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 0f) }
    LevelRow(R.drawable.sym_volume_up, stringResource(R.string.fx_volume), (vol * 100 / max).toInt(), 0f..max.toFloat(), vol) { v ->
        vol = v
        runCatching { audio?.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt(), 0) }
    }
}

@Composable
private fun EqCurve(levels: IntArray, min: Int, max: Int, enabled: Boolean) {
    val color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val h = size.height
        val w = size.width
        drawLine(grid, Offset(0f, h / 2), Offset(w, h / 2), strokeWidth = 1.dp.toPx())
        if (levels.isEmpty()) return@Canvas
        fun y(mb: Int) = h * 0.1f + h * 0.8f * (1f - (mb - min).toFloat() / (max - min).coerceAtLeast(1))
        val xs = FloatArray(levels.size) { if (levels.size == 1) w / 2 else w * (0.06f + 0.88f * it / (levels.size - 1)) }
        val path = Path().apply {
            moveTo(0f, y(levels.first()))
            lineTo(xs[0], y(levels[0]))
            for (i in 1 until levels.size) {
                val mx = (xs[i - 1] + xs[i]) / 2
                cubicTo(mx, y(levels[i - 1]), mx, y(levels[i]), xs[i], y(levels[i]))
            }
            lineTo(w, y(levels.last()))
        }
        val fill = Path().apply { addPath(path); lineTo(w, h); lineTo(0f, h); close() }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        xs.forEachIndexed { i, x -> drawCircle(color, 4.dp.toPx(), Offset(x, y(levels[i]))) }
    }
}
