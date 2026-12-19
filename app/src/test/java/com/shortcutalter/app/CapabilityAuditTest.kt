package com.shortcutalter.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Keeps AndroidManifest.xml honest: every <uses-permission> must be traceable to a
 * PlatformCapability entry (by the trailing `<!-- action.type -->` comment), so the
 * manifest can never silently accumulate a permission no action justifies.
 */
class CapabilityAuditTest {
    private val manifestPermissionLine = Regex("""<uses-permission[^>]*android:name="([^"]+)"[^>]*/>\s*(?:<!--\s*([\w.]+)\s*-->)?""")

    @Test
    fun `every manifest permission is tied to a declared action type`() {
        // specialFgs holds the permission of the services the Play release can leave out.
        val manifest = File("src/main/AndroidManifest.xml").readText() +
            File("src/specialFgs/AndroidManifest.xml").readText()
        val declared = com.shortcutalter.app.platform.permissions.PlatformCapabilities.all
            .map { it.permission.substringAfterLast('.') }
            .toSet()

        val untagged = manifestPermissionLine.findAll(manifest)
            .map { it.groupValues[1].substringAfterLast('.') to it.groupValues[2] }
            .filter { (_, tag) -> tag.isBlank() }
            .map { it.first }
            .toList()

        assertTrue(untagged.isEmpty(), "Manifest permissions missing an action-type comment: $untagged")

        val manifestPermissions = manifestPermissionLine.findAll(manifest)
            .map { it.groupValues[1].substringAfterLast('.') }
            .toSet()
        val undeclared = declared - manifestPermissions
        assertTrue(undeclared.isEmpty(), "PlatformCapabilities with no matching manifest entry: $undeclared")
    }
}
