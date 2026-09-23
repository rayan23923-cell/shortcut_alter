package com.shortcutalter.app.platform.actions

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/**
 * Minimal text-to-PDF using the built-in `android.graphics.pdf` API — no external PDF
 * library dependency, and only what `file.make_pdf` needs (plain text, one simple
 * font, page-per-overflow). Not unit-testable without real Android graphics (same
 * class of sandbox limitation as widget rendering — see docs/ROADMAP.md); verified by
 * reading, not by an automated test.
 */
object PdfBuilder {
    private const val PAGE_WIDTH = 595 // A4 at 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val LINE_HEIGHT = 16f

    fun fromText(text: String): ByteArray {
        val document = PdfDocument()
        val paint = Paint().apply { textSize = 12f }
        val lines = text.lines()
        val linesPerPage = ((PAGE_HEIGHT - 2 * MARGIN) / LINE_HEIGHT).toInt().coerceAtLeast(1)
        val pages = if (lines.isEmpty()) listOf(emptyList()) else lines.chunked(linesPerPage)

        pages.forEachIndexed { pageIndex, pageLines ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create())
            var y = MARGIN
            pageLines.forEach { line ->
                page.canvas.drawText(line, MARGIN, y, paint)
                y += LINE_HEIGHT
            }
            document.finishPage(page)
        }

        return ByteArrayOutputStream().also { document.writeTo(it) }.toByteArray().also { document.close() }
    }
}
