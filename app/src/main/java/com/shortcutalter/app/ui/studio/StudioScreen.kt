package com.shortcutalter.app.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.glasswidgets.RemoteWidgetPreview
import com.shortcutalter.app.ui.theme.Advanced
import com.shortcutalter.app.ui.theme.FilterChip
import com.shortcutalter.app.ui.theme.GlassDefaults
import com.shortcutalter.app.widget.glass.GlassPalette
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.WidgetDesigns
import com.shortcutalter.app.widget.glass.WidgetLook
import com.shortcutalter.app.widget.glass.WidgetStudio

/**
 * The Studio tab: the glass, colours and font of every widget, chosen once. A few real widgets
 * stay in view on top while the choices scroll under them; the ones on the home screen follow.
 */
@Composable
fun StudioScreen(header: @Composable () -> Unit) {
    val context = LocalContext.current
    val saved by WidgetStudio.state(context).collectAsState()
    val look = saved ?: WidgetLook()
    val style = look.style
    fun change(next: WidgetLook) = WidgetStudio.change(context, next)

    Scaffold(containerColor = Color.Transparent, topBar = header) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Stage(look, Modifier.padding(horizontal = 16.dp))
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + com.shortcutalter.app.ui.theme.LocalBarRoom.current),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.studio_hint), Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Section(stringResource(R.string.glass_config_accent)) {
                        SwatchRow(GlassPalette.accents.map { it.argb }, selected = style.accent) { change(look.copy(style = style.copy(accent = it))) }
                        HueSlider(style.accent) { change(look.copy(style = style.copy(accent = it))) }
                    }
                }
                item {
                    Section(stringResource(R.string.studio_glass)) {
                        // The accent is chosen above and survives a change of glass.
                        val current = GlassPalette.finishes.firstOrNull { it.style.copy(accent = style.accent) == style }?.style ?: style
                        MaterialGrid(current) { change(look.copy(style = it.copy(accent = style.accent))) }
                    }
                }
                item { FontSection(look, ::change) }
                item {
                    Section(stringResource(R.string.glass_config_text)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(style.lightText, { change(look.copy(style = style.copy(lightText = true))) }, { Text(stringResource(R.string.glass_config_text_light)) })
                            FilterChip(!style.lightText, { change(look.copy(style = style.copy(lightText = false))) }, { Text(stringResource(R.string.glass_config_text_dark)) })
                        }
                    }
                }
                item {
                    Advanced {
                        Section(stringResource(R.string.glass_config_tint)) {
                            SwatchRow(GlassPalette.tints.map { it.argb }, selected = style.tint) { change(look.copy(style = style.copy(tint = it))) }
                        }
                        Section(stringResource(R.string.glass_config_opacity, style.opacity)) {
                            Slider(style.opacity.toFloat(), { change(look.copy(style = style.copy(opacity = it.toInt()))) }, valueRange = 0f..100f)
                        }
                        ShapeSection(look, ::change)
                    }
                }
                item {
                    OutlinedButton(onClick = { change(WidgetLook()) }, enabled = look != WidgetLook(), modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.studio_reset))
                    }
                }
            }
        }
    }
}

/** Real widgets over a wallpaper-like backdrop: a clock, a battery face and the player. */
@Composable
private fun Stage(look: WidgetLook, modifier: Modifier) {
    @Composable
    fun shown(kind: GlassWidgetKind, layout: Int, m: Modifier) {
        val design = WidgetDesigns.of(kind).first { it.layout == layout }
        RemoteWidgetPreview(kind, look.on(design.config()), m)
    }
    Column(
        modifier.fillMaxWidth().clip(GlassDefaults.Shape)
            .background(Brush.linearGradient(listOf(Color(0xFF283E8C), Color(0xFF4B3A8F), Color(0xFF1F6FB2), Color(0xFF9A6A55))))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shown(GlassWidgetKind.CLOCK, GlassWidgetKind.CLOCK.molded + CLOCK_TILES, Modifier.width(136.dp).height(136.dp))
            shown(GlassWidgetKind.SYSTEM, GlassWidgetKind.SYSTEM.molded + BATTERY_SMILE, Modifier.width(136.dp).height(136.dp))
        }
        Spacer(Modifier.height(6.dp))
        shown(GlassWidgetKind.MEDIA, GlassWidgetKind.MEDIA.molded + MEDIA_WIDE, Modifier.width(280.dp).height(131.dp))
    }
}

// Places in the drawn designs (`Molds`) of each kind.
private const val CLOCK_TILES = 4
private const val BATTERY_SMILE = 2
private const val MEDIA_WIDE = 1

/** Any colour at all, for whoever finds none among the swatches. */
@Composable
private fun HueSlider(color: Int, onPick: (Int) -> Unit) {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
    val rainbow = (0..12).map { Color.hsv(it * 30f % 360f, 0.85f, 1f) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(14.dp).clip(GlassDefaults.PillShape).background(Brush.horizontalGradient(if (rtl) rainbow.reversed() else rainbow)))
        Slider(
            value = hsv[0], valueRange = 0f..359f,
            onValueChange = { onPick(android.graphics.Color.HSVToColor(floatArrayOf(it, 0.85f, 1f))) },
            colors = SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent,
            ),
        )
    }
}
