package com.shortcutalter.app.platform.actions

import com.shortcutalter.core.engine.ShortcutException
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure zip/unzip logic (plain `java.util.zip`, no Android or external dependency),
 * split out so it's unit-testable without Android — same shape as
 * [PhoneNumbers.sanitize]/[UrlNormalizer.withScheme]. Single-entry archives only:
 * there's no generic multi-file [com.shortcutalter.core.engine.Value] type yet (only
 * [com.shortcutalter.core.engine.Value.Image] for a single file-by-URI), so a real
 * "zip several files" action waits on that.
 */
object ZipBuilder {
    fun singleEntry(entryName: String, text: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(entryName))
            zip.write(text.toByteArray())
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    /** The first entry's contents, decoded as text. Throws (a user-facing
     * [ShortcutException]) if the archive has no entries or isn't a valid zip. */
    fun firstEntryText(zipBytes: ByteArray): String {
        try {
            ZipInputStream(zipBytes.inputStream()).use { zip ->
                zip.nextEntry ?: throw ShortcutException("That archive is empty")
                return zip.readBytes().decodeToString()
            }
        } catch (e: ShortcutException) {
            throw e
        } catch (e: Exception) {
            throw ShortcutException("That file isn't a valid archive")
        }
    }
}
