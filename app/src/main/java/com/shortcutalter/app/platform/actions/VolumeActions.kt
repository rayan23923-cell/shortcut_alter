package com.shortcutalter.app.platform.actions

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlin.math.roundToInt

/** Media volume control. No permission needed for STREAM_MUSIC on the current app's behalf. */
class VolumeActions(private val context: Context) {
    private val manager get() = context.getSystemService(AudioManager::class.java)

    val setVolume = actionHandler(
        ActionDefinition(
            "device.set_volume", "Set Volume", ActionCategory.DEVICE, "Sets the media volume, 0-100%.",
            listOf(ParamSpec("percent", "Volume %", ParamKind.NUMBER, "50")),
        ),
    ) { input, ctx ->
        val percent = input.number("percent")
        if (percent < 0 || percent > 100) throw ShortcutException("Volume must be between 0 and 100")
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, (max * (percent / 100.0)).roundToInt(), 0)
        ctx.lastResult
    }

    val getVolume = actionHandler(
        ActionDefinition("device.get_volume", "Get Volume", ActionCategory.DEVICE, "The current media volume, 0-100%."),
    ) { _, _ ->
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        Value.Number(if (max > 0) current * 100.0 / max else 0.0)
    }

    /** Silent/vibrate needs "Do Not Disturb access" — a special permission (no runtime
     * dialog, no manifest entry) since Android 6, the same shape as `WRITE_SETTINGS`: the
     * user grants it once from Settings > Sound > Do Not Disturb access, then this keeps
     * working silently after that. Switching to/from Normal doesn't strictly require the
     * permission, but checking it uniformly for all three modes keeps the error message
     * (and the "did I turn this on yet?" mental model) the same regardless of target mode.
     * `sensitive = true`: silencing the ringer unattended risks a missed call the user
     * never meant to silence, so [ShortcutRunner][com.shortcutalter.core.engine.ShortcutRunner]
     * confirms before it runs, same as [PhoneActions.call]/[ContactActions.blockNumber]. */
    val setRingerMode = actionHandler(
        ActionDefinition(
            "device.set_ringer_mode", "Set Ringer Mode", ActionCategory.DEVICE,
            "Switches the ringer between silent, vibrate, and normal.",
            listOf(ParamSpec("mode", "Mode", ParamKind.CHOICE, "Normal", listOf("Silent", "Vibrate", "Normal"))),
            sensitive = true,
        ),
    ) { input, ctx ->
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            throw ShortcutException(
                "Changing the ringer mode needs \"Do Not Disturb access\" turned on for Shortcut Alter — " +
                    "turn it on in Settings > Sound > Do Not Disturb access, then run this again.",
            )
        }
        manager.ringerMode = when (input.text("mode")) {
            "Silent" -> AudioManager.RINGER_MODE_SILENT
            "Vibrate" -> AudioManager.RINGER_MODE_VIBRATE
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        ctx.lastResult
    }

    val all = listOf(setVolume, getVolume, setRingerMode)
}
