package com.shortcutalter.app.platform.permissions

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.shortcutalter.core.engine.ShortcutException

/**
 * Runtime front-door for permission-gated actions. [ShortcutRunner] calls [ensure]
 * from inside the suspending action handler; the Activity supplies [request] via
 * a registered ActivityResultContract so the engine never touches Activity APIs.
 *
 * [requestWriteSettings] is a second, separate port for `WRITE_SETTINGS`: unlike
 * every other capability here, it's a *special* permission Android grants only
 * through a Settings screen (`ACTION_MANAGE_WRITE_SETTINGS`), never a runtime
 * dialog — so it can't go through [request]/[PlatformCapability] and gets its own
 * method, [ensureWriteSettings], rather than an entry in [PlatformCapabilities].
 */
class PermissionGate(
    private val appContext: Context,
    private val request: suspend (String) -> Boolean,
    private val requestWriteSettings: suspend () -> Boolean = { Settings.System.canWrite(appContext) },
) {
    fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    /** Throws a user-facing [ShortcutException] if denied. */
    suspend fun ensure(actionType: String) {
        val capability = PlatformCapabilities.requiredBy(actionType) ?: return
        if (isGranted(capability.permission)) return
        if (!request(capability.permission)) {
            throw ShortcutException("\"${capability.actionType}\" needs a permission you denied: ${capability.rationale}")
        }
    }

    /** Throws a user-facing [ShortcutException] if the "Modify system settings" toggle isn't on. */
    suspend fun ensureWriteSettings() {
        if (Settings.System.canWrite(appContext)) return
        if (!requestWriteSettings() || !Settings.System.canWrite(appContext)) {
            throw ShortcutException(
                "This action needs the \"Modify system settings\" permission — " +
                    "turn it on for Shortcut Alter in the screen that just opened, then run this again.",
            )
        }
    }
}
