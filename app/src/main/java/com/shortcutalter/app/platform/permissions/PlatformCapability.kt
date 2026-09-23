package com.shortcutalter.app.platform.permissions

/**
 * One runtime permission a platform action needs, plus why — shown to the user
 * before the system dialog. Every android.permission in AndroidManifest.xml must
 * be claimed by exactly one capability here (enforced by CapabilityAuditTest),
 * so the manifest never grows permissions no action actually uses.
 */
data class PlatformCapability(
    val actionType: String,
    val permission: String,
    val rationale: String,
)

object PlatformCapabilities {
    val all: List<PlatformCapability> = listOf(
        PlatformCapability("device.vibrate", android.Manifest.permission.VIBRATE, "To vibrate the device."),
        PlatformCapability("device.torch", android.Manifest.permission.CAMERA, "To control the camera flash."),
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
            "To read the device's last known location.",
        ),
    )

    private val byAction = all.associateBy { it.actionType }

    fun requiredBy(actionType: String): PlatformCapability? = byAction[actionType]
}
