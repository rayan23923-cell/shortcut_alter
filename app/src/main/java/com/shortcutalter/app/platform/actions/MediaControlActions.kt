package com.shortcutalter.app.platform.actions

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/**
 * Play/pause/skip control over whatever media app currently holds the active media
 * session — dispatched as a synthetic media-button press via [AudioManager.dispatchMediaKeyEvent],
 * the same mechanism a real headset/Bluetooth play-pause button uses. No permission needed
 * (same as [VolumeActions]): this is a normal `AudioManager` API, not a dangerous one, and
 * the key event is simply routed to whichever app most recently registered a media session —
 * this app never picks the target itself, so it can't control which player answers if more
 * than one is active.
 */
class MediaControlActions(private val context: Context) {
    private val manager get() = context.getSystemService(AudioManager::class.java)

    val control = actionHandler(
        ActionDefinition(
            "media.control", "Media Control", ActionCategory.DEVICE,
            "Sends a play/pause/next/previous command to whatever app is currently playing media.",
            listOf(ParamSpec("command", "Command", ParamKind.CHOICE, "Play", listOf("Play", "Pause", "Next", "Previous"))),
        ),
    ) { input, ctx ->
        val keyCode = when (input.text("command")) {
            "Play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "Pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "Next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        dispatchMediaKey(keyCode)
        ctx.lastResult
    }

    /** [AudioManager.adjustStreamVolume] steps the media volume by one system-defined
     * increment, same as a physical volume button press — unlike [VolumeActions.setVolume]
     * (an absolute 0-100%), this needs no prior "what's the current volume" step. */
    val adjustVolume = actionHandler(
        ActionDefinition(
            "device.adjust_volume", "Adjust Volume", ActionCategory.DEVICE,
            "Steps the media volume up or down by one increment, like a physical volume button.",
            listOf(ParamSpec("direction", "Direction", ParamKind.CHOICE, "Up", listOf("Up", "Down"))),
        ),
    ) { input, ctx ->
        val direction = if (input.text("direction") == "Up") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        ctx.lastResult
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val eventTime = android.os.SystemClock.uptimeMillis()
        manager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        manager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
    }

    val all = listOf(control, adjustVolume)
}
