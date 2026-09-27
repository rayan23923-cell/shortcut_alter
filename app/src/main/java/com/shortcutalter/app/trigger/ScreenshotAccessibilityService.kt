package com.shortcutalter.app.trigger

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import com.shortcutalter.app.widget.FloatingButtonService
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Takes a screenshot on demand via `AccessibilityService.takeScreenshot` (API 30+) — the
 * only way a third-party app can capture the whole screen without an interactive
 * per-capture consent dialog (`MediaProjection`'s only alternative). Same "special
 * permission, no runtime dialog" shape as [NotificationTriggerService]: the user turns
 * this on once from Settings > Accessibility, and it silently keeps working after that.
 *
 * The service instance is only needed as the thing `takeScreenshot` is called on — it does
 * nothing with the events an accessibility service normally exists to observe, so
 * [onAccessibilityEvent] is a no-op.
 */
class ScreenshotAccessibilityService : AccessibilityService() {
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
        @Volatile private var instance: ScreenshotAccessibilityService? = null

        /** Whether the user has turned this on in Settings > Accessibility — the special
         * permission itself, same idea as [NotificationTriggerService.isEnabled]. */
        fun isEnabled(): Boolean = instance != null

        /** Null on any failure: pre-API-30, the service was turned off between the
         * [isEnabled] check and now, or the platform call itself failed. */
        suspend fun capture(): Bitmap? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
            val service = instance ?: return null
            // "لايظهر الروبوت عند تصوير او لقطة الشاشة" — the floating robot is drawn on
            // top of every other window, so without hiding it first it would show up
            // inside whatever this captures. A short delay lets the window manager
            // actually drop it from the next composited frame before takeScreenshot()
            // reads that frame; always restored in `finally`, success or failure alike.
            FloatingButtonService.hideForCapture()
            return try {
                delay(HIDE_SETTLE_MS)
                suspendCancellableCoroutine { cont ->
                    service.takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        service.mainExecutor,
                        object : AccessibilityService.TakeScreenshotCallback {
                            override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                                val hardwareBuffer = screenshot.hardwareBuffer
                                val hardwareBitmap = Bitmap.wrapHardwareBuffer(hardwareBuffer, screenshot.colorSpace)
                                hardwareBuffer.close()
                                val bitmap = hardwareBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                hardwareBitmap?.recycle()
                                cont.resume(bitmap)
                            }

                            override fun onFailure(errorCode: Int) {
                                cont.resume(null)
                            }
                        },
                    )
                }
            } finally {
                FloatingButtonService.showAfterCapture()
            }
        }

        private const val HIDE_SETTLE_MS = 80L
    }
}
