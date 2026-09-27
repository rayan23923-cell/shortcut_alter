package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * One "when a notification arrives matching this, run that shortcut" rule. Unlike most of
 * the app's other triggers (one slot, one shortcut), notifications need many at once in
 * practice — a WhatsApp rule, a separate SMS rule, an Instagram rule, each with its own
 * shortcut and keyword — so this is a plain list entry, same shape as [NfcTagBinding].
 * [appPackages]/[keyword] are both optional, but a rule with neither fires on *every*
 * notification on the device, so the UI encourages setting at least one.
 *
 * [appPackage] is the original single-package field, kept only so a rule saved before
 * multi-app selection existed still decodes and still filters correctly — the UI/matcher
 * both read [effectiveAppPackages] rather than either field directly. A rule edited after
 * this exists always writes [appPackages] and leaves [appPackage] null going forward.
 */
@Serializable
data class NotificationRule(
    val id: String,
    val shortcutId: String,
    val appPackage: String? = null,
    val appPackages: List<String> = emptyList(),
    val keyword: String? = null,
) {
    /** [appPackages] when set, else the pre-multi-select [appPackage] as a single-item
     * list, else empty (no app filter — matches every app). */
    val effectiveAppPackages: List<String>
        get() = appPackages.ifEmpty { listOfNotNull(appPackage) }
}
