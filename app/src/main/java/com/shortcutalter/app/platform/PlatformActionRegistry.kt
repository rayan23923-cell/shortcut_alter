package com.shortcutalter.app.platform

import android.content.Context
import com.shortcutalter.app.platform.actions.ClipboardActions
import com.shortcutalter.app.platform.actions.ContactActions
import com.shortcutalter.app.platform.actions.DeviceInfoActions
import com.shortcutalter.app.platform.actions.NotificationActions
import com.shortcutalter.app.platform.actions.TorchActions
import com.shortcutalter.app.platform.actions.VibrationActions
import com.shortcutalter.app.platform.actions.WebActions
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ActionHandler

/**
 * Everything that needs an Android [Context] to run. Kept separate from
 * `core.actions.CoreActions` (pure Kotlin, unit-testable without Robolectric)
 * so adding a platform action never touches the engine module.
 */
object PlatformActionRegistry {
    fun build(context: Context, permissions: PermissionGate): List<ActionHandler> {
        val appContext = context.applicationContext
        return ClipboardActions(appContext).all +
            VibrationActions(appContext, permissions).all +
            TorchActions(appContext, permissions).all +
            NotificationActions(appContext, permissions).all +
            WebActions(appContext).all +
            DeviceInfoActions(appContext).all +
            ContactActions(appContext, permissions).all
    }
}
