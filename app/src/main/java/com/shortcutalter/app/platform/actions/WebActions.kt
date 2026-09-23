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

/** Intent-based actions: opening a URL and the system share sheet. Neither needs a permission. */
class WebActions(private val context: Context) {

    val openUrl = actionHandler(
        ActionDefinition(
            "web.open_url", "Open URL", ActionCategory.WEB, "Opens a link in the browser.",
            listOf(ParamSpec("url", "URL", default = "{{input}}")),
        ),
    ) { input, ctx ->
        val url = input.text("url").let { if ("://" in it) it else "https://$it" }
        launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "open that link")
        ctx.lastResult
    }

    val share = actionHandler(
        ActionDefinition(
            "web.share", "Share", ActionCategory.WEB, "Opens the system share sheet.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, ctx ->
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, input.text("text"))
        }
        launch(Intent.createChooser(intent, null), "share")
        ctx.lastResult
    }

    private fun launch(intent: Intent, verb: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            throw ShortcutException("No app on this device can $verb")
        }
        context.startActivity(intent)
    }

    val all = listOf(openUrl, share)
}
