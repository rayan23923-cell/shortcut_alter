package com.shortcutalter.app.ui

import com.shortcutalter.app.ui.theme.SmoothCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.ui.icons.GlyphIcon
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.app.ui.theme.ScaledIcons

/**
 * The badge shown wherever a shortcut is listed: a soft rounded square tinted with the
 * shortcut's colour, and its icon drawn in a lighter (dark theme) or deeper (light theme)
 * shade of the same colour — quiet, legible, no glossy gradients.
 */
@Composable
fun ShortcutGlyphBadge(shortcut: Shortcut, size: Dp = 40.dp, onClick: (() -> Unit)? = null) {
    GlyphBadge(shortcut.glyph, Color(shortcut.color), size, onClick)
}

@Composable
fun GlyphBadge(glyph: String, color: Color, size: Dp = 40.dp, onClick: (() -> Unit)? = null) = ScaledIcons {
    val dark = LocalGlass.current.isDark
    val shape = SmoothCornerShape(size * 0.3f)
    val iconTint = if (dark) lerp(color, Color.White, 0.35f) else lerp(color, Color.Black, 0.25f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(color.copy(alpha = if (dark) 0.22f else 0.18f))
            .border(1.dp, color.copy(alpha = 0.28f), shape)
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, iconTint, size * 0.52f)
    }
}
