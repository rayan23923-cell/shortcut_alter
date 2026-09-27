package com.shortcutalter.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.ShortcutGlyphIcons

/**
 * The curated glyph set + color palette a shortcut's icon can be customized from — the
 * same "pick an icon + a color" idea as iOS Shortcuts' own icon editor. Each entry is
 * still an emoji string under the hood (that's what's persisted in [Shortcut.glyph] and
 * read by every other screen, e.g. the home-screen widget), but [ShortcutGlyphIcons] maps
 * every one of them to a Material icon, so what's actually shown and picked from here is
 * an icon, never a raw emoji — see [ShortcutGlyphIcons]'s own doc comment for why.
 */
private val GLYPHS = listOf(
    "⚡", "⭐", "❤️", "🔥", "🚀", "🎵", "📷", "📱", "💡", "🔔",
    "☎️", "✉️", "📍", "🌤️", "⏰", "🔒", "🏠", "🚗", "☕", "🎮",
    "📝", "📅", "🔍", "✈️", "🎬", "💰", "🛠️", "🌙", "☀️", "🎯",
)

private val COLORS = listOf(
    0xFF5E5CE6, 0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF32D74B,
    0xFF64D2FF, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF375F, 0xFF8E8E93,
)

@Composable
fun IconPickerDialog(
    currentGlyph: String,
    currentColor: Long,
    onPick: (glyph: String, color: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var glyph by remember { mutableStateOf(currentGlyph) }
    var color by remember { mutableStateOf(currentColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.icon_picker_title)) },
        text = {
            Column {
                Box(
                    modifier = Modifier
                        .padding(bottom = 16.dp)
                        .size(64.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(CircleShape)
                        .background(Color(color)),
                    contentAlignment = Alignment.Center,
                ) {
                    val previewIcon = ShortcutGlyphIcons.iconFor(glyph)
                    if (previewIcon != null) {
                        Icon(previewIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                    } else {
                        Text(glyph, style = MaterialTheme.typography.headlineMedium)
                    }
                }

                Text(stringResource(R.string.icon_picker_color), style = MaterialTheme.typography.labelLarge)
                LazyVerticalGrid(columns = GridCells.Fixed(5), modifier = Modifier.height(96.dp)) {
                    items(COLORS) { c ->
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .then(
                                    if (c == color) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { color = c },
                        )
                    }
                }

                Text(stringResource(R.string.icon_picker_icon), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                LazyVerticalGrid(columns = GridCells.Fixed(6), modifier = Modifier.height(180.dp)) {
                    items(GLYPHS) { g ->
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .then(if (g == glyph) Modifier.background(MaterialTheme.colorScheme.surfaceVariant) else Modifier)
                                .clickable { glyph = g },
                            contentAlignment = Alignment.Center,
                        ) {
                            val icon = ShortcutGlyphIcons.iconFor(g)
                            if (icon != null) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            } else {
                                Text(g, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(glyph, color); onDismiss() }) { Text(stringResource(R.string.icon_picker_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
