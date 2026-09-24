package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Whether long-pressing the wired/Bluetooth headset button launches the voice command UI
 * (see [HeadsetButtonService] / `com.shortcutalter.app.widget.VoiceRunActivity`) — off by
 * default, since holding a media session active competes for the same hardware button real
 * music apps use (see [HeadsetButtonService]'s doc comment), and that trade-off should be
 * something the user opts into, not a surprise.
 */
class HeadsetButtonStore(context: Context) {
    private val prefs = context.getSharedPreferences("headset_button", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        }

    private companion object {
        const val KEY_ENABLED = "enabled"
    }
}
