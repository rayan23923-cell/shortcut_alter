package com.shortcutalter.app.trigger

import com.shortcutalter.app.platform.enterForegroundOrStop
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * A foreground service — the only way to watch the accelerometer continuously on
 * Android, since (unlike boot/charger/airplane-mode) there is no system broadcast for
 * "the device was shaken". Only runs while the user has explicitly assigned a shortcut
 * to shake (see [ShakeTriggerStore]/`LibraryScreen`'s "Run on Shake" menu item) — this
 * app never starts it silently, so the required persistent notification is always an
 * honest reflection of "this is listening right now", not a surprise.
 */
class ShakeDetectorService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var lastShakeAt = 0L

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        if (!enterForegroundOrStop(NOTIFICATION_ID, buildNotification())) return
        sensorManager.registerListener(
            this,
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorManager.SENSOR_DELAY_NORMAL,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
        val threshold = ShakeTriggerStore(this).thresholdG
        if (gForce > 1.2) Log.d("ShakeDetector", "gForce=$gForce (threshold=$threshold)")
        if (gForce < threshold) return
        val now = System.currentTimeMillis()
        if (now - lastShakeAt < COOLDOWN_MS) return
        lastShakeAt = now
        Log.d("ShakeDetector", "shake detected, gForce=$gForce")
        runAssignedShortcut()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun runAssignedShortcut() {
        val store = ShakeTriggerStore(this)
        if (store.opensAssistant) {
            AssistantLauncher.open(this, AssistantLauncher.Source.SHAKE)
            return
        }
        val container = (application as ShortcutAlterApp).container
        val shortcutId = ShakeTriggerStore(this).get() ?: return.also { Log.d("ShakeDetector", "no shortcut assigned") }
        val shortcut = container.repository.get(shortcutId)?.takeIf { it.enabled } ?: return.also { Log.d("ShakeDetector", "shortcut $shortcutId not found or turned off") }
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.runner.run(shortcut, HeadlessUserInteraction(this@ShakeDetectorService), Value.Empty)
                Log.d("ShakeDetector", "run() completed")
            } catch (e: Exception) {
                Log.e("ShakeDetector", "run() threw", e)
            }
        }
    }

    private fun buildNotification(): android.app.Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.shake_trigger_channel), NotificationManager.IMPORTANCE_MIN)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.shake_trigger_notif_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "shake_trigger"
        const val NOTIFICATION_ID = 4821
        const val COOLDOWN_MS = 1500L
    }
}
