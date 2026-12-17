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
import com.shortcutalter.app.ui.GlyphBadge
import com.shortcutalter.app.ui.icons.GlyphIcon
import com.shortcutalter.app.ui.icons.ShortcutIcons

/**
 * The curated glyph set + color palette a shortcut's icon can be customized from — the
 * same "pick an emoji + a color" idea as iOS Shortcuts' own icon editor, just with a
 * fixed (not system-emoji-picker-backed) glyph set since there's no equivalent API to
 * hook into on Android.
 */
/** Icons are bundled Material Symbols (see [ShortcutIcons]); colours are a muted,
 * hand-tuned set that reads well on both light and dark glass. */
private val GLYPHS = ShortcutIcons.pickerNames.map(ShortcutIcons::glyph)

private val COLORS = listOf(
    0xFF6F8FAF, 0xFF5F9A9A, 0xFF7E9F86, 0xFFB7A06A, 0xFFB98A6E,
    0xFFB07C86, 0xFF8F7F9F, 0xFF4F6D8F, 0xFFC26B5A, 0xFF8A8F98,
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
                ) {
                    GlyphBadge(glyph, Color(color), 64.dp)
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
                LazyVerticalGrid(columns = GridCells.Fixed(6), modifier = Modifier.height(220.dp)) {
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
                            GlyphIcon(g, MaterialTheme.colorScheme.onSurface, 22.dp)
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
