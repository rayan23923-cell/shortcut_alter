package com.shortcutalter.app.platform.permissions

import android.Manifest
import com.shortcutalter.app.R

/**
 * Google Play's "prominent disclosure" rule: before the system asks for access to
 * personal or sensitive data, the app itself must explain — in its own UI, in plain
 * words — what it collects, why, and how it's used, and the user must actively agree.
 * The system permission dialog alone does not satisfy it.
 *
 * Each [Kind] is one such explanation. MainActivity shows it right before the matching
 * request (runtime permission, "Display over other apps", "Notification access"); if the
 * user taps "Not now", the system request is never shown.
 */
object PermissionDisclosure {
    enum class Kind(val title: Int, val body: Int) {
        CONTACTS(R.string.disclosure_contacts_title, R.string.disclosure_contacts_body),
        LOCATION(R.string.disclosure_location_title, R.string.disclosure_location_body),
        MICROPHONE(R.string.disclosure_microphone_title, R.string.disclosure_microphone_body),
        CALENDAR(R.string.disclosure_calendar_title, R.string.disclosure_calendar_body),
        CAMERA(R.string.disclosure_camera_title, R.string.disclosure_camera_body),
        PHONE(R.string.disclosure_phone_title, R.string.disclosure_phone_body),
        OVERLAY(R.string.disclosure_overlay_title, R.string.disclosure_overlay_body),
        NOTIFICATION_ACCESS(R.string.disclosure_notification_access_title, R.string.disclosure_notification_access_body),
    }

    /** The disclosure a runtime permission needs, or null for ones that touch no personal
     * data (vibration, posting a notification, Bluetooth on/off, legacy storage write). */
    fun forPermission(permission: String): Kind? = when (permission) {
        Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS -> Kind.CONTACTS
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION -> Kind.LOCATION
        Manifest.permission.RECORD_AUDIO -> Kind.MICROPHONE
        Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR -> Kind.CALENDAR
        Manifest.permission.CAMERA -> Kind.CAMERA
        Manifest.permission.CALL_PHONE -> Kind.PHONE
        else -> null
    }
}
