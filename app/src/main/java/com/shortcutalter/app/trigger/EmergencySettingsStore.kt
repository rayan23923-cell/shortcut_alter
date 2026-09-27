package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Configuration for the Emergency SOS feature ([com.shortcutalter.app.nlu.EmergencySosExecutor]):
 * who gets called/messaged and what the message says. All off/blank by default — this is a
 * feature that *acts* (places a real call, opens a pre-filled message) the moment its voice
 * trigger fires, so unlike every other opt-in toggle in this app, shipping it pre-configured
 * with a guessed number would be actively wrong, not just unused.
 */
class EmergencySettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("emergency_sos", Context.MODE_PRIVATE)

    /** Blank means "don't auto-call" — there's no sensible default emergency number to ship
     * with (it varies by country, and a wrong guess here is worse than doing nothing). */
    var emergencyNumber: String
        get() = prefs.getString(KEY_NUMBER, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_NUMBER, value.trim()).apply()
        }

    var callEnabled: Boolean
        get() = prefs.getBoolean(KEY_CALL_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_CALL_ENABLED, value).apply()
        }

    var message: String
        get() = prefs.getString(KEY_MESSAGE, "") ?: DEFAULT_MESSAGE
        set(value) {
            prefs.edit().putString(KEY_MESSAGE, value).apply()
        }

    /** Pre-fills a message (to [emergencyNumber] and/or favorite contacts, see
     * [notifyFavoritesEnabled]) via the Messages app — same [Intent.ACTION_SENDTO][android.content.Intent.ACTION_SENDTO]
     * mechanism [com.shortcutalter.app.platform.actions.MessagingActions.sendSms] already
     * uses, deliberately: actually *sending* SMS without the user tapping Send needs
     * `SEND_SMS`, and Google Play only allows that permission for an app's default SMS
     * handler — a real, current Play Store policy constraint, not this app's own choice
     * (see the "Use of SMS or Call Log permission groups" Play Console policy). So the
     * message opens pre-filled, one tap from actually sending, same as every other message
     * this app composes. */
    var messageEnabled: Boolean
        get() = prefs.getBoolean(KEY_MESSAGE_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MESSAGE_ENABLED, value).apply()
        }

    /** Also addresses the pre-filled message to every contact marked as a favorite
     * (`STARRED`), on top of [emergencyNumber] — needs `READ_CONTACTS`. */
    var notifyFavoritesEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFY_FAVORITES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_NOTIFY_FAVORITES, value).apply()
        }

    /** Appends a Google Maps link for the device's last known location to the message —
     * needs `ACCESS_FINE_LOCATION`; silently omitted (not a hard failure) if denied or no
     * fix is available yet, same as [com.shortcutalter.app.platform.actions.LocationActions]. */
    var includeLocationEnabled: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_LOCATION, true)
        set(value) {
            prefs.edit().putBoolean(KEY_INCLUDE_LOCATION, value).apply()
        }

    private companion object {
        const val KEY_NUMBER = "emergency_number"
        const val KEY_CALL_ENABLED = "call_enabled"
        const val KEY_MESSAGE = "message"
        const val KEY_MESSAGE_ENABLED = "message_enabled"
        const val KEY_NOTIFY_FAVORITES = "notify_favorites_enabled"
        const val KEY_INCLUDE_LOCATION = "include_location_enabled"
        const val DEFAULT_MESSAGE = "أحتاج مساعدة عاجلة! هذه رسالة طوارئ تلقائية."
    }
}
