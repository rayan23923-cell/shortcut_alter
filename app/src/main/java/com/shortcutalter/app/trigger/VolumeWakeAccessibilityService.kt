package com.shortcutalter.app.trigger

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.shortcutalter.app.widget.VoiceRunActivity

/**
 * Wakes the robot (mic on, "أنا جاهز") on a press of either volume button —
 * an [AccessibilityService] requesting `FLAG_REQUEST_FILTER_KEY_EVENTS` is the only way a
 * third-party app can intercept a hardware key system-wide without root. The power key is
 * deliberately excluded from this by the platform for security (no accessibility service
 * ever sees it) — the same reason there's no equivalent trigger here for a long-press of
 * the lock button; volume keys are the ones apps like "volume button camera shutter"
 * already rely on this exact mechanism for.
 *
 * Two separate opt-ins gate this, same shape as [ScreenshotAccessibilityService]'s own
 * special permission: the user turns the service on once in Settings > Accessibility (so
 * Android starts delivering key events here at all), then separately flips
 * [VolumeWakeStore.enabled] in this app's own Settings — turning the system permission on
 * by itself never silently starts hijacking the volume buttons.
 *
 * Consuming the event (returning `true`) is what stops it from *also* changing the media/
 * ringer volume — accepted, since a volume press that's busy waking the robot obviously
 * isn't a volume-adjustment gesture at the same time.
 */
class VolumeWakeAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP && event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (!VolumeWakeStore(this).enabled) return false
        // Only the initial key-down starts anything — a held button repeats ACTION_DOWN
        // with repeatCount > 0, and the matching ACTION_UP would otherwise launch a second
        // (redundant) voice session right as the first one is starting.
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            startActivity(
                Intent(this, VoiceRunActivity::class.java)
                    .putExtra(VoiceRunActivity.EXTRA_ANNOUNCE_READY, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return true
    }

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
        @Volatile private var instance: VolumeWakeAccessibilityService? = null

        /** Whether the user has turned this on in Settings > Accessibility — the special
         * permission itself, same idea as [ScreenshotAccessibilityService.isEnabled]. */
        fun isEnabled(): Boolean = instance != null
    }
}
