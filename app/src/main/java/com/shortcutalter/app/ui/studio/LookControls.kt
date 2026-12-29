package com.shortcutalter.app.ui.studio

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.glasswidgets.finishName
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.widget.glass.GlassPalette
import com.shortcutalter.app.widget.glass.GlassWidgetStyle
import com.shortcutalter.app.widget.glass.WidgetFonts
import com.shortcutalter.app.widget.glass.WidgetLook

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun FontSection(look: WidgetLook, onChange: (WidgetLook) -> Unit) {
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    Section(stringResource(R.string.glass_config_font, WidgetFonts.all.size)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "default") {
                FontChip(
                    sample = "١٢:٣٠",
                    family = null,
                    name = stringResource(R.string.glass_config_font_default),
                    selected = look.fontKey.isBlank(),
                ) { onChange(look.copy(fontKey = "")) }
            }
            items(WidgetFonts.all, key = { it.key }) { font ->
                val selected = look.fontKey.isNotBlank() && WidgetFonts.byKey(look.fontKey).key == font.key
                val family = remember(font.key) { FontFamily(Font(font.res, FontWeight.Bold)) }
                FontChip("الجُمُعَـــة", family, if (arabic) font.nameAr else font.nameEn, selected) {
                    onChange(look.copy(fontKey = font.key))
                }
            }
        }
    }
}

@Composable
private fun FontChip(sample: String, family: FontFamily?, name: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(sample, fontFamily = family, fontSize = 26.sp, maxLines = 1, softWrap = false, modifier = Modifier.height(52.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SwatchRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(colors) { argb ->
            val isSelected = argb == selected
            Box(
                Modifier
                    .size(48.dp).padding(2.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(if (isSelected) 3.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f), CircleShape)
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.RadioButton) { onPick(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    val luminance = (Color(argb).red * 0.299f + Color(argb).green * 0.587f + Color(argb).blue * 0.114f)
                    Icon(Icons.Default.Check, null, tint = if (luminance > 0.6f) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** Named glass materials in a three-column grid, each button drawn in its own material. */
@Composable
fun MaterialGrid(current: GlassWidgetStyle, onPick: (GlassWidgetStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassPalette.finishes.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { finish ->
                    val st = finish.style
                    val selected = current == st
                    val shape = com.shortcutalter.app.ui.theme.SmoothCornerShape(16.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(shape)
                            .background(Brush.linearGradient(listOf(Color(0xFF3B5876), Color(0xFF6B5683))))
                            .background(Color(st.tint).copy(alpha = st.opacity / 100f))
                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)))
                            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f), shape)
                            .semantics { this.selected = selected }
                            .clickable(role = Role.RadioButton) { onPick(st) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            finishName(finish.key),
                            color = if (st.lightText) Color.White else Color(0xFF1C1B19),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (selected) {
                            Icon(
                                Icons.Default.Check, null,
                                Modifier.align(Alignment.TopEnd).padding(6.dp).size(14.dp),
                                tint = if (st.lightText) Color.White else Color(0xFF1C1B19),
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The panes' corners and inner margins. Circles and pills are only for designs made that way. */
@Composable
fun ShapeSection(look: WidgetLook, onChange: (WidgetLook) -> Unit) {
    Section(stringResource(R.string.glass_config_shape)) {
        val names = androidx.compose.ui.res.stringArrayResource(R.array.glass_shape_names)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            for (i in 0 until SHAPES) {
                SegmentedButton(
                    selected = look.shape == i,
                    onClick = { onChange(look.copy(shape = i)) },
                    shape = SegmentedButtonDefaults.itemShape(i, SHAPES),
                ) { Text(names.getOrElse(i) { "" }, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(12.dp))
        val pad = if (look.padding < 0) DEFAULT_PADDING else look.padding
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.glass_config_margins), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { onChange(look.copy(padding = (pad - 2).coerceAtLeast(0))) }) { Text("−") }
            Text("$pad", Modifier.width(44.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            OutlinedButton(onClick = { onChange(look.copy(padding = (pad + 2).coerceAtMost(32))) }) { Text("+") }
        }
        if (look.padding >= 0) {
            TextButton(onClick = { onChange(look.copy(padding = -1)) }) { Text(stringResource(R.string.glass_config_margins_reset)) }
        }
    }
}

private const val SHAPES = 3
private const val DEFAULT_PADDING = 16
