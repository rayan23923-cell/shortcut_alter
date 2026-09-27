package com.shortcutalter.app.trigger

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.VoiceRunActivity

/**
 * Foreground service (same reason as [ShakeDetectorService]/`FloatingButtonService`: without
 * one, Android kills the process the instant it isn't visible, silently dropping a trigger
 * the user explicitly turned on) that claims a [MediaSession] purely to receive hardware
 * media-button events — it never actually plays anything. A **long press** of the headset
 * hook/play-pause button launches [VoiceRunActivity], the same voice command UI the floating
 * button's own long-press reaches; a short press is left alone entirely (not consumed) so it
 * doesn't masquerade as a real play/pause toggle for whatever's actually plugged in.
 *
 * Trade-off worth knowing: Android routes hardware media-button events to whichever
 * [MediaSession] was most recently active, not to a fixed app — if a music player is
 * actively playing when the button is pressed, its session almost always wins over this one.
 * This reliably catches the button only when nothing else is actively playing, which is
 * exactly why it's an opt-in Settings toggle ([HeadsetButtonStore]) rather than always-on.
 */
class HeadsetButtonService : Service() {
    private lateinit var mediaSession: MediaSession
    private var downAt = 0L

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        mediaSession = MediaSession(this, "HeadsetButtonService").apply {
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY_PAUSE)
                    .setState(PlaybackState.STATE_PAUSED, 0, 0f)
                    .build(),
            )
            setCallback(object : MediaSession.Callback() {
                override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                    @Suppress("DEPRECATION")
                    val event = mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                    if (event.keyCode != KeyEvent.KEYCODE_HEADSETHOOK && event.keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                        return false
                    }
                    when (event.action) {
                        KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) downAt = event.eventTime
                        KeyEvent.ACTION_UP -> {
                            if (downAt != 0L && event.eventTime - downAt >= LONG_PRESS_MS) {
                                startActivity(
                                    Intent(this@HeadsetButtonService, VoiceRunActivity::class.java)
                                        .putExtra(VoiceRunActivity.EXTRA_ANNOUNCE_READY, true)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                            downAt = 0L
                        }
                    }
                    return true
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): android.app.Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.headset_button_channel), NotificationManager.IMPORTANCE_MIN)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.headset_button_notif_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "headset_button"
        const val NOTIFICATION_ID = 4823
        const val LONG_PRESS_MS = 600L
    }
}
