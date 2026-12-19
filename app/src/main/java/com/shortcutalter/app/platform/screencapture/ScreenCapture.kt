package com.shortcutalter.app.platform.screencapture

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * "Take Screenshot" via MediaProjection — the system's own screen-capture API.
 *
 * This replaced an AccessibilityService-based capture: Google Play only allows the
 * Accessibility API for features that genuinely help users with disabilities, and apps
 * using it for anything else (a screenshot action included) get rejected. MediaProjection
 * is the sanctioned route; the trade-off is that Android shows its own "start recording
 * or casting?" consent dialog on every capture (since Android 14 a consent is single-use),
 * which is also what keeps it Play-compliant.
 *
 * Flow: [capture] launches the translucent [ScreenCaptureActivity] → it asks for consent →
 * on approval it hands the result to [ScreenCaptureService] (a foreground service of type
 * `mediaProjection`, mandatory since Android 14) → the service grabs one frame and
 * [deliver]s it back here. The service then keeps the session open for a while (see
 * [ScreenCaptureService]), so repeated captures don't ask for consent each time.
 */
object ScreenCapture {
    @Volatile private var pending: CompletableDeferred<Bitmap?>? = null

    /** Null if the user declined, or the capture failed or timed out. */
    suspend fun capture(context: Context): Bitmap? {
        // The previous screenshot's floating preview must not end up in this one.
        ScreenshotThumbnail.hideNow()
        val deferred = CompletableDeferred<Bitmap?>()
        synchronized(this) {
            pending?.complete(null)
            pending = deferred
        }
        val open = ScreenCaptureService.session
        if (open != null) {
            // A session from an earlier consent is still running: no dialog this time.
            open.grab { deliver(it) }
        } else {
            context.startActivity(
                Intent(context, ScreenCaptureActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
        }
        return try {
            withTimeoutOrNull(TIMEOUT_MS) { deferred.await() }
        } finally {
            synchronized(this) { if (pending === deferred) pending = null }
        }
    }

    internal fun deliver(bitmap: Bitmap?) {
        synchronized(this) {
            pending?.complete(bitmap)
            pending = null
        }
    }

    // Long enough for a user to read and answer the consent dialog.
    private const val TIMEOUT_MS = 60_000L
}
