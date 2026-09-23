package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Whether the draggable on-screen "run a shortcut" bubble (see
 * `com.shortcutalter.app.widget.FloatingButtonService`) is turned on, and where the user
 * last left it — remembered across restarts the same way a real AssistiveTouch-style
 * button would, rather than resetting to a corner every time.
 */
class FloatingButtonStore(context: Context) {
    private val prefs = context.getSharedPreferences("floating_button", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        }

    var x: Int
        get() = prefs.getInt(KEY_X, 0)
        set(value) {
            prefs.edit().putInt(KEY_X, value).apply()
        }

    var y: Int
        get() = prefs.getInt(KEY_Y, 300)
        set(value) {
            prefs.edit().putInt(KEY_Y, value).apply()
        }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_X = "x"
        const val KEY_Y = "y"
    }
}
