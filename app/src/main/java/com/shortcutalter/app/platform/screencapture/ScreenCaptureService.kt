package com.shortcutalter.app.platform.screencapture

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.shortcutalter.app.R

/**
 * Holds one MediaProjection as a short "capture session". The first capture needs the
 * system consent; after that the projection, virtual display and image reader stay open
 * (with this foreground notification and Android's own casting indicator visible, plus a
 * Stop button) so the next screenshots within [IDLE_STOP_MS] are taken straight from the
 * latest frame without asking again. The session ends on Stop, after the idle time, or
 * whenever Android ends the projection (e.g. on lock).
 */
class ScreenCaptureService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var latest: android.media.Image? = null
    private var width = 0
    private var height = 0
    private var stopped = false
    private val waiting = mutableListOf<(Bitmap?) -> Unit>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0,
        )
        if (intent?.action == ACTION_STOP) {
            endSession()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_RESULT_DATA, Intent::class.java) }
        val mp = data?.let {
            try { getSystemService(MediaProjectionManager::class.java).getMediaProjection(resultCode, it) } catch (e: SecurityException) { null }
        }
        if (mp == null) {
            ScreenCapture.deliver(null)
            endSession()
            return START_NOT_STICKY
        }
        projection = mp
        // Required before createVirtualDisplay on Android 14+.
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = endSession()
        }, handler)
        if (!openDisplay(mp)) {
            ScreenCapture.deliver(null)
            endSession()
            return START_NOT_STICKY
        }
        session = this
        // Give the consent dialog time to leave the screen before the first frame is used.
        grab(FIRST_SETTLE_MS) { ScreenCapture.deliver(it) }
        return START_NOT_STICKY
    }

    private fun openDisplay(mp: MediaProjection): Boolean {
        val metrics = screenMetrics()
        width = metrics.widthPixels
        height = metrics.heightPixels
        val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        reader = imageReader
        // Keep only the newest frame: a still screen sends no new frames, so a capture must
        // be able to use the last one instead of waiting.
        imageReader.setOnImageAvailableListener({ r ->
            val image = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            latest?.close()
            latest = image
        }, handler)
        display = try {
            mp.createVirtualDisplay(
                "wamid-screenshot",
                width, height, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.surface, null, handler,
            )
        } catch (e: SecurityException) {
            null
        }
        return display != null
    }

    /** Hands the newest frame to [done] after [delayMs] (so whatever opened the capture can
     * leave the screen), on the main thread. */
    fun grab(delayMs: Long = SETTLE_MS, done: (Bitmap?) -> Unit) {
        handler.post {
            if (stopped) { done(null); return@post }
            waiting += done
            handler.postDelayed({ flushWaiting() }, delayMs)
        }
    }

    private fun flushWaiting(attempt: Int = 0) {
        if (waiting.isEmpty()) return
        val image = latest
        if (image == null && attempt < 20) {
            handler.postDelayed({ flushWaiting(attempt + 1) }, 100)
            return
        }
        val bitmap = image?.let { toBitmap(it) }
        val callbacks = waiting.toList()
        waiting.clear()
        callbacks.forEach { it(bitmap) }
        handler.removeCallbacks(idleStop)
        handler.postDelayed(idleStop, IDLE_STOP_MS)
    }

    private val idleStop = Runnable { endSession() }

    private fun toBitmap(image: android.media.Image): Bitmap? = try {
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val rowPadding = plane.rowStride - pixelStride * width
        val padded = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
        plane.buffer.rewind()
        padded.copyPixelsFromBuffer(plane.buffer)
        if (rowPadding == 0) padded else Bitmap.createBitmap(padded, 0, 0, width, height).also { padded.recycle() }
    } catch (e: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private fun screenMetrics(): DisplayMetrics {
        val metrics = DisplayMetrics()
        val wm = getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            metrics.widthPixels = bounds.width()
            metrics.heightPixels = bounds.height()
            metrics.densityDpi = resources.displayMetrics.densityDpi
        } else {
            wm.defaultDisplay.getRealMetrics(metrics)
        }
        return metrics
    }

    private fun endSession() {
        if (stopped) return
        stopped = true
        if (session === this) session = null
        handler.removeCallbacksAndMessages(null)
        waiting.toList().forEach { it(null) }
        waiting.clear()
        latest?.close()
        latest = null
        display?.release()
        reader?.close()
        runCatching { projection?.stop() }
        display = null
        reader = null
        projection = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        endSession()
        super.onDestroy()
    }

    private fun buildNotification(): android.app.Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.screen_capture_channel), NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val stop = android.app.PendingIntent.getService(
            this, 1, Intent(this, ScreenCaptureService::class.java).setAction(ACTION_STOP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.screen_capture_session_title))
            .setContentText(getString(R.string.screen_capture_session_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .addAction(R.drawable.ic_notification, getString(R.string.screen_capture_stop), stop)
            .build()
    }

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val ACTION_STOP = "com.shortcutalter.app.screencapture.STOP"
        private const val CHANNEL_ID = "screen_capture"
        private const val NOTIFICATION_ID = 4931
        private const val FIRST_SETTLE_MS = 450L
        private const val SETTLE_MS = 300L
        private const val IDLE_STOP_MS = 10 * 60_000L

        /** The open capture session, if any; captures reuse it instead of asking again. */
        @Volatile var session: ScreenCaptureService? = null
            private set
    }
}
