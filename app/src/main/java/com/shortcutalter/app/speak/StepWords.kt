package com.shortcutalter.app.speak

import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.core.model.ActionStep

/**
 * The everyday steps as one plain phrase ("يعلي الصوت"), because a draft is read out loud before
 * saving. Null for the rest, which show their catalog title and values.
 */
object StepWords {
    fun of(context: Context, step: ActionStep): String? {
        fun p(key: String) = step.params[key].orEmpty()
        fun say(id: Int, vararg args: Any) = context.getString(id, *args)
        return when (step.type) {
            "device.torch" -> when (p("on")) { "On" -> say(R.string.step_torch_on); "Off" -> say(R.string.step_torch_off); else -> null }
            "device.adjust_volume" -> when (p("direction")) { "Up" -> say(R.string.step_volume_up); "Down" -> say(R.string.step_volume_down); else -> null }
            "device.set_volume" -> p("percent").toIntOrNull()?.let { if (it == 0) say(R.string.step_mute) else say(R.string.step_volume, it.toString()) }
            "device.set_brightness" -> {
                val change = p("change").toIntOrNull() ?: 0
                if (change != 0) say(if (change > 0) R.string.step_brighter else R.string.step_dimmer)
                else p("percent").toIntOrNull()?.let { say(R.string.step_brightness, it.toString()) }
            }
            "device.set_ringer_mode" -> when (p("mode").lowercase()) {
                "silent" -> say(R.string.step_silent)
                "vibrate" -> say(R.string.step_vibrate_mode)
                "normal", "ring" -> say(R.string.step_ring)
                else -> null
            }
            "media.control" -> when (p("command")) {
                "Play" -> say(R.string.step_play)
                "Pause" -> say(R.string.step_pause)
                "Next" -> say(R.string.step_next)
                "Previous" -> say(R.string.step_previous)
                else -> null
            }
            "apps.open_app" -> p("name").takeIf { it.isNotBlank() }?.let { say(R.string.step_open_app, it) }
            "device.wifi_panel" -> say(R.string.step_wifi)
            "device.bluetooth_panel" -> say(R.string.step_bluetooth)
            "device.vibrate" -> say(R.string.step_buzz)
            "device.battery_level" -> say(R.string.step_battery)
            "interaction.show_result" -> say(R.string.step_show).takeIf { p("text").isBlank() || p("text").startsWith("{{") }
            "interaction.notify" -> p("text").takeIf { it.isNotBlank() && "{{" !in it }?.let { say(R.string.step_notify, it) }
            "media.speak_text" -> p("text").takeIf { it.isNotBlank() && "{{" !in it }?.let { say(R.string.step_speak, it) }
            else -> null
        }
    }
}
