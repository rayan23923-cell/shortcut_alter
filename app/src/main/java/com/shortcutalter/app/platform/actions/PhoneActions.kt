package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec

/** Places a phone call directly (ACTION_CALL, needs CALL_PHONE — see docs/PERMISSIONS.md). */
class PhoneActions(private val context: Context, private val permissions: PermissionGate) {

    val call = actionHandler(
        ActionDefinition(
            "communication.call", "Call", ActionCategory.COMMUNICATION, "Places a phone call.",
            listOf(ParamSpec("number", "Number", default = "{{input}}")),
        ),
    ) { input, ctx ->
        permissions.ensure("communication.call")
        val number = PhoneNumbers.sanitize(input.text("number"))
        if (number.isEmpty()) throw ShortcutException("No phone number given")
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) throw ShortcutException("This device can't place calls")
        context.startActivity(intent)
        ctx.lastResult
    }

    val all = listOf(call)
}
