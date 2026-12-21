package com.shortcutalter.app.platform

import android.app.Notification
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R

/**
 * Starts that Android may refuse at runtime, wrapped so a refusal is a no-op instead of a crash.
 *
 * - Foreground services: since Android 12 a start from the background throws
 *   ForegroundServiceStartNotAllowedException (an IllegalStateException). The app process is
 *   often started in the background (widget update, alarm, boot), and ShortcutAlterApp
 *   re-launches the user's always-on services there, so every such start goes through here.
 * - startForeground inside a service: Android 14 throws SecurityException when the service's
 *   type needs a permission the user has since revoked (microphone, camera...), and an
 *   IllegalStateException when the restart came from the background. The service then stops.
 * - Activities: an implicit intent (a settings screen, mail, web search) may have no handler
 *   on some phones (Android Go, work profiles, removed browsers).
 */
object SafeStart {
    private const val TAG = "SafeStart"

    /** Returns whether the service was started. */
    fun foregroundService(context: Context, intent: Intent): Boolean = try {
        ContextCompat.startForegroundService(context, intent)
        true
    } catch (e: IllegalStateException) {
        Log.w(TAG, "Foreground service not allowed now: ${intent.component?.shortClassName}", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Foreground service refused: ${intent.component?.shortClassName}", e)
        false
    }

    /** Plain startService, which also throws from the background on Android 8+. */
    fun service(context: Context, intent: Intent): Boolean = try {
        context.startService(intent) != null
    } catch (e: IllegalStateException) {
        Log.w(TAG, "Service not allowed now: ${intent.component?.shortClassName}", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Service refused: ${intent.component?.shortClassName}", e)
        false
    }

    /**
     * Opens [intent]. When nothing can handle it, shows [failMessage] (a short "can't open
     * this on this phone" by default; 0 for silence) and returns false.
     */
    fun activity(context: Context, intent: Intent, failMessage: Int = R.string.safe_start_no_app): Boolean {
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            if (failMessage != 0) Toast.makeText(context, failMessage, Toast.LENGTH_SHORT).show()
            false
        } catch (e: SecurityException) {
            if (failMessage != 0) Toast.makeText(context, failMessage, Toast.LENGTH_SHORT).show()
            false
        }
    }
}

/**
 * Service.startForeground that stops the service instead of crashing when Android refuses it.
 * Returns whether the service is now in the foreground; on false the caller should return
 * without doing its work. [type] is a ServiceInfo.FOREGROUND_SERVICE_TYPE_* (0 = the
 * manifest's types).
 */
fun Service.enterForegroundOrStop(id: Int, notification: Notification, type: Int = 0): Boolean = try {
    if (type != 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceCompat.startForeground(this, id, notification, type)
    } else {
        startForeground(id, notification)
    }
    true
} catch (e: IllegalStateException) {
    Log.w("SafeStart", "startForeground not allowed: ${javaClass.simpleName}", e)
    stopSelf()
    false
} catch (e: SecurityException) {
    Log.w("SafeStart", "startForeground refused: ${javaClass.simpleName}", e)
    stopSelf()
    false
}
