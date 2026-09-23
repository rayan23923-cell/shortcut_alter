package com.shortcutalter.app.platform.actions

import android.content.Context
import android.provider.ContactsContract
import com.shortcutalter.app.platform.permissions.PermissionGate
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

    val all = listOf(getPhoneNumber)
}
