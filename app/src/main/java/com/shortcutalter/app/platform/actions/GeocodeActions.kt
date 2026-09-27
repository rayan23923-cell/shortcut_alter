package com.shortcutalter.app.platform.actions

import android.content.Context
import android.location.Geocoder
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Phase 11 of docs/IOS_SHORTCUTS_PARITY.md: address-to-coordinates geocoding via the
 * standard [Geocoder] — no API key, no network permission beyond `INTERNET` (already
 * declared for `web.get_contents`), and no location runtime permission either:
 * geocoding a typed address string isn't reading the device's own location.
 */
class GeocodeActions(private val context: Context) {

    @Suppress("DEPRECATION") // The synchronous overload is still the only one that
    // works down to minSdk 26; the API 33+ callback-based overload is additive, not a
    // replacement available across this app's whole supported range.
    val geocode = actionHandler(
        ActionDefinition(
            "location.geocode", "Get Address from Input", ActionCategory.DEVICE,
            "Looks up an address's coordinates, as a dictionary with lat/lng/address.",
            listOf(ParamSpec("address", "Address", default = "{{input}}")),
        ),
    ) { input, _ ->
        val address = input.text("address")
        if (address.isBlank()) throw ShortcutException("No address to look up")

        withContext(Dispatchers.IO) {
            val results = try {
                Geocoder(context, Locale.getDefault()).getFromLocationName(address, 1)
            } catch (e: Exception) {
                throw ShortcutException("Couldn't look up that address: ${e.message}")
            }
            val match = results?.firstOrNull() ?: throw ShortcutException("No location found for \"$address\"")
            Value.Dictionary(
                mapOf(
                    "lat" to Value.Number(match.latitude),
                    "lng" to Value.Number(match.longitude),
                    "address" to Value.Text(match.getAddressLine(0) ?: address),
                ),
            )
        }
    }

    val all = listOf(geocode)
}
