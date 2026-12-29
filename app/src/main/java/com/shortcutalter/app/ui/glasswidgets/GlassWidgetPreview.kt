package com.shortcutalter.app.ui.glasswidgets

import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.icons.GlyphIcon
import com.shortcutalter.app.ui.icons.ShortcutIcons

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.ui.viewinterop.AndroidView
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.Offset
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
import com.shortcutalter.app.ui.theme.UiScale

/**
 * Preview of a home-screen widget for the gallery and customizer: glass kinds use the
 * real RemoteViews ([RemoteWidgetPreview]); null is the classic single-shortcut widget.
 */
@Composable
fun GlassWidgetPreview(
    kind: GlassWidgetKind?,
    config: GlassWidgetConfig,
    shortcuts: List<Shortcut>,
    modifier: Modifier = Modifier,
) {
    if (kind != null) {
        RemoteWidgetPreview(kind, config, modifier)
        return
    }
    GlassPane(config.style, modifier) { ShortcutContent(config.style, shortcuts.firstOrNull()) }
}

/**
 * The real home-screen widget, drawn in the app: the same RemoteViews the launcher gets
 * (built with preview = true, so no click intents or alarms), inflated with
 * RemoteViews.apply. What you see in the gallery and customizer is exactly what you get.
 */
@Composable
fun RemoteWidgetPreview(kind: GlassWidgetKind, config: GlassWidgetConfig, modifier: Modifier = Modifier, revision: Int = 0) {
    // The glass is drawn for the exact size it will be shown in, so its edge never stretches.
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, propagateMinConstraints = true) {
        if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) SizedPreview(kind, config, revision, maxWidth.value.toInt() to maxHeight.value.toInt(), Modifier.fillMaxSize())
        else SizedPreview(kind, config, revision, null, Modifier)
    }
}

@Composable
private fun SizedPreview(kind: GlassWidgetKind, config: GlassWidgetConfig, revision: Int, size: Pair<Int, Int>?, modifier: Modifier) {
    val context = LocalContext.current
    val viewContext = remember(context) { UiScale.widgetPreviewContext(context) }
    val minute = rememberNow(60_000)
    // Building the RemoteViews (fonts and dials drawn to bitmaps) is the slow part, so it
    // runs off the main thread and is cached: going back to the gallery tab re-uses the
    // last render instead of redrawing every card.
    val key = PreviewCache.key(kind, config, "${minute.withSecond(0).withNano(0)}#$revision#$size")
    val views by androidx.compose.runtime.produceState(PreviewCache.get(key), key) {
        if (value == null) {
            value = kotlinx.coroutines.withContext(PreviewCache.dispatcher) {
                runCatching { GlassWidgetRenderer.render(context.applicationContext, kind, PREVIEW_WIDGET_ID, config, preview = true, size = size) }
                    .onFailure { android.util.Log.w("GlassPreview", "preview failed for $kind", it) }
                    .getOrNull()
            }?.also { PreviewCache.put(key, it) }
        }
    }
    AndroidView(
        factory = { FrameLayout(it) },
        update = { frame ->
            val rv = views ?: return@AndroidView
            if (frame.tag === rv) return@AndroidView
            frame.tag = rv
            frame.removeAllViews()
            runCatching { frame.addView(rv.apply(viewContext, frame)) }
                .onFailure { android.util.Log.w("GlassPreview", "preview apply failed for $kind", it) }
        },
        modifier = modifier,
    )
}

/** Recently rendered previews, keyed by everything that changes their look. */
private object PreviewCache {
    // One render at a time: the renderer's bitmap/font caches aren't built for parallel use.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val dispatcher = kotlinx.coroutines.Dispatchers.Default.limitedParallelism(1)
    private val map = object : java.util.LinkedHashMap<String, android.widget.RemoteViews>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, android.widget.RemoteViews>?) = size > 80
    }
    fun key(kind: GlassWidgetKind, config: GlassWidgetConfig, stamp: String) = "$kind|$config|$stamp"
    fun get(key: String) = synchronized(map) { map[key] }
    fun put(key: String, views: android.widget.RemoteViews) = synchronized(map) { map[key] = views }
}

private const val PREVIEW_WIDGET_ID = 0

/** The pane itself: the tint fading from the lit top corner, and an even rim. */
@Composable
fun GlassPane(style: GlassWidgetStyle, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = SmoothCornerShape(28.dp)
    Box(
        modifier
            .clip(shape)
            .background(
                Color(style.tint).copy(alpha = style.opacity / 100f).let { c ->
                    Brush.linearGradient(listOf(c.copy(alpha = (c.alpha * 1.3f).coerceAtMost(1f)), c.copy(alpha = c.alpha * 0.45f)), Offset(Float.POSITIVE_INFINITY, 0f), Offset(0f, Float.POSITIVE_INFINITY))
                },
                shape,
            )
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
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, textColor, (size * 0.5f).dp)
    }
}

/** Swatches shown in the customizer, re-exported for the UI layer. */
val GlassTintSwatches = GlassPalette.tints
val GlassAccentSwatches = GlassPalette.accents
