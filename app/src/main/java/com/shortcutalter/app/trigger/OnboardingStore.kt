package com.shortcutalter.app.trigger

import android.content.Context

/** Whether the user has seen the first-launch welcome, and which version of it: version 2
 * (interests, ready-made rules and widgets) is shown once more to people who only saw
 * the original single welcome card. Also keeps what they said they care about. */
class OnboardingStore(context: Context) {
    private val prefs = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)

    var completed: Boolean
        get() = prefs.getBoolean(KEY_COMPLETED, false) && prefs.getInt(KEY_VERSION, 1) >= CURRENT_VERSION
        set(value) {
            prefs.edit().putBoolean(KEY_COMPLETED, value).putInt(KEY_VERSION, if (value) CURRENT_VERSION else 0).apply()
        }

    var interests: Set<String>
        get() = prefs.getStringSet(KEY_INTERESTS, emptySet()) ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_INTERESTS, value).apply()
        }

    private companion object {
        const val KEY_COMPLETED = "completed"
        const val KEY_VERSION = "version"
        const val KEY_INTERESTS = "interests"
        const val CURRENT_VERSION = 2
    }
}
