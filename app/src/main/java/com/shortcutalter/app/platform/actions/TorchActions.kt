package com.shortcutalter.app.platform.actions

import android.content.Context
import android.hardware.camera2.CameraManager
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

class TorchActions(private val context: Context, private val permissions: PermissionGate) {
    private val manager get() = context.getSystemService(CameraManager::class.java)
    private val cameraId: String?
        get() = manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }

    val setTorch = actionHandler(
        ActionDefinition(
            "device.torch", "Set Flashlight", ActionCategory.DEVICE, "Turns the flashlight on or off.",
            listOf(ParamSpec("on", "State", ParamKind.CHOICE, "On", listOf("On", "Off"))),
        ),
    ) { input, ctx ->
        permissions.ensure("device.torch")
        val id = cameraId ?: throw ShortcutException("This device has no flash")
        try {
            manager.setTorchMode(id, input.text("on") == "On")
        } catch (e: Exception) {
            throw ShortcutException("Couldn't control the flashlight: ${e.message}")
        }
        ctx.lastResult
    }

    val all = listOf(setTorch)
}
