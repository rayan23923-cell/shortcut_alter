package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/** Sets an alarm or starts a timer via the Clock app's AlarmClock intents — no permission needed. */
class AlarmActions(private val context: Context) {

    val setAlarm = actionHandler(
        ActionDefinition(
            "device.set_alarm", "Set Alarm", ActionCategory.DEVICE, "Adds an alarm in the Clock app.",
            listOf(
                ParamSpec("hour", "Hour (0-23)", ParamKind.NUMBER, "7"),
                ParamSpec("minute", "Minute (0-59)", ParamKind.NUMBER, "0"),
                ParamSpec("label", "Label", default = "Shortcut Alter"),
                ParamSpec("days", "Repeat on (optional — Mon,Wed,Fri or الأحد,الاثنين — blank = one-time)"),
            ),
        ),
    ) { input, ctx ->
        val hour = input.number("hour").toInt()
        val minute = input.number("minute").toInt()
        if (hour !in 0..23 || minute !in 0..59) throw ShortcutException("Hour must be 0-23 and minute 0-59")
        val days = AlarmDays.parse(input.text("days"))
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, input.text("label"))
            if (days.isNotEmpty()) putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, ArrayList(days))
        }
        launch(intent, "set an alarm")
        ctx.lastResult
    }

    val setTimer = actionHandler(
        ActionDefinition(
            "device.set_timer", "Set Timer", ActionCategory.DEVICE, "Starts a timer in the Clock app.",
            listOf(
                ParamSpec("seconds", "Seconds", ParamKind.NUMBER, "60"),
                ParamSpec("label", "Label", default = "Shortcut Alter"),
            ),
        ),
    ) { input, ctx ->
        val seconds = input.number("seconds").toInt()
        if (seconds <= 0) throw ShortcutException("Timer duration must be greater than 0 seconds")
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, input.text("label"))
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        launch(intent, "start a timer")
        ctx.lastResult
    }

    private fun launch(intent: Intent, verb: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) throw ShortcutException("No clock app on this device can $verb")
        context.startActivity(intent)
    }

    val all = listOf(setAlarm, setTimer)
}
