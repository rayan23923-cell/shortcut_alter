package com.shortcutalter.core

import com.shortcutalter.core.qr.QrPayload
import com.shortcutalter.core.qr.QrPayloadParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class QrPayloadParserTest {
    private fun p(s: String) = QrPayloadParser.parse(s)

    @Test fun url() {
        val u = assertIs<QrPayload.Url>(p("https://example.com/a?b=1"))
        assertEquals("example.com", u.host)
        assertEquals("https://www.example.org", assertIs<QrPayload.Url>(p("www.example.org")).url)
    }

    @Test fun wifiWithEscapes() {
        val w = assertIs<QrPayload.Wifi>(p("WIFI:T:WPA;S:بيتي;P:pa\\;ss\\:1;H:true;;"))
        assertEquals("بيتي", w.ssid)
        assertEquals("pa;ss:1", w.password)
        assertEquals("WPA", w.security)
        assertTrue(w.hidden)
        assertEquals("", assertIs<QrPayload.Wifi>(p("WIFI:S:Cafe;T:nopass;;")).security)
    }

    @Test fun vcard() {
        val c = assertIs<QrPayload.Contact>(
            p("BEGIN:VCARD\nVERSION:3.0\nN:Ali;Ahmed\nFN:Ahmed Ali\nTEL;TYPE=CELL:+9647700000000\nEMAIL:a@b.iq\nORG:Wamid\nADR:;;Street 1;Baghdad;;;Iraq\nEND:VCARD"),
        )
        assertEquals("Ahmed Ali", c.name)
        assertEquals(listOf("+9647700000000"), c.phones)
        assertEquals(listOf("a@b.iq"), c.emails)
        assertEquals("Wamid", c.organization)
        assertEquals("Street 1، Baghdad، Iraq", c.address)
    }

    @Test fun mecard() {
        val c = assertIs<QrPayload.Contact>(p("MECARD:N:Ali,Ahmed;TEL:0770;EMAIL:x@y.com;;"))
        assertEquals("Ahmed Ali", c.name)
        assertEquals(listOf("0770"), c.phones)
    }

    @Test fun phoneSmsEmail() {
        assertEquals("+964770", assertIs<QrPayload.Phone>(p("tel:+964770")).number)
        val s = assertIs<QrPayload.Sms>(p("SMSTO:0770:مرحبا"))
        assertEquals("0770", s.number); assertEquals("مرحبا", s.body)
        val s2 = assertIs<QrPayload.Sms>(p("sms:0770?body=hi%20there"))
        assertEquals("hi there", s2.body)
        val e = assertIs<QrPayload.Email>(p("mailto:a@b.com?subject=Hi&body=%D9%85%D8%B1%D8%AD%D8%A8%D8%A7"))
        assertEquals("a@b.com", e.to); assertEquals("Hi", e.subject); assertEquals("مرحبا", e.body)
        val m = assertIs<QrPayload.Email>(p("MATMSG:TO:a@b.com;SUB:S;BODY:B;;"))
        assertEquals("S", m.subject)
    }

    @Test fun geo() {
        val g = assertIs<QrPayload.Geo>(p("geo:33.3152,44.3661?q=Baghdad"))
        assertEquals(33.3152, g.lat); assertEquals(44.3661, g.lng); assertEquals("Baghdad", g.query)
    }

    @Test fun event() {
        val e = assertIs<QrPayload.Event>(p("BEGIN:VEVENT\nSUMMARY:اجتماع\nLOCATION:Office\nDTSTART:20261217T090000Z\nDTEND:20261217T100000Z\nEND:VEVENT"))
        assertEquals("اجتماع", e.summary)
        assertEquals(1797498000000L, e.startMillis)
        assertEquals(3_600_000L, e.endMillis!! - e.startMillis!!)
        assertTrue(assertIs<QrPayload.Event>(p("BEGIN:VEVENT\nDTSTART:20261217\nEND:VEVENT")).allDay)
    }

    @Test fun productAndText() {
        assertTrue(assertIs<QrPayload.Product>(p("9780306406157")).isbn)
        assertIs<QrPayload.Product>(p("5000112637922"))
        assertIs<QrPayload.Text>(p("السلام عليكم"))
    }
}
