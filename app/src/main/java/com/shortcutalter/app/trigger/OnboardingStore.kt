package com.shortcutalter.app.trigger

import android.content.Context

/** Whether the user has already seen the first-launch onboarding screen (UI Redesign
 * Phase ج, docs/UI_REDESIGN_PLAN.md) — shown once, then never again. */
class OnboardingStore(context: Context) {
    private val prefs = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)

    var completed: Boolean
        get() = prefs.getBoolean(KEY_COMPLETED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_COMPLETED, value).apply()
        }

    private companion object {
        const val KEY_COMPLETED = "completed"
    }
}
