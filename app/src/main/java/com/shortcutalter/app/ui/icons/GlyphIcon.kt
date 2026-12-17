package com.shortcutalter.app.ui.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/** Draws a shortcut glyph: the bundled icon for `ic:<name>`, else the legacy text/emoji. */
@Composable
fun GlyphIcon(glyph: String, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    val res = ShortcutIcons.drawableFor(glyph)
    if (res != null) {
        Icon(painterResource(res), contentDescription = null, tint = tint, modifier = modifier.size(size))
    } else {
        Text(glyph, color = tint, fontSize = (size.value * 0.9f).sp, modifier = modifier)
    }
}
