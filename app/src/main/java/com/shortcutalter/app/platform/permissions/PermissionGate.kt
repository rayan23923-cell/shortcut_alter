package com.shortcutalter.app.platform.permissions

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Runtime front-door for permission-gated actions. [ShortcutRunner] calls [ensure]
 * from inside the suspending action handler; the Activity supplies [request] via
 * a registered ActivityResultContract so the engine never touches Activity APIs.
 */
class PermissionGate(
    private val appContext: Context,
    private val request: suspend (String) -> Boolean,
) {
    fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    /** Throws a user-facing [com.shortcutalter.core.engine.ShortcutException] if denied. */
    suspend fun ensure(actionType: String) {
        val capability = PlatformCapabilities.requiredBy(actionType) ?: return
        if (isGranted(capability.permission)) return
        if (!request(capability.permission)) {
            throw com.shortcutalter.core.engine.ShortcutException(
                "\"${capability.actionType}\" needs a permission you denied: ${capability.rationale}",
            )
        }
    }
}
