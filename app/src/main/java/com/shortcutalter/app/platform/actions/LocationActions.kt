package com.shortcutalter.app.platform.actions

import android.content.Context
import android.location.LocationManager
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/**
 * Reads the device's last known location via the plain [LocationManager] — deliberately
 * not FusedLocationProviderClient/Play Services, to avoid pulling in a Google Play
 * Services dependency for one action and to keep working on devices without it.
 * This returns the last *known* fix rather than requesting a fresh one: instant and
 * battery-friendly, at the cost of possible staleness if no app has used location
 * recently. Needs ACCESS_FINE_LOCATION.
 */
class LocationActions(private val context: Context, private val permissions: PermissionGate) {
    private val manager get() = context.getSystemService(LocationManager::class.java)

    val getLocation = actionHandler(
        ActionDefinition(
            "device.get_location", "Get Current Location", ActionCategory.DEVICE,
            "The device's last known location, as \"latitude,longitude\".",
        ),
    ) { _, _ ->
        permissions.ensure("device.get_location")
        val location = manager.getProviders(true)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?: throw ShortcutException("No known location yet — open Maps once to get a GPS fix, then retry")
        Value.Text("${location.latitude},${location.longitude}")
    }

    val all = listOf(getLocation)
}
