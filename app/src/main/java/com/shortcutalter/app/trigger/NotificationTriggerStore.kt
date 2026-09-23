package com.shortcutalter.app.trigger

import android.content.Context

/**
 * The single shortcut assigned to run when a notification arrives — same "one slot"
 * simplification as the other Phase 3 triggers, but with two optional filters most of
 * them don't need: [appPackage] (only react to one app, e.g. "com.whatsapp") and
 * [keyword] (the notification's title or text must contain it, case-insensitive).
 * Without at least one filter this fires on literally every notification on the
 * device, so both are encouraged but neither is required.
 */
class NotificationTriggerStore(context: Context) {
    private val prefs = context.getSharedPreferences("notification_trigger", Context.MODE_PRIVATE)

    fun shortcutId(): String? = prefs.getString(KEY_SHORTCUT, null)
    fun appPackage(): String? = prefs.getString(KEY_PACKAGE, null)
    fun keyword(): String? = prefs.getString(KEY_KEYWORD, null)

    fun set(shortcutId: String, appPackage: String?, keyword: String?) {
        prefs.edit()
            .putString(KEY_SHORTCUT, shortcutId)
            .putString(KEY_PACKAGE, appPackage?.trim()?.ifBlank { null })
            .putString(KEY_KEYWORD, keyword?.trim()?.ifBlank { null })
            .apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_SHORTCUT).remove(KEY_PACKAGE).remove(KEY_KEYWORD).apply()
    }

    private companion object {
        const val KEY_SHORTCUT = "shortcut_id"
        const val KEY_PACKAGE = "app_package"
        const val KEY_KEYWORD = "keyword"
    }
}
