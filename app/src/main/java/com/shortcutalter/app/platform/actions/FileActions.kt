package com.shortcutalter.app.platform.actions

import com.shortcutalter.app.platform.FilePicker
import com.shortcutalter.core.engine.UserCancelledException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/**
 * Phase 9 of docs/IOS_SHORTCUTS_PARITY.md: file actions via the Storage Access
 * Framework, reusing the pick/create pattern [com.shortcutalter.app.data.BackupManager]
 * and [com.shortcutalter.app.platform.DocumentImporter] already established. A user
 * dismissing the file picker mid-action cancels the whole run — the same choice
 * `interaction.ask`/`interaction.choose` already make for a dismissed prompt — rather
 * than silently continuing with stale data.
 */
class FileActions(private val filePicker: FilePicker) {

    val pick = actionHandler(
        ActionDefinition(
            "file.pick", "Get File", ActionCategory.APPS,
            "Lets the user pick a text file and returns its contents.",
        ),
    ) { _, _ -> Value.Text(filePicker.pickText() ?: throw UserCancelledException()) }

    val save = actionHandler(
        ActionDefinition(
            "file.save", "Save File", ActionCategory.APPS,
            "Lets the user pick where to save text as a file.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("filename", "Suggested file name", default = "file.txt"),
            ),
        ),
    ) { input, ctx ->
        if (!filePicker.saveText(input.text("filename"), input.text("text"))) throw UserCancelledException()
        ctx.lastResult
    }

    val makePdf = actionHandler(
        ActionDefinition(
            "file.make_pdf", "Make PDF", ActionCategory.APPS,
            "Builds a simple text PDF and lets the user pick where to save it.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("filename", "Suggested file name", default = "document.pdf"),
            ),
        ),
    ) { input, ctx ->
        val saved = filePicker.saveBytes(input.text("filename"), PdfBuilder.fromText(input.text("text")))
        if (!saved) throw UserCancelledException()
        ctx.lastResult
    }

    val zip = actionHandler(
        ActionDefinition(
            "file.zip", "Make Archive", ActionCategory.APPS,
            "Zips text into a single-entry archive and lets the user pick where to save it.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("entry_name", "Entry name inside the archive", default = "file.txt"),
                ParamSpec("filename", "Suggested archive file name", default = "archive.zip"),
            ),
        ),
    ) { input, ctx ->
        val bytes = ZipBuilder.singleEntry(input.text("entry_name"), input.text("text"))
        if (!filePicker.saveBytes(input.text("filename"), bytes)) throw UserCancelledException()
        ctx.lastResult
    }

    val unzip = actionHandler(
        ActionDefinition(
            "file.unzip", "Extract Archive", ActionCategory.APPS,
            "Lets the user pick a .zip file and returns the first text entry inside it.",
        ),
    ) { _, _ ->
        val bytes = filePicker.pickBytes() ?: throw UserCancelledException()
        Value.Text(ZipBuilder.firstEntryText(bytes))
    }

    val all = listOf(pick, save, makePdf, zip, unzip)
}
