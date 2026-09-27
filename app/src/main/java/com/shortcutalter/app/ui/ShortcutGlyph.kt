package com.shortcutalter.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortcutalter.core.model.Shortcut

/**
 * The colored glyph badge iOS Shortcuts shows for every shortcut — reads the same
 * [Shortcut.glyph]/[Shortcut.color] pair everywhere a shortcut is listed, so an icon
 * picked in the editor (see `editor.IconPickerDialog`) actually shows up wherever the
 * shortcut appears (library, share sheet, widget/tile pickers), not just there.
 *
 * [Shortcut.glyph] is drawn as a Material icon (see [ShortcutGlyphIcons]) when it matches
 * the curated picker's set, falling back to plain text for anything it doesn't recognize
 * (an older export, say) — so this never renders a raw emoji for a shortcut created or
 * edited through the current picker.
 */
@Composable
fun ShortcutGlyphBadge(shortcut: Shortcut, size: Dp = 40.dp, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(shortcut.color))
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
        contentAlignment = Alignment.Center,
    ) {
        val icon = ShortcutGlyphIcons.iconFor(shortcut.glyph)
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
        } else {
            Text(shortcut.glyph)
        }
    }
}
