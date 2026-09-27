package com.shortcutalter.app.trigger

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Opens the device's power menu (the same one a long press of the physical power/lock
 * button shows, with Restart/Power off) via
 * `AccessibilityService.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)` — the only way a
 * third-party app can reach it at all, since actually rebooting the device
 * (`android.permission.REBOOT`) is reserved for system apps. This works identically on
 * every device/OEM skin back to API 17, unlike trying to auto-tap the menu's "Restart"
 * button, whose label and layout vary per manufacturer — the user taps it themselves,
 * same as [ScreenshotAccessibilityService]'s "user turns this on once, it just works"
 * shape.
 */
class PowerMenuAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    companion object {
        @Volatile private var instance: PowerMenuAccessibilityService? = null

        /** Whether the user has turned this on in Settings > Accessibility. */
        fun isEnabled(): Boolean = instance != null

        /** `false` if the service isn't connected — never throws, so a shortcut step can
         * turn that into its own clear "turn this on first" message. */
        fun openPowerMenu(): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
        }
    }
}
