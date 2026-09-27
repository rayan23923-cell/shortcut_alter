package com.shortcutalter.app.nlu

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.shortcutalter.app.platform.actions.PhoneNumbers
import com.shortcutalter.app.trigger.EmergencySettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Runs the `EMERGENCY_SOS` intent directly — deliberately **not** through
 * [com.shortcutalter.core.engine.ShortcutRunner]/[com.shortcutalter.app.trigger.runEphemeralShortcut]
 * like every other mapped intent in [IraqiIntentActionMapper]. Two reasons that path doesn't
 * fit here, both found while building this:
 *
 * 1. Calling/messaging are [com.shortcutalter.core.model.ActionDefinition.sensitive], so
 *    `ShortcutRunner` would ask "run this?" before each one — exactly the confirmation an
 *    emergency trigger must skip (the trigger phrase itself, e.g. "طوارئ", already *is* the
 *    user's one deliberate confirmation; a second prompt only costs time that matters here).
 * 2. Voice-triggered commands run with [com.shortcutalter.app.widget.HeadlessUserInteraction],
 *    whose `confirm()` **always returns false** by design (a background trigger must never
 *    run a sensitive step unattended) — so a sensitive step reached through the normal path
 *    would silently never fire at all here, not just prompt.
 *
 * So this fires the platform intents directly, with its own permission checks (checked, not
 * requested — see [EmergencySettingsStore]'s Settings-screen "grant" flow for the request
 * side) and its own result reporting, entirely independent of the sensitive/confirm system
 * built for user-authored shortcuts.
 */
internal object EmergencySosExecutor {
    /** What actually happened — [IraqiIntentCommand] speaks/notifies this truthfully rather
     * than a canned "done", since a genuine emergency deserves an accurate status. */
    data class Result(
        val called: Boolean,
        val messagedCount: Int,
        val locationIncluded: Boolean,
        val nothingConfigured: Boolean,
    )

    suspend fun run(context: Context, store: EmergencySettingsStore): Result {
        val called = store.callEnabled && store.emergencyNumber.isNotBlank() &&
            isGranted(context, Manifest.permission.CALL_PHONE) && placeCall(context, store.emergencyNumber)

        var messagedCount = 0
        var locationIncluded = false
        if (store.messageEnabled || store.notifyFavoritesEnabled) {
            val favorites = if (store.notifyFavoritesEnabled && isGranted(context, Manifest.permission.READ_CONTACTS)) {
                withContext(Dispatchers.IO) { favoriteContactNumbers(context) }
            } else {
                emptyList()
            }
            val recipients = mergeRecipients(
                primary = store.emergencyNumber.takeIf { store.messageEnabled },
                favorites = favorites,
            )
            if (recipients.isNotEmpty()) {
                val location = if (store.includeLocationEnabled && isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
                    lastKnownLocation(context)
                } else {
                    null
                }
                locationIncluded = location != null
                if (openMessageCompose(context, recipients, buildEmergencyMessage(store.message, location))) {
                    messagedCount = recipients.size
                }
            }
        }

        val nothingConfigured = store.emergencyNumber.isBlank() && !store.notifyFavoritesEnabled
        return Result(called, messagedCount, locationIncluded, nothingConfigured)
    }

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun placeCall(context: Context, number: String): Boolean {
        val sanitized = PhoneNumbers.sanitize(number)
        if (sanitized.isEmpty()) return false
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$sanitized")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) return false
        context.startActivity(intent)
        return true
    }

    /** Opens the Messages app with every recipient and the body pre-filled — see
     * [EmergencySettingsStore.messageEnabled]'s doc comment for why this doesn't send
     * silently. Comma-joined recipients is the same group-message convention
     * [com.shortcutalter.app.platform.actions.MessagingActions] already relies on the
     * device's own Messages app to support. */
    private fun openMessageCompose(context: Context, recipients: List<String>, body: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${recipients.joinToString(",")}"))
            .putExtra("sms_body", body)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) return false
        context.startActivity(intent)
        return true
    }

    /** [ContactsContract.CommonDataKinds.Phone]'s own content URI already joins against the
     * contacts table, so `STARRED` is queryable directly here without a separate lookup —
     * same one-query shape [com.shortcutalter.app.platform.actions.ContactActions.getPhoneNumber]
     * uses for its own by-name lookup. */
    private fun favoriteContactNumbers(context: Context): List<String> {
        val numbers = mutableListOf<String>()
        val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val selection = "${ContactsContract.CommonDataKinds.Phone.STARRED} = 1"
        context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, projection, selection, null, null)
            ?.use { cursor -> while (cursor.moveToNext()) cursor.getString(0)?.let { numbers += it } }
        return numbers.distinct()
    }

    /** Same plain [LocationManager] "last known fix" approach as
     * [com.shortcutalter.app.platform.actions.LocationActions.getLocation] — instant and
     * battery-friendly, at the cost of possible staleness; returns null (never throws) if
     * nothing's available, since a missing location must not block the rest of the SOS flow. */
    private fun lastKnownLocation(context: Context): Pair<Double, Double>? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        return manager.getProviders(true)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.let { it.latitude to it.longitude }
    }

    /** Pure — no [Context] needed, so this is unit-testable directly. */
    internal fun buildEmergencyMessage(message: String, location: Pair<Double, Double>?): String =
        if (location == null) message else "$message\nموقعي الحالي: https://maps.google.com/?q=${location.first},${location.second}"

    /** Pure — no [Context] needed. Sanitizes and dedupes, keeping [primary] first when
     * present so it isn't silently dropped as a "duplicate" of a favorite sharing the same
     * number. */
    internal fun mergeRecipients(primary: String?, favorites: List<String>): List<String> {
        val sanitizedPrimary = primary?.let(PhoneNumbers::sanitize)?.takeIf { it.isNotEmpty() }
        val sanitizedFavorites = favorites.map(PhoneNumbers::sanitize).filter { it.isNotEmpty() }
        return (listOfNotNull(sanitizedPrimary) + sanitizedFavorites).distinct()
    }
}
