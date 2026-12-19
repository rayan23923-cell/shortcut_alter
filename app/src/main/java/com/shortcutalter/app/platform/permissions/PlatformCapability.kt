package com.shortcutalter.app.platform.permissions

/**
 * One *runtime-dialog* permission a platform action needs, plus why — shown to the
 * user before the system dialog. `CapabilityAuditTest` enforces this list's
 * completeness in one direction only: every capability here must have a matching
 * manifest entry. It does NOT require the reverse (every manifest permission must
 * be in this list) — `WRITE_SETTINGS` is the deliberate exception, a *special*
 * permission with no runtime dialog at all, gated instead by
 * `PermissionGate.ensureWriteSettings()`. See `docs/PERMISSIONS.md`'s special-
 * permissions section before assuming this list is exhaustive.
 */
data class PlatformCapability(
    val actionType: String,
    val permission: String,
    val rationale: String,
    /** Asked for in the same dialog: Android 12+ ignores a fine-location request without coarse. */
    val alsoRequest: List<String> = emptyList(),
) {
    /** Every permission to put in one system dialog. */
    val permissions: List<String> get() = listOf(permission) + alsoRequest
}

object PlatformCapabilities {
    val all: List<PlatformCapability> = listOf(
        PlatformCapability("device.vibrate", android.Manifest.permission.VIBRATE, "To vibrate the device."),
        PlatformCapability("device.torch", android.Manifest.permission.CAMERA, "To control the camera flash."),
        PlatformCapability("media.scan_qr", android.Manifest.permission.CAMERA, "To scan QR codes and barcodes with the camera."),
        PlatformCapability(
            "interaction.notify",
            "android.permission.POST_NOTIFICATIONS",
            "To show a notification.",
        ),
        PlatformCapability(
            "communication.get_contact",
            android.Manifest.permission.READ_CONTACTS,
            "To read the chosen contact's details.",
        ),
        PlatformCapability("communication.call", android.Manifest.permission.CALL_PHONE, "To place a phone call."),
        PlatformCapability(
            "device.get_location",
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            "To read the device's location.",
            alsoRequest = listOf(android.Manifest.permission.ACCESS_COARSE_LOCATION),
        ),
        PlatformCapability(
            "trigger.wifi_connect",
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            "To detect which Wi-Fi network you're connected to.",
            alsoRequest = listOf(android.Manifest.permission.ACCESS_COARSE_LOCATION),
        ),
        PlatformCapability(
            "media.save_to_gallery",
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
            "To save the image to your Photos gallery.",
        ),
        PlatformCapability(
            "media.record_audio",
            android.Manifest.permission.RECORD_AUDIO,
            "To record audio from the microphone.",
        ),
        PlatformCapability(
            "calendar.add_event",
            android.Manifest.permission.WRITE_CALENDAR,
            "To add the event to your calendar.",
        ),
        PlatformCapability(
            "calendar.find_events",
            android.Manifest.permission.READ_CALENDAR,
            "To read your calendar's events.",
        ),
        PlatformCapability(
            "device.bluetooth_panel",
            android.Manifest.permission.BLUETOOTH_CONNECT,
            "To turn Bluetooth on.",
        ),
        PlatformCapability(
            "communication.add_favorite",
            android.Manifest.permission.WRITE_CONTACTS,
            "To mark the chosen contact as a favorite.",
        ),
    )

    private val byAction = all.associateBy { it.actionType }

    fun requiredBy(actionType: String): PlatformCapability? = byAction[actionType]
}
