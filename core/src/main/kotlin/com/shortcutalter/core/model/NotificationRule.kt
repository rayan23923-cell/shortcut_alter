package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * One "when a notification arrives matching this, run that shortcut" rule. Unlike most of
 * the app's other triggers (one slot, one shortcut), notifications need many at once in
 * practice — a WhatsApp rule, a separate SMS rule, an Instagram rule, each with its own
 * shortcut and keyword — so this is a plain list entry, same shape as [NfcTagBinding].
 * [appPackage]/[keyword] are both optional, but a rule with neither fires on *every*
 * notification on the device, so the UI encourages setting at least one.
 */
@Serializable
data class NotificationRule(
    val id: String,
    val shortcutId: String,
    val appPackage: String? = null,
    val keyword: String? = null,
)
