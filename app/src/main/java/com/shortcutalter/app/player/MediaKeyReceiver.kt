package com.shortcutalter.app.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import com.shortcutalter.app.audio.SoundFx
import com.shortcutalter.app.audio.SoundFxService
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.core.audio.EqPreset
import com.shortcutalter.core.audio.SoundFxSettings

/**
 * The media and sound-effect widgets' buttons. While Wamid's own player is active they
 * drive it; otherwise they send standard media keys (or, with notification access, use
 * the playing app's media session), so the widgets also control whatever app is playing.
 * Tapping a segment of a widget's bar seeks, sets the volume or the boost level.
 */
class MediaKeyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val value = intent.getIntExtra(EXTRA_VALUE, 0)
        when (key) {
            SEEK -> return seek(context, value)
            VOLUME -> return volume(context, value)
            VOLUME_UP, VOLUME_DOWN -> {
                context.getSystemService(AudioManager::class.java)?.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    if (key == VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI,
                )
                return refresh(context)
            }
            FX_POWER -> return SoundFx.update(context) { it.copy(enabled = !it.enabled) }
            FX_PRESET -> return SoundFx.update(context) {
                val all = EqPreset.entries
                val next = all[((it.preset?.ordinal ?: -1) + 1) % all.size]
                it.copy(enabled = true, preset = next)
            }
            FX_BASS -> return SoundFx.update(context) { it.copy(enabled = true, bass = cycle(it.bass)) }
            FX_VIRT -> return SoundFx.update(context) { it.copy(enabled = true, virtualizer = cycle(it.virtualizer)) }
            FX_BOOST -> return SoundFx.update(context) {
                it.copy(enabled = true, boostMb = SoundFxSettings.boostFromPercent(value))
            }
            FX_ALL_APPS -> {
                if (SoundFxService.running) {
                    SoundFxService.stop(context)
                } else {
                    SoundFx.update(context) { it.copy(enabled = true) }
                    SoundFxService.start(context)
                }
                return
            }
        }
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

    /** 0 → 330 → 660 → 1000 → 0: one tap per step on a widget. */
    private fun cycle(v: Int) = when {
        v < 330 -> 330
        v < 660 -> 660
        v < 1000 -> 1000
        else -> 0
    }

    private fun seek(context: Context, tenth: Int) {
        val fraction = tenth.coerceIn(0, SEGMENTS) / SEGMENTS.toFloat()
        val s = PlayerState.state.value
        if (s.active) {
            val pos = (s.durationMs * fraction).toInt()
            runCatching {
                context.startService(
                    Intent(context, PlayerService::class.java).setAction(PlayerService.ACTION_SEEK).putExtra(PlayerService.EXTRA_POSITION, pos),
                )
            }
            return
        }
        val c = NowPlaying.controller(context) ?: return
        val duration = c.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0
        if (duration > 0) runCatching { c.transportControls.seekTo((duration * fraction).toLong()) }
        refresh(context)
    }

    private fun volume(context: Context, tenth: Int) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        // Ten segments: the first mutes, the last is full volume.
        val target = (max * tenth.coerceIn(0, SEGMENTS - 1) + (SEGMENTS - 1) / 2) / (SEGMENTS - 1)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI) }
        refresh(context)
    }

    private fun refresh(context: Context) {
        GlassWidgets.refreshKind(context, GlassWidgetKind.MEDIA)
        GlassWidgets.refreshKind(context, GlassWidgetKind.SOUNDFX)
        GlassWidgets.refreshKind(context, GlassWidgetKind.TOGGLES)
        GlassWidgets.refreshKind(context, GlassWidgetKind.LEVEL)
    }

    companion object {
        const val PREVIOUS = "previous"
        const val TOGGLE = "toggle"
        const val NEXT = "next"
        const val SEEK = "seek"
        const val VOLUME = "volume"
        const val VOLUME_UP = "volume_up"
        const val VOLUME_DOWN = "volume_down"
        const val FX_POWER = "fx_power"
        const val FX_PRESET = "fx_preset"
        const val FX_BASS = "fx_bass"
        const val FX_VIRT = "fx_virt"
        const val FX_BOOST = "fx_boost"
        const val FX_ALL_APPS = "fx_all"
        /** Tap segments on a widget bar; value n means n/10 of the way. */
        const val SEGMENTS = 10
        private const val EXTRA_KEY = "key"
        private const val EXTRA_VALUE = "value"

        fun intent(context: Context, key: String, value: Int = 0): PendingIntent {
            val intent = Intent(context, MediaKeyReceiver::class.java)
                .putExtra(EXTRA_KEY, key)
                .putExtra(EXTRA_VALUE, value)
                .setData(Uri.parse("shortcutalter://media-key/$key/$value"))
            return PendingIntent.getBroadcast(context, (key.hashCode() * 31) + value, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
