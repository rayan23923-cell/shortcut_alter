package com.shortcutalter.app.ui.glasswidgets

import com.shortcutalter.app.ui.icons.GlyphIcon
import com.shortcutalter.app.ui.icons.ShortcutIcons

import android.content.Context
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassPalette
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetMath
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.GlassWidgetStyle
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale

/**
 * A Compose mirror of each home-screen glass widget, used by the gallery and the
 * customization screen so the user sees exactly what they'll get (same tint, opacity,
 * text colour and accent rules as [GlassWidgetRenderer]) and every tweak updates live.
 */
@Composable
fun GlassWidgetPreview(
    kind: GlassWidgetKind?,
    config: GlassWidgetConfig,
    shortcuts: List<Shortcut>,
    modifier: Modifier = Modifier,
) {
    val style = config.style
    GlassPane(style, modifier) {
        when (kind) {
            GlassWidgetKind.CLOCK -> ClockContent(style)
            GlassWidgetKind.PROGRESS -> ProgressContent(style)
            GlassWidgetKind.SYSTEM -> SystemContent(style)
            GlassWidgetKind.COUNTDOWN -> CountdownContent(config)
            GlassWidgetKind.DOCK -> DockContent(config, shortcuts)
            null -> ShortcutContent(style, shortcuts.firstOrNull())
        }
    }
}

/** The pane itself: tint at the chosen opacity, a top-lit sheen, and the bright edge. */
@Composable
fun GlassPane(style: GlassWidgetStyle, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .clip(shape)
            .background(Color(style.tint).copy(alpha = style.opacity / 100f), shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.03f), Color.Transparent)), shape)
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
            .padding(16.dp),
        content = content,
    )
}

private fun primary(style: GlassWidgetStyle) = Color(GlassWidgetRenderer.primaryText(style))
private fun dim(style: GlassWidgetStyle) = Color(GlassWidgetRenderer.dimText(style))

/** Current time, ticking at [periodMs] — enough for minute-level clocks without waste. */
@Composable
fun rememberNow(periodMs: Long = 15_000): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(periodMs) {
        while (true) {
            delay(periodMs)
            now = LocalDateTime.now()
        }
    }
    return now
}

data class BatteryInfo(val level: Int, val charging: Boolean)

fun readBattery(context: Context): BatteryInfo {
    val bm = context.getSystemService(BatteryManager::class.java)
    val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 0
    return BatteryInfo(level, bm?.isCharging == true)
}

@Composable
fun rememberBattery(): BatteryInfo {
    val context = LocalContext.current
    var info by remember { mutableStateOf(readBattery(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            info = readBattery(context)
        }
    }
    return info
}

@Composable
private fun BoxScope.ClockContent(style: GlassWidgetStyle) {
    val context = LocalContext.current
    val now = rememberNow()
    val date = Date.from(now.atZone(java.time.ZoneId.systemDefault()).toInstant())
    val is24 = DateFormat.is24HourFormat(context)
    val time = DateFormat.format(if (is24) "HH:mm" else "h:mm", date).toString()
    val day = DateFormat.format(stringResource(R.string.glass_clock_date_format), date).toString()
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(time, color = primary(style), fontSize = 48.sp, fontWeight = FontWeight.Light)
        Text(day, color = dim(style), fontSize = 14.sp)
    }
}

@Composable
private fun AccentBar(fraction: Float, style: GlassWidgetStyle) {
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
        color = Color(style.accent),
        trackColor = Color.White.copy(alpha = 0.2f),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
private fun BarRow(label: String, value: String, fraction: Float, style: GlassWidgetStyle) {
    Column(Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = dim(style), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(value, color = primary(style), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        AccentBar(fraction, style)
    }
}

@Composable
private fun ProgressContent(style: GlassWidgetStyle) {
    val now = rememberNow(60_000)
    val p = GlassWidgetMath.progress(now, WeekFields.of(Locale.getDefault()).firstDayOfWeek)
    Column {
        Text(stringResource(R.string.glass_progress_title), color = primary(style), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        listOf(
            R.string.glass_progress_day to p.day,
            R.string.glass_progress_week to p.week,
            R.string.glass_progress_month to p.month,
            R.string.glass_progress_year to p.year,
        ).forEach { (label, value) ->
            BarRow(stringResource(label), stringResource(R.string.glass_percent, GlassWidgetMath.percent(value)), value, style)
        }
    }
}

@Composable
private fun SystemContent(style: GlassWidgetStyle) {
    val context = LocalContext.current
    val battery = rememberBattery()
    val stat = remember { StatFs(Environment.getDataDirectory().path) }
    val total = stat.totalBytes.coerceAtLeast(1)
    val free = stat.availableBytes
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(stringResource(R.string.glass_percent, battery.level), color = primary(style), fontSize = 40.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(if (battery.charging) R.string.glass_system_charging else R.string.glass_system_on_battery),
                color = dim(style),
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        BarRow(stringResource(R.string.glass_system_battery), "", battery.level / 100f, style)
        BarRow(
            stringResource(R.string.glass_system_storage),
            stringResource(R.string.glass_system_storage_free, Formatter.formatShortFileSize(context, free)),
            1f - free.toFloat() / total,
            style,
        )
    }
}

@Composable
private fun BoxScope.CountdownContent(config: GlassWidgetConfig) {
    val style = config.style
    val today = LocalDate.now()
    val target = config.countdownEpochDay?.let(LocalDate::ofEpochDay) ?: GlassWidgetMath.nextNewYear(today)
    val days = GlassWidgetMath.daysUntil(today, target)
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            config.countdownTitle.ifBlank { stringResource(R.string.glass_countdown_default_title) },
            color = primary(style), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(kotlin.math.abs(days).toString(), color = Color(style.accent), fontSize = 48.sp, fontWeight = FontWeight.Light)
        Text(
            stringResource(
                when {
                    days > 0 -> R.string.glass_countdown_days_left
                    days == 0L -> R.string.glass_countdown_today
                    else -> R.string.glass_countdown_days_ago
                },
            ),
            color = dim(style), fontSize = 13.sp,
        )
        Text(GlassWidgetRenderer.formatDate(target), color = dim(style), fontSize = 11.sp)
    }
}

@Composable
private fun DockContent(config: GlassWidgetConfig, shortcuts: List<Shortcut>) {
    val style = config.style
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        repeat(GlassWidgetConfig.DOCK_SLOTS) { index ->
            val shortcut = config.dockShortcutIds.getOrNull(index)?.let { id -> shortcuts.find { it.id == id } }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                GlyphBubble(
                    glyph = shortcut?.glyph ?: "ic:add",
                    color = if (shortcut != null) Color(shortcut.color) else Color(style.tint).copy(alpha = 0.25f),
                    textColor = primary(style),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    shortcut?.name ?: stringResource(R.string.glass_dock_empty),
                    color = primary(style), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ShortcutContent(style: GlassWidgetStyle, shortcut: Shortcut?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphBubble(shortcut?.glyph ?: ShortcutIcons.DEFAULT, Color(shortcut?.color ?: 0xFF6F8FAF), primary(style), size = 36)
        Spacer(Modifier.width(10.dp))
        Text(
            shortcut?.name ?: stringResource(R.string.widget_tap_to_set_up),
            color = primary(style), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlyphBubble(glyph: String, color: Color, textColor: Color = Color.White, size: Int = 48) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = color.alpha * 0.9f))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.33f), Color.Transparent)))
            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, textColor, (size * 0.5f).dp)
    }
}

/** Swatches shown in the customizer, re-exported for the UI layer. */
val GlassTintSwatches = GlassPalette.tints
val GlassAccentSwatches = GlassPalette.accents
