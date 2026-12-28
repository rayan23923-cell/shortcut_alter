package com.shortcutalter.app.platform.actions

import android.content.Context
import android.provider.Settings
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlin.math.roundToInt

/**
 * Needs `WRITE_SETTINGS` — a *special* permission (see `docs/PERMISSIONS.md`'s note on
 * it) granted through a Settings screen rather than a runtime dialog, so this goes
 * through [PermissionGate.ensureWriteSettings] rather than the usual capability/
 * manifest pairing the rest of `platform/actions/` uses.
 */
class BrightnessActions(private val context: Context, private val permissions: PermissionGate) {

    val setBrightness = actionHandler(
        ActionDefinition(
            "device.set_brightness", "Set Brightness", ActionCategory.DEVICE, "Sets the screen brightness, 0-100%.",
            listOf(
                ParamSpec("percent", "Brightness %", ParamKind.NUMBER, "50"),
                // Voice "زيد الاضاءة" / "قلل الاضاءة": a step up or down from where it is now.
                ParamSpec("change", "Change by % (instead of a fixed level)", ParamKind.NUMBER, "0"),
            ),
        ),
    ) { input, ctx ->
        permissions.ensureWriteSettings()
        val change = input.value("change").asNumber() ?: 0.0
        val percent = if (change != 0.0) {
            val now = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255.0 * 100
            (now + change).coerceIn(5.0, 100.0)
        } else {
            input.number("percent")
        }
        if (percent < 0 || percent > 100) throw ShortcutException("Brightness must be between 0 and 100")
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, BrightnessLevel.fromPercent(percent))
        ctx.lastResult
    }

    val all = listOf(setBrightness)
}

/** Pure conversion split out so it's unit-testable without a Context, same as PhoneNumbers.sanitize. */
object BrightnessLevel {
    /** Maps 0-100% to Android's SCREEN_BRIGHTNESS range, 0-255. */
    fun fromPercent(percent: Double): Int = (percent / 100.0 * 255).roundToInt().coerceIn(0, 255)
}
