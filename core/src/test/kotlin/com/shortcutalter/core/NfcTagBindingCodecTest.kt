package com.shortcutalter.core

import com.shortcutalter.core.model.NfcTagBinding
import com.shortcutalter.core.model.NfcTagBindingCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NfcTagBindingCodecTest {
    @Test
    fun `round-trips nfc tag bindings`() {
        val original = listOf(
            NfcTagBinding(tagId = "04a2b3c4d5", shortcutId = "s1"),
            NfcTagBinding(tagId = "0499887766", shortcutId = "s2"),
        )
        assertEquals(original, NfcTagBindingCodec.decode(NfcTagBindingCodec.encode(original)))
    }

    @Test
    fun `rejects a future format version`() {
        assertFailsWith<IllegalArgumentException> {
            NfcTagBindingCodec.decode("""{"version":99,"bindings":[]}""")
        }
    }
}
