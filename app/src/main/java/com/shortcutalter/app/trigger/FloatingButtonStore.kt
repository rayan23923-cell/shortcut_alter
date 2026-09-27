package com.shortcutalter.app.trigger

import android.content.Context
import com.shortcutalter.app.widget.RobotStyle

/**
 * Whether the draggable on-screen "run a shortcut" bubble (see
 * `com.shortcutalter.app.widget.FloatingButtonService`) is turned on, and where the user
 * last left it — remembered across restarts the same way a real AssistiveTouch-style
 * button would, rather than resetting to a corner every time.
 */
class FloatingButtonStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    /** Which of the robot's looks the bubble wears (see [RobotStyle]). The service watches
     * this key, so a change in Settings shows up on the live bubble right away. */
    var robotStyle: RobotStyle
        get() = RobotStyle.entries.find { it.name == prefs.getString(KEY_ROBOT_STYLE, null) } ?: RobotStyle.CLASSIC
        set(value) {
            prefs.edit().putString(KEY_ROBOT_STYLE, value.name).apply()
        }

    /** Notifies [listener] whenever [robotStyle] changes (e.g. picked in Settings while the
     * floating button's service is already running) — pass the same [listener] instance to
     * [unregisterRobotStyleListener] later, since [android.content.SharedPreferences] only
     * holds a weak reference and would otherwise stop firing once nothing else keeps it alive. */
    fun registerRobotStyleListener(listener: (RobotStyle) -> Unit): android.content.SharedPreferences.OnSharedPreferenceChangeListener {
        val wrapped = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_ROBOT_STYLE) listener(robotStyle)
        }
        prefs.registerOnSharedPreferenceChangeListener(wrapped)
        return wrapped
    }

    fun unregisterRobotStyleListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "floating_button"
        const val KEY_ROBOT_STYLE = "robot_style"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"
    }
}
