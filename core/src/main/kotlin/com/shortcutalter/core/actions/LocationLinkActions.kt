package com.shortcutalter.core.actions

import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import java.net.URLEncoder

/**
 * Phase 11 of docs/IOS_SHORTCUTS_PARITY.md: Google Maps link-building — pure text/URL
 * construction, no location API or permission involved, so these live in `:core` next
 * to `TextToolsActions` rather than `:app/platform/actions`. Opening the resulting
 * link is `web.open_url`'s job, already shipped — these two just build it.
 */
object LocationLinkActions {

    val mapsLink = actionHandler(
        ActionDefinition(
            "location.maps_link", "Get Maps Link", ActionCategory.WEB,
            "Builds a Google Maps link for an address or \"latitude,longitude\" pair.",
            listOf(ParamSpec("query", "Address or \"lat,lng\"", default = "{{input}}")),
        ),
    ) { input, _ ->
        val query = URLEncoder.encode(input.text("query"), "UTF-8")
        Value.Text("https://www.google.com/maps/search/?api=1&query=$query")
    }

    val directionsLink = actionHandler(
        ActionDefinition(
            "location.directions_link", "Get Directions Link", ActionCategory.WEB,
            "Builds a Google Maps directions link to a destination, optionally from a given origin.",
            listOf(
                ParamSpec("destination", "Destination (address or \"lat,lng\")", default = "{{input}}"),
                ParamSpec("origin", "Origin (optional — defaults to current location)"),
                ParamSpec("mode", "Travel mode", ParamKind.CHOICE, "driving", listOf("driving", "walking", "bicycling", "transit")),
            ),
        ),
    ) { input, _ ->
        val destination = URLEncoder.encode(input.text("destination"), "UTF-8")
        val origin = input.text("origin")
        val originParam = if (origin.isNotBlank()) "&origin=${URLEncoder.encode(origin, "UTF-8")}" else ""
        Value.Text(
            "https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=${input.text("mode")}$originParam",
        )
    }

    val all = listOf(mapsLink, directionsLink)
}
