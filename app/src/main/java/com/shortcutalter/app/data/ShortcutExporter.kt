package com.shortcutalter.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.ShortcutCodec
import java.io.File

/**
 * Shares one shortcut as a `.json` file via the system share sheet, using
 * [ShortcutCodec]'s existing versioned format — no export-specific format needed.
 * This is also the practical backup/transfer story until Phase 4's cloud sync
 * exists (see `docs/ROADMAP.md`): "share to yourself" / "share to Drive" both work
 * for free through the normal share sheet.
 */
class ShortcutExporter(private val context: Context) {
    fun share(shortcut: Shortcut) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "${ExportFileName.sanitize(shortcut.name)}.json")
        file.writeText(ShortcutCodec.encode(listOf(shortcut)))

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share \"${shortcut.name}\"").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}

/** Pure logic split out so it's unit-testable without a Context, same as PhoneNumbers.sanitize. */
object ExportFileName {
    fun sanitize(name: String): String =
        name.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }.trim().ifEmpty { "Shortcut" }
}
