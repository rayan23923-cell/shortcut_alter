package com.shortcutalter.app.platform.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.core.engine.ShortcutException

/**
 * Runtime front-door for permission-gated actions. Action handlers call [ensure]; the
 * request itself goes to whichever UI is available:
 *  - [request]: MainActivity's launcher while the app is open (set by AppContainer), or
 *  - [PermissionRequestActivity]: a small transparent screen started on demand, so
 *    shortcuts run from a widget, the voice button, a tile or a trigger can still ask
 *    instead of failing outright.
 *
 * Permissions that don't exist on the running Android version count as granted
 * (POST_NOTIFICATIONS before 13, BLUETOOTH_CONNECT before 12, legacy storage after 9),
 * and location is asked as fine + coarse together, which Android 12+ requires.
 *
 * [requestWriteSettings] is the separate port for `WRITE_SETTINGS`, a special permission
 * granted only through a Settings screen, never a runtime dialog.
 */
class PermissionGate(
    private val appContext: Context,
    private val request: suspend (List<String>) -> Boolean?,
    private val requestWriteSettings: suspend () -> Boolean = { Settings.System.canWrite(appContext) },
) {
    fun isGranted(permission: String): Boolean {
        if (!appliesOnThisDevice(permission)) return true
        if (permission == Manifest.permission.ACCESS_FINE_LOCATION && has(Manifest.permission.ACCESS_COARSE_LOCATION)) return true
        return has(permission)
    }

    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    /** Is [capability] usable right now (every permission it needs granted)? */
    fun isGranted(capability: PlatformCapability): Boolean = isGranted(capability.permission)

    /** Throws a user-facing [ShortcutException] if the permission is still missing after asking. */
    suspend fun ensure(actionType: String) {
        val capability = PlatformCapabilities.requiredBy(actionType) ?: return
        if (isGranted(capability)) return
        val wanted = capability.permissions.filter(::appliesOnThisDevice)
        // The app's own screen when it's open, otherwise the stand-alone request screen.
        request(wanted) ?: PermissionRequestActivity.request(appContext, wanted)
        if (!isGranted(capability)) {
            throw ShortcutException(appContext.getString(R.string.permission_denied_error, label(capability.permission)))
        }
    }

    /** Asks for every runtime permission the app's actions use, in one go (Settings › Permissions). */
    suspend fun ensureAll() {
        val missing = PlatformCapabilities.all.flatMap { it.permissions }.distinct()
            .filter { appliesOnThisDevice(it) && !isGranted(it) }
        if (missing.isEmpty()) return
        request(missing) ?: PermissionRequestActivity.request(appContext, missing)
    }

    /** Throws a user-facing [ShortcutException] if the "Modify system settings" toggle isn't on. */
    suspend fun ensureWriteSettings() {
        if (Settings.System.canWrite(appContext)) return
        if (!requestWriteSettings() || !Settings.System.canWrite(appContext)) {
            throw ShortcutException(appContext.getString(R.string.permission_write_settings_error))
        }
    }

    /** A short localized name for the permission, for errors and the Settings list. */
    fun label(permission: String): String = appContext.getString(labelRes(permission))

    companion object {
        fun appliesOnThisDevice(permission: String): Boolean = when (permission) {
            "android.permission.POST_NOTIFICATIONS" -> Build.VERSION.SDK_INT >= 33
            "android.permission.BLUETOOTH_CONNECT" -> Build.VERSION.SDK_INT >= 31
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> Build.VERSION.SDK_INT <= 28
            // Normal (install-time) permission: always held.
            Manifest.permission.VIBRATE -> false
            else -> true
        }

        fun labelRes(permission: String): Int = when (permission) {
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION -> R.string.permission_name_location
            Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS -> R.string.permission_name_contacts
            Manifest.permission.CALL_PHONE -> R.string.permission_name_phone
            Manifest.permission.CAMERA -> R.string.permission_name_camera
            Manifest.permission.RECORD_AUDIO -> R.string.permission_name_microphone
            Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR -> R.string.permission_name_calendar
            "android.permission.POST_NOTIFICATIONS" -> R.string.permission_name_notifications
            "android.permission.BLUETOOTH_CONNECT" -> R.string.permission_name_bluetooth
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> R.string.permission_name_storage
            else -> R.string.permission_name_other
        }
    }
}
