package com.shortcutalter.app.speech

import com.shortcutalter.core.memo.MemoText
import com.shortcutalter.core.memo.MemoWord
import org.junit.Assume.assumeTrue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TinyAsrTest {
    private fun said(settled: String = "", open: String = "", ended: Boolean = false) = TinyAsrUpdate(ended, settled, open)

    @Test fun `commands lose sentence marks but keep times and decimals`() {
        assertEquals("السلام عليكم شغل الفلاش", TinyAsrText.command("السلام عليكم، شغل الفلاش."))
        assertEquals("شكد الساعة", TinyAsrText.command("شكد الساعة؟"))
        assertEquals("صحيني 7:30", TinyAsrText.command("صحيني 7:30..."))
        assertEquals("2.5 زائد 3", TinyAsrText.command("2.5 زائد 3."))
        assertEquals("", TinyAsrText.command("..."))
    }

    @Test fun `reads the native report`() {
        assertEquals(said("شغل الفلاش.", "وعلي", true), TinyAsrUpdate.read("1\nشغل الفلاش.\nوعلي"))
        assertTrue(TinyAsrUpdate.read("0\n\n").isBlank)
    }

    @Test fun `a command ends with its sentence, dictation goes on`() {
        assertTrue(TinyAsrTakeEnd(longPauses = false).isOver(said("شغل الفلاش.", ended = true), 100))
        assertFalse(TinyAsrTakeEnd(longPauses = true).isOver(said("شغل الفلاش.", ended = true), 100))
    }

    @Test fun `quiet after words ends the take, new words put it off`() {
        val end = TinyAsrTakeEnd(longPauses = false)
        assertFalse(end.isOver(said(open = "شغل"), 100))
        assertFalse(end.isOver(said(open = "شغل"), 1_700))
        assertFalse(end.isOver(said(open = "شغل الفلاش"), 100))
        assertTrue(end.isOver(said(open = "شغل الفلاش"), TinyAsrTakeEnd.QUIET_MS))
    }

    @Test fun `silence from the start gives up`() {
        val end = TinyAsrTakeEnd(longPauses = false)
        assertFalse(end.isOver(said(), TinyAsrTakeEnd.START_MS - 100))
        assertTrue(end.isOver(said(), 100))
    }

    @Test fun `a download is unpacked only when its checksum is right`() {
        val data = ByteArray(200_000) { (it % 251).toByte() }
        val gz = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(data) } }.toByteArray()
        val sha = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
        val out = File.createTempFile("tinyasr", ".bin")
        TinyAsrModel.unpack(gz.inputStream(), out, sha)
        assertTrue(out.readBytes().contentEquals(data))
        assertFailsWith<IOException> { TinyAsrModel.unpack(gz.inputStream(), out, "00") }
        assertFalse(out.exists())
    }

    /**
     * The real library and model, when WAMID_TINYASR_DIR holds them: libwamid_tinyasr.so (from
     * `cargo build --release` in tools/tinyasr), ar.tzf, silero_vad.onnx and test.raw (16 kHz
     * mono floats) with what it says in test.txt.
     */
    @Test fun `recognises real speech`() {
        val dir = System.getenv("WAMID_TINYASR_DIR")?.let(::File)
        assumeTrue(dir != null)
        System.load(File(dir, "libwamid_tinyasr.so").absolutePath)
        val floats = ByteBuffer.wrap(File(dir, "test.raw").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        val pcm = ShortArray(floats.limit() + 16_000 * 3) { if (it < floats.limit()) (floats[it] * 32767).toInt().toShort() else 0 }
        assertFailsWith<IllegalStateException> { TinyAsrNative.load("/none", "/none") }
        val models = TinyAsrNative.load(File(dir, "ar.tzf").path, File(dir, "silero_vad.onnx").path)
        val take = TinyAsrNative.begin(models, "ar-IQ", arrayOf("وضع الدوام"), false)
        TinyAsrNative.free(models) // the take keeps its own hold
        val end = TinyAsrTakeEnd(longPauses = false)
        var over = -1
        for (at in 0..pcm.size - 1600 step 1600) {
            val u = TinyAsrUpdate.read(TinyAsrNative.push(take, pcm.copyOfRange(at, at + 1600), 1600))
            if (end.isOver(u, 100)) { over = at; break }
        }
        val text = TinyAsrText.command(TinyAsrUpdate.read(TinyAsrNative.finish(take)).settled)
        TinyAsrNative.end(take)
        println("tinyasr: \"$text\", over ${(over - floats.limit()) / 16} ms after the recording's end")
        assertEquals(File(dir, "test.txt").readText().trim(), text)
        assertTrue(over > 0)
    }

    /** As above; memo.raw is a recording as 16 kHz mono 16 bit, memo.txt has "wrong word TAB right word" lines it should offer. */
    @Test fun `a memo's words come with times and with what else they may be`() {
        val dir = System.getenv("WAMID_TINYASR_DIR")?.let(::File)
        assumeTrue(dir != null && File(dir, "memo.raw").isFile)
        System.load(File(dir, "libwamid_tinyasr.so").absolutePath)
        val sound = ByteBuffer.wrap(File(dir, "memo.raw").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val pcm = ShortArray(sound.limit()) { sound[it] }
        val models = TinyAsrNative.load(File(dir, "ar.tzf").path, File(dir, "silero_vad.onnx").path)
        val memo = TinyAsrNative.memoBegin(models, "ar-IQ", emptyArray())
        TinyAsrNative.free(models)
        val words = mutableListOf<MemoWord>()
        for (at in pcm.indices step 80_000) {
            val piece = pcm.copyOfRange(at, minOf(at + 80_000, pcm.size))
            TinyAsrNative.memoPush(memo, piece, piece.size, at + 80_000 >= pcm.size)
            while (true) words += MemoText.read(TinyAsrNative.memoNext(memo) ?: break)
        }
        TinyAsrNative.memoEnd(memo)
        println("memo: " + words.joinToString(" ") { it.text + if (MemoText.isUnsure(it)) "*" else "" })
        words.forEachIndexed { i, w -> println("memo: ${w.start}\t${w.end}\t${w.text}\t${MemoText.choices(words, i)}") }
        assertTrue(words.zipWithNext().all { (a, b) -> a.start < a.end && a.end <= b.start })
        File(dir, "memo.txt").readLines().filter { it.isNotBlank() }.map { it.split('\t') }.forEach { (wrong, right) ->
            val at = words.indices.filter { MemoText.bare(words[it].text) == wrong }
            assertTrue(at.any { right in MemoText.choices(words, it) }, "$right isn't offered for $wrong")
        }
    }
}
