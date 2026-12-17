package com.shortcutalter.app.trigger

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Theme choices. [LIGHT]/[DARK] keep their stored names for compatibility and are the
 * original colourful "aurora glass"; the rest are calmer palettes. [AUTO] follows the
 * system with [PAPER] (light) and [MIDNIGHT] (dark). */
enum class AppThemeMode(val label: String) {
    AUTO("Automatic"),
    PAPER("Paper"),
    MIDNIGHT("Midnight"),
    SAND("Sand"),
    GRAPHITE("Graphite"),
    FOREST("Forest"),
    OCEAN("Ocean"),
    ROSE("Rose"),
    LIGHT("Aurora light"),
    DARK("Aurora dark"),
}

/**
 * Manual light/dark/auto override for [com.shortcutalter.app.ui.theme.ShortcutAlterTheme] —
 * a real gap flagged (but deliberately left unbuilt) during the UI redesign: the app only
 * ever followed the system's own light/dark setting before this. Exposed as a [StateFlow]
 * rather than a plain property, unlike most other `*Store` classes in this package, because
 * a theme change needs to recompose the whole app immediately — [android.content.SharedPreferences]
 * alone gives no such signal.
 */
class ThemeStore(context: Context) {
    private val prefs = context.getSharedPreferences("theme", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(readMode())
    val mode: StateFlow<AppThemeMode> = _mode.asStateFlow()

    fun setMode(value: AppThemeMode) {
        prefs.edit().putString(KEY_MODE, value.name).apply()
        _mode.value = value
    }

    private fun readMode(): AppThemeMode =
        AppThemeMode.entries.find { it.name == prefs.getString(KEY_MODE, null) } ?: AppThemeMode.AUTO

    private companion object {
        const val KEY_MODE = "mode"
    }
}
