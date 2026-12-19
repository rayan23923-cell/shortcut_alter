package com.shortcutalter.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets

/**
 * Keeps the user's sound effects on for audio from other apps while it runs (the effects
 * objects only live as long as this process does). It attaches to the global output mix
 * and to every session a player announces with the standard
 * [AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION] broadcast. Started and stopped
 * only by the user (sound effects screen, widget); its notification has a stop button.
 */
class SoundFxService : Service() {

    private val sessions = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            if (id <= 0) return
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> SoundFx.attach(context, id)
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> SoundFx.detach(id)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(this, sessions, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            running = false
            SoundFx.detach(0)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            GlassWidgets.refreshKind(this, GlassWidgetKind.SOUNDFX)
            return START_NOT_STICKY
        }
        startForegroundCompat()
        running = true
        // Session 0 is the global output mix: deprecated for apps, yet still honoured by
        // most devices for exactly this "effects for everything" use.
        SoundFx.attach(this, 0)
        GlassWidgets.refreshKind(this, GlassWidgetKind.SOUNDFX)
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.fx_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, SoundFxActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(this, 1, Intent(this, SoundFxService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.sym_graphic_eq)
            .setContentTitle(getString(R.string.fx_title))
            .setContentText(getString(R.string.fx_running_all_apps))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.fx_stop), stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, n)
        }
    }

    override fun onDestroy() {
        running = false
        runCatching { unregisterReceiver(sessions) }
        // Keep the player's own chain; drop the global and other apps' ones.
        SoundFx.detachForeign()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "sound_fx"
        private const val ID = 4217
        private const val ACTION_STOP = "com.shortcutalter.app.audio.FX_STOP"

        @Volatile var running = false
            private set

        fun start(context: Context) {
            if (!com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) return // service left out of this build
            runCatching { ContextCompat.startForegroundService(context, Intent(context, SoundFxService::class.java)) }
        }

        fun stop(context: Context) {
            runCatching { context.startService(Intent(context, SoundFxService::class.java).setAction(ACTION_STOP)) }
        }
    }
}
