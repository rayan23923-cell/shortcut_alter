package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/** Maps one scanned NFC tag's id to the shortcut it runs. Unlike the other Phase 3
 * triggers, this supports many bindings — physically, "one tag per shortcut" is the
 * realistic use case (tags placed around a home/office), not "one slot for the app". */
@Serializable
data class NfcTagBinding(val tagId: String, val shortcutId: String)
