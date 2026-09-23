package com.shortcutalter.app.platform.actions

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

class VibrationActions(private val context: Context, private val permissions: PermissionGate) {
    private val vibrator: Vibrator
        get() = (context.getSystemService(VibratorManager::class.java)).defaultVibrator

    val vibrate = actionHandler(
        ActionDefinition(
            "device.vibrate", "Vibrate", ActionCategory.DEVICE, "Vibrates the device.",
            listOf(ParamSpec("milliseconds", "Duration (ms)", ParamKind.NUMBER, "300")),
        ),
    ) { input, ctx ->
        permissions.ensure("device.vibrate")
        val ms = input.number("milliseconds").toLong().coerceIn(1, 10_000)
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        ctx.lastResult
    }

    val all = listOf(vibrate)
}
