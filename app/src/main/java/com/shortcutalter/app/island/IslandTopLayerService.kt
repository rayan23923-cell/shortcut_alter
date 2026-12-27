package com.shortcutalter.app.island

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.shortcutalter.app.ReleaseFeatures

/**
 * Lets the island sit above the status bar, system pop-ups and the lock screen, the only
 * way Android offers. It asks for no events and can't read any screen; it just lends
 * [IslandOverlay] its window layer. Test builds only: [ReleaseFeatures.ISLAND_TOP].
 */
class IslandTopLayerService : AccessibilityService() {
    override fun onServiceConnected() {
        IslandController.setTopLayer(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        IslandController.setTopLayer(null)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        IslandController.setTopLayer(null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        fun isOn(context: Context): Boolean {
            if (!ReleaseFeatures.ISLAND_TOP) return false
            val me = ComponentName(context, IslandTopLayerService::class.java)
            return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
