package com.shortcutalter.core

import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LocationLinkActionsTest {
    private val runner = ShortcutRunner(registry)

    private suspend fun run(vararg steps: com.shortcutalter.core.model.ActionStep) =
        runner.run(shortcut(*steps), FakeInteraction())

    private fun RunResult.output(): Value = assertIs<RunResult.Success>(this).output

    @Test
    fun `maps_link builds a search URL from an address`() = runTest {
        val result = run(step("location.maps_link", "query" to "1600 Amphitheatre Pkwy"))
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=1600+Amphitheatre+Pkwy",
            result.output().asText(),
        )
    }

    @Test
    fun `maps_link builds a search URL from coordinates`() = runTest {
        val result = run(step("location.maps_link", "query" to "37.4220,-122.0841"))
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=37.4220%2C-122.0841",
            result.output().asText(),
        )
    }

    @Test
    fun `directions_link builds a URL with destination and default driving mode`() = runTest {
        val result = run(step("location.directions_link", "destination" to "Cairo"))
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=Cairo&travelmode=driving",
            result.output().asText(),
        )
    }

    @Test
    fun `directions_link includes an origin when given`() = runTest {
        val result = run(
            step(
                "location.directions_link",
                "destination" to "Cairo",
                "origin" to "Riyadh",
                "mode" to "transit",
            ),
        )
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=Cairo&travelmode=transit&origin=Riyadh",
            result.output().asText(),
        )
    }
}
