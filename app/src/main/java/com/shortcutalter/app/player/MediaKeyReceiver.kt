package com.shortcutalter.app.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent

/**
 * The media widget's buttons. While Wamid's own player is active they drive it; otherwise
 * they send standard media keys, so the widget also controls whatever app is playing
 * (music, podcasts, video) — without needing notification access.
 */
class MediaKeyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        if (PlayerState.state.value.active) {
            val action = when (key) {
                PREVIOUS -> PlayerService.ACTION_PREVIOUS
                NEXT -> PlayerService.ACTION_NEXT
                else -> PlayerService.ACTION_TOGGLE
            }
            runCatching { context.startService(Intent(context, PlayerService::class.java).setAction(action)) }
            return
        }
        val code = when (key) {
            PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    companion object {
        const val PREVIOUS = "previous"
        const val TOGGLE = "toggle"
        const val NEXT = "next"
        private const val EXTRA_KEY = "key"

        fun intent(context: Context, key: String): PendingIntent {
            val intent = Intent(context, MediaKeyReceiver::class.java)
                .putExtra(EXTRA_KEY, key)
                .setData(Uri.parse("shortcutalter://media-key/$key"))
            return PendingIntent.getBroadcast(context, key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
