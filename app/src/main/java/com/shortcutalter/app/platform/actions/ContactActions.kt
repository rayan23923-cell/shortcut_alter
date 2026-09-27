package com.shortcutalter.app.platform.actions

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.ContactsContract
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Looks up a contact's phone number by display name. Needs READ_CONTACTS. */
class ContactActions(private val context: Context, private val permissions: PermissionGate) {

    val getPhoneNumber = actionHandler(
        ActionDefinition(
            "communication.get_contact", "Get Contact's Number", ActionCategory.COMMUNICATION,
            "Looks up a contact's phone number by name.",
            listOf(ParamSpec("name", "Contact name", default = "{{input}}")),
        ),
    ) { input, _ ->
        permissions.ensure("communication.get_contact")
        val name = input.text("name")
        withContext(Dispatchers.IO) {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            context.contentResolver.query(uri, projection, selection, arrayOf("%$name%"), null)?.use { cursor ->
                if (cursor.moveToFirst()) Value.Text(cursor.getString(0)) else Value.Empty
            } ?: Value.Empty
        }
    }

    /** `STARRED` is a plain column on the `Contacts` table itself — needs `WRITE_CONTACTS`
     * (a normal runtime-dialog permission, unlike the block/unblock actions below). */
    val addToFavorites = actionHandler(
        ActionDefinition(
            "communication.add_favorite", "Add Contact to Favorites", ActionCategory.COMMUNICATION,
            "Marks a contact as a favorite, by name.",
            listOf(ParamSpec("name", "Contact name", default = "{{input}}")),
        ),
    ) { input, ctx ->
        permissions.ensure("communication.add_favorite")
        val name = input.text("name")
        withContext(Dispatchers.IO) {
            val projection = arrayOf(ContactsContract.Contacts._ID)
            val selection = "${ContactsContract.Contacts.DISPLAY_NAME} LIKE ?"
            val contactId = context.contentResolver
                .query(ContactsContract.Contacts.CONTENT_URI, projection, selection, arrayOf("%$name%"), null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
                ?: throw ShortcutException("No contact named \"$name\" was found")
            val values = ContentValues().apply { put(ContactsContract.Contacts.STARRED, 1) }
            context.contentResolver.update(
                ContactsContract.Contacts.CONTENT_URI, values,
                "${ContactsContract.Contacts._ID} = ?", arrayOf(contactId.toString()),
            )
        }
        ctx.lastResult
    }

    /** `BlockedNumberContract` needs no manifest permission at all — any app can insert/
     * delete rows here (a system content provider, not the caller's own data) as long as
     * [BlockedNumberContract.canCurrentUserBlockNumbers] is true, which fails only for
     * secondary/guest users on some devices — not something a runtime dialog could grant
     * anyway. No special "turn this on in Settings" step either, unlike this app's other
     * special-access features; it's a plain runtime capability check. */
    val blockNumber = actionHandler(
        ActionDefinition(
            "communication.block_number", "Block Phone Number", ActionCategory.COMMUNICATION,
            "Blocks calls and texts from a phone number.",
            listOf(ParamSpec("number", "Number", default = "{{input}}")),
            sensitive = true,
        ),
    ) { input, ctx ->
        if (!BlockedNumberContract.canCurrentUserBlockNumbers(context)) {
            throw ShortcutException("This device account can't block numbers")
        }
        val number = PhoneNumbers.sanitize(input.text("number"))
        if (number.isEmpty()) throw ShortcutException("No phone number given")
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply { put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) }
            context.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values)
        }
        ctx.lastResult
    }

    val unblockNumber = actionHandler(
        ActionDefinition(
            "communication.unblock_number", "Unblock Phone Number", ActionCategory.COMMUNICATION,
            "Removes a phone number from the block list.",
            listOf(ParamSpec("number", "Number", default = "{{input}}")),
        ),
    ) { input, ctx ->
        val number = PhoneNumbers.sanitize(input.text("number"))
        if (number.isEmpty()) throw ShortcutException("No phone number given")
        withContext(Dispatchers.IO) {
            context.contentResolver.delete(
                BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                "${BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER} = ?",
                arrayOf(number),
            )
        }
        ctx.lastResult
    }

    val all = listOf(getPhoneNumber, addToFavorites, blockNumber, unblockNumber)
}
