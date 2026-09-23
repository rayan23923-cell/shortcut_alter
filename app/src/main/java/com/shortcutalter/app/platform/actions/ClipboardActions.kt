package com.shortcutalter.app.platform.actions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/** Clipboard read/write. No runtime permission on Android. */
class ClipboardActions(private val context: Context) {
    private val manager get() = context.getSystemService(ClipboardManager::class.java)

    val copy = actionHandler(
        ActionDefinition(
            "device.copy", "Copy to Clipboard", ActionCategory.DEVICE, "Copies text to the clipboard.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, _ ->
        manager.setPrimaryClip(ClipData.newPlainText("ShortcutAlter", input.text("text")))
        input.value("text")
    }

    val paste = actionHandler(
        ActionDefinition("device.paste", "Get Clipboard", ActionCategory.DEVICE, "Reads the current clipboard text."),
    ) { _, _ ->
        val text = manager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
        Value.Text(text?.toString().orEmpty())
    }

    val all = listOf(copy, paste)
}
