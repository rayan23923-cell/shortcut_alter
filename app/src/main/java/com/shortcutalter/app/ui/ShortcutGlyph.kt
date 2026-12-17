package com.shortcutalter.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortcutalter.core.model.Shortcut

/**
 * The colored glyph badge iOS Shortcuts shows for every shortcut — reads the same
 * [Shortcut.glyph]/[Shortcut.color] pair everywhere a shortcut is listed, so an icon
 * picked in the editor (see `editor.IconPickerDialog`) actually shows up wherever the
 * shortcut appears (library, share sheet, widget/tile pickers), not just there.
 */
@Composable
fun ShortcutGlyphBadge(shortcut: Shortcut, size: Dp = 40.dp, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(shortcut.color))
            // Glass redesign: a top-lit sheen and a thin bright rim turn the flat colour
            // disc into a glossy glass bead, matching the home-screen dock widget.
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)))
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
        contentAlignment = Alignment.Center,
    ) {
        Text(shortcut.glyph, fontSize = (size.value * 0.42f).sp)
    }
}
