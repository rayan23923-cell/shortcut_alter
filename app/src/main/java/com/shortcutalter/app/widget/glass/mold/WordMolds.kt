package com.shortcutalter.app.widget.glass.mold

import android.text.Layout
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.WidgetContent

/** Words: the thought of the day and the owner's own notes. */
internal object WordMolds {
    private class Saying(val text: String, val by: String)
    private fun Pen.saying(): Saying = d.config.text.takeIf { it.isNotBlank() }?.let { Saying(it, d.config.caption) }
        ?: WidgetContent.dhikrOfDay(d.today).let { Saying(if (d.arabic) it.text else it.meaningEn, if (d.arabic) it.sourceAr else "") }
    private fun Pen.start() = Layout.Alignment.ALIGN_NORMAL

    val quotes = listOf(
        Mold(152f, 152f) { smile(cx, 41f, 13.5f); para(saying().text, 15f, 98f, 122f, 13.5f, weight = 700, lines = 4) },
        Mold(330f, 72f, Cuts.slim) { smile(36f, cy, 14f); para(saying().text, 62f, cy, 252f, 15.5f, weight = 700, lines = 2, align = start()) },
        Mold(300f, 142f) { val s = saying(); left(d.s(R.string.mold_thought), 23f, 28f, 13f, weight = 600); smile(271f, 28f, 11.5f); para(s.text, 23f, 87f, 254f, 19f, weight = 600, lines = 3) },
        Mold(300f, 142f) {
            val s = saying(); icon(R.drawable.symf_format_quote, 34f, 32f, 32f, acc); para(s.text, 34f, 68f, 232f, 17f, weight = 700, lines = 3)
            c.save(); c.rotate(180f, 266f, 113f); icon(R.drawable.symf_format_quote, 266f, 113f, 32f, acc); c.restore(); if (s.by.isNotBlank()) text(s.by, cx, 121f, 11f, dim, 500, maxW = 150f)
        },
        Mold(330f, 72f, Cuts.pill) { para(saying().text, 28f, cy, 274f, 15.5f, weight = 700, lines = 2) },
    )

    private fun Pen.note(top: Float) {
        c.save(); c.clipRect(0f, 0f, w, top); flood(1f); c.restore()
        val title = d.config.caption.ifBlank { d.s(R.string.glass_widget_note_name) }
        if (d.arabic) right(title, w - 17f, top / 2, 15.5f, onAcc, 700) else left(title, 17f, top / 2, 15.5f, onAcc, 700)
        para(d.config.text.ifBlank { d.s(R.string.glass_note_placeholder) }, 17f, top + 14f, w - 34f, 14f, weight = 500, lines = ((h - top - 20) / 18).toInt(), align = start(), middle = false)
    }
    val notes = listOf(
        Mold(300f, 142f, flood = true) { note(37f) },
        Mold(152f, 156f, flood = true) { note(42f) },
        Mold(330f, 72f, Cuts.slim) { para(d.config.text.ifBlank { d.s(R.string.glass_note_placeholder) }, 20f, cy, 290f, 16f, weight = 700, lines = 1) },
    )
}
