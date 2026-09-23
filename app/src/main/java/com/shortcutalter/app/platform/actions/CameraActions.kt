package com.shortcutalter.app.platform.actions

import com.shortcutalter.app.platform.PhotoCapture
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/** Delegates to the system Camera app (no permission — it takes the photo, not us). */
class CameraActions(private val photoCapture: PhotoCapture) {

    val takePhoto = actionHandler(
        ActionDefinition(
            "device.take_photo", "Take Photo", ActionCategory.DEVICE,
            "Opens the Camera app and returns the photo taken.",
        ),
    ) { _, _ -> photoCapture.takePhoto() }

    val all = listOf(takePhoto)
}
