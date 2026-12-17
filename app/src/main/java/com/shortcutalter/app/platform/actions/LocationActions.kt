package com.shortcutalter.app.platform.actions

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.location.LocationManagerCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * The device's location via the plain [LocationManager] (no Play services, so it works on
 * every device). Uses a recent fix when there is one (under 2 minutes old), otherwise asks
 * the network and GPS providers for a fresh one and takes the first to answer.
 */
class LocationActions(private val context: Context, private val permissions: PermissionGate) {
    private val manager get() = context.getSystemService(LocationManager::class.java)

    val getLocation = actionHandler(
        ActionDefinition(
            "device.get_location", "Get Current Location", ActionCategory.DEVICE,
            "The device's current location, as \"latitude,longitude\".",
        ),
    ) { _, _ ->
        permissions.ensure("device.get_location")
        val location = current(context, manager)
        Value.Text("${location.latitude},${location.longitude}")
    }

    val all = listOf(getLocation)

    companion object {
        private const val FRESH_MS = 2 * 60_000L
        private const val TIMEOUT_MS = 20_000L

        /** Shared with Emergency SOS and the prayer/Qibla widgets' "my location". */
        @SuppressLint("MissingPermission")
        suspend fun current(context: Context, manager: LocationManager): Location {
            if (!LocationManagerCompat.isLocationEnabled(manager)) {
                throw ShortcutException(context.getString(R.string.location_off_error))
            }
            val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
            val last = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (last != null && System.currentTimeMillis() - last.time < FRESH_MS) return last

            val live = providers.filter { it == LocationManager.NETWORK_PROVIDER || it == LocationManager.GPS_PROVIDER || it == "fused" }
            val fresh = withTimeoutOrNull(TIMEOUT_MS) { firstFix(manager, live) }
            return fresh ?: last ?: throw ShortcutException(context.getString(R.string.location_timeout_error))
        }

        @SuppressLint("MissingPermission")
        private suspend fun firstFix(manager: LocationManager, providers: List<String>): Location? {
            if (providers.isEmpty()) return null
            return withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            manager.removeUpdates(this)
                            if (cont.isActive) cont.resume(location)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                        override fun onProviderEnabled(provider: String) = Unit
                        override fun onProviderDisabled(provider: String) = Unit
                    }
                    providers.forEach { p ->
                        runCatching { manager.requestLocationUpdates(p, 0L, 0f, listener, Looper.getMainLooper()) }
                    }
                    cont.invokeOnCancellation { manager.removeUpdates(listener) }
                }
            }
        }
    }
}
