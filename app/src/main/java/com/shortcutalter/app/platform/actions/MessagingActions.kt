package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/** Composes an SMS or email via ACTION_SENDTO — delegates to the Messages/Mail app, so no permission is needed. */
class MessagingActions(private val context: Context) {

    val sendSms = actionHandler(
        ActionDefinition(
            "communication.send_sms", "Send Message", ActionCategory.COMMUNICATION,
            "Opens Messages with the text pre-filled to a recipient.",
            listOf(
                ParamSpec("to", "To (phone number)"),
                ParamSpec("body", "Message", ParamKind.MULTILINE, "{{input}}"),
            ),
        ),
    ) { input, ctx ->
        val to = PhoneNumbers.sanitize(input.text("to"))
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$to")).putExtra("sms_body", input.text("body"))
        launch(intent, "send a message")
        ctx.lastResult
    }

    val sendEmail = actionHandler(
        ActionDefinition(
            "communication.send_email", "Send Email", ActionCategory.COMMUNICATION,
            "Opens Mail with a message pre-filled.",
            listOf(
                ParamSpec("to", "To"),
                ParamSpec("subject", "Subject"),
                ParamSpec("body", "Body", ParamKind.MULTILINE, "{{input}}"),
            ),
        ),
    ) { input, ctx ->
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${input.text("to")}"))
            .putExtra(Intent.EXTRA_SUBJECT, input.text("subject"))
            .putExtra(Intent.EXTRA_TEXT, input.text("body"))
        launch(intent, "send an email")
        ctx.lastResult
    }

    private fun launch(intent: Intent, verb: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) throw ShortcutException("No app on this device can $verb")
        context.startActivity(intent)
    }

    val all = listOf(sendSms, sendEmail)
}
