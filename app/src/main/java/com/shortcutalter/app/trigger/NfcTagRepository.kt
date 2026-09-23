package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.NfcTagBinding
import com.shortcutalter.core.model.NfcTagBindingCodec
import java.io.File

/**
 * JSON-file-backed store for NFC tag -> shortcut bindings — plain, synchronous reads
 * and writes, no coroutines: [MainActivity]'s `onNewIntent`/`onCreate` need an
 * immediate answer when a tag is scanned, and the file is always tiny (a handful of
 * tag ids), so blocking briefly on the main thread here is the same accepted tradeoff
 * `TimeTriggerRepository` already documents for its own synchronous initial read.
 */
class NfcTagRepository(private val file: File) {
    private var bindings: List<NfcTagBinding> = readFromDisk()

    fun forTag(tagId: String): NfcTagBinding? = bindings.find { it.tagId == tagId }

    /** A tag is one-to-one with a shortcut: assigning a new tag to a shortcut that
     * already had one replaces it, and a tag already bound elsewhere is reassigned. */
    fun save(binding: NfcTagBinding) {
        bindings = bindings.filterNot { it.shortcutId == binding.shortcutId || it.tagId == binding.tagId } + binding
        writeToDisk()
    }

    private fun readFromDisk(): List<NfcTagBinding> {
        if (!file.exists()) return emptyList()
        return runCatching { NfcTagBindingCodec.decode(file.readText()) }.getOrElse { emptyList() }
    }

    private fun writeToDisk() {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(NfcTagBindingCodec.encode(bindings))
        tmp.renameTo(file)
    }
}
