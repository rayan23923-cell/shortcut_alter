package com.shortcutalter.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Maps each glyph in [com.shortcutalter.app.ui.editor.IconPickerDialog]'s curated set to a
 * Material icon, so the app draws a consistent, intentional icon everywhere a shortcut's
 * glyph is shown instead of an emoji character — which renders however the OS/keyboard's
 * emoji font happens to draw it, differently across Android versions and manufacturers.
 *
 * [Shortcut.glyph][com.shortcutalter.core.model.Shortcut.glyph] itself stays a plain emoji
 * string on disk: this is a purely visual lookup, so every existing saved shortcut (and
 * every other reader of that field, e.g. the home-screen widget) keeps working unchanged.
 * A glyph with no entry here (a legacy/unrecognized one) falls back to rendering as text —
 * see the call sites in [ShortcutGlyphBadge] and `IconPickerDialog`.
 */
object ShortcutGlyphIcons {
    private val ICONS: Map<String, ImageVector> = mapOf(
        "⚡" to Icons.Filled.Bolt,
        "⭐" to Icons.Filled.Star,
        "❤️" to Icons.Filled.Favorite,
        "🔥" to Icons.Filled.LocalFireDepartment,
        "🚀" to Icons.Filled.RocketLaunch,
        "🎵" to Icons.Filled.MusicNote,
        "📷" to Icons.Filled.PhotoCamera,
        "📱" to Icons.Filled.Smartphone,
        "💡" to Icons.Filled.Lightbulb,
        "🔔" to Icons.Filled.Notifications,
        "☎️" to Icons.Filled.Call,
        "✉️" to Icons.Filled.Email,
        "📍" to Icons.Filled.Place,
        "🌤️" to Icons.Filled.WbCloudy,
        "⏰" to Icons.Filled.Alarm,
        "🔒" to Icons.Filled.Lock,
        "🏠" to Icons.Filled.Home,
        "🚗" to Icons.Filled.DirectionsCar,
        "☕" to Icons.Filled.LocalCafe,
        "🎮" to Icons.Filled.SportsEsports,
        "📝" to Icons.Filled.EditNote,
        "📅" to Icons.Filled.CalendarToday,
        "🔍" to Icons.Filled.Search,
        "✈️" to Icons.Filled.Flight,
        "🎬" to Icons.Filled.Movie,
        "💰" to Icons.Filled.AttachMoney,
        "🛠️" to Icons.Filled.Build,
        "🌙" to Icons.Filled.Bedtime,
        "☀️" to Icons.Filled.WbSunny,
        "🎯" to Icons.Filled.Adjust,
    )

    fun iconFor(glyph: String): ImageVector? = ICONS[glyph]
}
