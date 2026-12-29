package com.shortcutalter.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.ui.icons.GlyphIcon
import com.shortcutalter.app.widget.glass.WidgetPalette
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.app.ui.theme.ScaledIcons

/** The badge shown wherever a shortcut is listed: a solid disc in its colour, like the widgets' own. */
@Composable
fun ShortcutGlyphBadge(shortcut: Shortcut, size: Dp = 40.dp, onClick: (() -> Unit)? = null) {
    GlyphBadge(shortcut.glyph, Color(shortcut.color), size, onClick)
}

@Composable
fun GlyphBadge(glyph: String, tint: Color = Color.Unspecified, size: Dp = 40.dp, onClick: (() -> Unit)? = null) = ScaledIcons {
    val quiet = tint == Color.Unspecified
    val color = if (quiet) quietDisc() else Color(WidgetPalette.vivid(tint.toArgb()))
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, if (quiet) MaterialTheme.colorScheme.onSurface else onDisc(color), size * 0.5f)
    }
}

/** The disc of what isn't the user's own yet: ready-made shortcuts, tools, suggestions. Only a
 * shortcut's own colour, which its owner chose, is shown in colour. */
@Composable
fun quietDisc(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

/** Ink that stays readable on a solid disc of [color]. */
fun onDisc(color: Color): Color = if (color.luminance() > 0.5f) Color(0xFF101114) else Color.White
