package com.shortcutalter.app.nlu

import kotlin.test.Test
import kotlin.test.assertEquals

/** [EmergencySosExecutor.buildEmergencyMessage]/[EmergencySosExecutor.mergeRecipients] are
 * pure (no Context dependency), so these run as plain JVM unit tests. The rest of the
 * executor (placing the call, opening Messages, reading contacts/location) needs real
 * Android framework classes (Intent, ContentResolver, LocationManager) and has no dedicated
 * test here, same as [com.shortcutalter.app.platform.actions.PhoneActions]/
 * [com.shortcutalter.app.platform.actions.MessagingActions]/
 * [com.shortcutalter.app.platform.actions.ContactActions] — verified via the Android build
 * + manual review instead. */
class EmergencySosExecutorTest {
    @Test
    fun `message with no location is returned unchanged`() {
        assertEquals("test message", EmergencySosExecutor.buildEmergencyMessage("test message", null))
    }

    @Test
    fun `message with a location appends a maps link`() {
        val result = EmergencySosExecutor.buildEmergencyMessage("test message", 33.3 to 44.4)
        assertEquals("test message\nموقعي الحالي: https://maps.google.com/?q=33.3,44.4", result)
    }

    @Test
    fun `recipients keep the primary number first and drop blanks`() {
        assertEquals(
            listOf("+9647701234567", "+9647709876543"),
            EmergencySosExecutor.mergeRecipients("+964 770 123 4567", listOf("+964 770 987 6543")),
        )
    }

    @Test
    fun `recipients with no primary number just uses favorites`() {
        assertEquals(listOf("12345"), EmergencySosExecutor.mergeRecipients(null, listOf("12345")))
    }

    @Test
    fun `duplicate numbers between primary and favorites are not repeated`() {
        assertEquals(listOf("12345"), EmergencySosExecutor.mergeRecipients("12345", listOf("12345")))
    }

    @Test
    fun `a blank primary number is dropped, not kept as an empty recipient`() {
        assertEquals(listOf("12345"), EmergencySosExecutor.mergeRecipients("", listOf("12345")))
    }

    @Test
    fun `no recipients at all returns an empty list`() {
        assertEquals(emptyList(), EmergencySosExecutor.mergeRecipients(null, emptyList()))
    }
}
