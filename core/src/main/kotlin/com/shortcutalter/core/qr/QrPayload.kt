package com.shortcutalter.core.qr

/**
 * What a scanned QR code or barcode holds, recognised from its raw text the way a phone
 * camera does: a link, Wi-Fi network, contact card, phone number, SMS, e-mail, place,
 * calendar event, product code or plain text. Pure Kotlin so it is unit-tested on the JVM.
 */
sealed interface QrPayload {
    val raw: String

    data class Url(override val raw: String, val url: String) : QrPayload {
        val host: String get() = url.substringAfter("://", url).substringBefore('/').substringBefore('?').substringAfter('@')
    }

    data class Wifi(
        override val raw: String,
        val ssid: String,
        val password: String,
        /** WPA, WEP, SAE or "" for an open network. */
        val security: String,
        val hidden: Boolean,
    ) : QrPayload

    data class Contact(
        override val raw: String,
        val name: String,
        val phones: List<String>,
        val emails: List<String>,
        val organization: String,
        val title: String,
        val address: String,
        val url: String,
        val note: String,
    ) : QrPayload

    data class Phone(override val raw: String, val number: String) : QrPayload
    data class Sms(override val raw: String, val number: String, val body: String) : QrPayload
    data class Email(override val raw: String, val to: String, val subject: String, val body: String) : QrPayload
    data class Geo(override val raw: String, val lat: Double, val lng: Double, val query: String) : QrPayload

    data class Event(
        override val raw: String,
        val summary: String,
        val location: String,
        val description: String,
        /** Epoch millis, null when the code has no usable time. */
        val startMillis: Long?,
        val endMillis: Long?,
        val allDay: Boolean,
    ) : QrPayload

    /** EAN/UPC/ISBN digits. */
    data class Product(override val raw: String, val code: String, val isbn: Boolean) : QrPayload
    data class Text(override val raw: String) : QrPayload
}

object QrPayloadParser {

    fun parse(input: String): QrPayload {
        val raw = input.trim()
        val upper = raw.uppercase()
        return when {
            raw.isEmpty() -> QrPayload.Text(input)
            upper.startsWith("WIFI:") -> wifi(raw)
            upper.startsWith("BEGIN:VCARD") -> vcard(raw)
            upper.startsWith("MECARD:") -> mecard(raw)
            upper.startsWith("BEGIN:VEVENT") || upper.startsWith("BEGIN:VCALENDAR") -> event(raw)
            upper.startsWith("TEL:") -> QrPayload.Phone(raw, raw.substring(4).trim())
            upper.startsWith("SMSTO:") || upper.startsWith("SMS:") || upper.startsWith("MMSTO:") -> sms(raw)
            upper.startsWith("MAILTO:") -> mailto(raw)
            upper.startsWith("MATMSG:") -> matmsg(raw)
            upper.startsWith("GEO:") -> geo(raw) ?: QrPayload.Text(raw)
            upper.startsWith("HTTP://") || upper.startsWith("HTTPS://") -> QrPayload.Url(raw, raw)
            raw.matches(PRODUCT) -> QrPayload.Product(raw, raw, (raw.length == 13 && (raw.startsWith("978") || raw.startsWith("979"))) || raw.length == 10)
            raw.matches(PHONE) -> QrPayload.Phone(raw, raw)
            !raw.contains(' ') && raw.matches(BARE_URL) -> QrPayload.Url(raw, "https://$raw")
            else -> QrPayload.Text(raw)
        }
    }

    private val PRODUCT = Regex("""\d{8}|\d{12,14}|\d{9}[\dXx]""")
    private val PHONE = Regex("""\+\d[\d ]{6,16}""")
    private val BARE_URL = Regex("""(?i)(www\.)?[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}(:\d+)?(/\S*)?""")

    // ---- Key:value;Key:value; formats (WIFI, MECARD, MATMSG) with \ escapes ----------------

    /** Splits "T:WPA;S:name;P:pa\;ss;;" into pairs, honouring backslash escapes. */
    internal fun fields(body: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val cur = StringBuilder()
        var i = 0
        fun flush() {
            val s = cur.toString()
            cur.clear()
            val colon = indexOfUnescaped(s, ':')
            if (colon > 0) out += s.substring(0, colon).trim().uppercase() to unescape(s.substring(colon + 1))
        }
        while (i < body.length) {
            val c = body[i]
            when {
                c == '\\' && i + 1 < body.length -> { cur.append(c).append(body[i + 1]); i += 2; continue }
                c == ';' -> flush()
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty()) flush()
        return out
    }

    private fun indexOfUnescaped(s: String, ch: Char): Int {
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\') { i += 2; continue }
            if (s[i] == ch) return i
            i++
        }
        return -1
    }

    private fun unescape(s: String): String {
        val b = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) { b.append(s[i + 1]); i += 2 } else { b.append(s[i]); i++ }
        }
        return b.toString()
    }

    private fun wifi(raw: String): QrPayload {
        val f = fields(raw.substring(5)).toMap()
        val security = (f["T"] ?: "").uppercase().let { if (it == "NOPASS") "" else it }
        return QrPayload.Wifi(raw, f["S"].orEmpty(), f["P"].orEmpty(), security, f["H"].equals("true", ignoreCase = true))
    }

    private fun mecard(raw: String): QrPayload {
        val f = fields(raw.substring(7))
        fun all(k: String) = f.filter { it.first == k }.map { it.second }.filter { it.isNotBlank() }
        val name = all("N").firstOrNull().orEmpty().let { n ->
            // MECARD names are "Last,First".
            if (',' in n) n.split(',', limit = 2).let { "${it[1].trim()} ${it[0].trim()}".trim() } else n
        }
        return QrPayload.Contact(
            raw, name, all("TEL"), all("EMAIL"), all("ORG").firstOrNull().orEmpty(), "",
            all("ADR").firstOrNull().orEmpty(), all("URL").firstOrNull().orEmpty(), all("NOTE").firstOrNull().orEmpty(),
        )
    }

    private fun matmsg(raw: String): QrPayload {
        val f = fields(raw.substring(7)).toMap()
        return QrPayload.Email(raw, f["TO"].orEmpty(), f["SUB"].orEmpty(), f["BODY"].orEmpty())
    }

    // ---- Line formats (vCard, iCalendar) ------------------------------------------------

    /** Unfolds continuation lines and returns (NAME, params, value) per property line. */
    private fun lines(raw: String): List<Triple<String, String, String>> {
        val unfolded = raw.replace("\r\n", "\n").replace("\r", "\n").replace(Regex("\n[ \t]"), "")
        return unfolded.split('\n').mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) return@mapNotNull null
            val key = line.substring(0, colon)
            val name = key.substringBefore(';').substringAfterLast('.').uppercase()
            Triple(name, key.substringAfter(';', ""), line.substring(colon + 1).replace("\\n", "\n").replace("\\,", ",").replace("\\;", ";"))
        }
    }

    private fun vcard(raw: String): QrPayload {
        val l = lines(raw)
        fun all(k: String) = l.filter { it.first == k }.map { it.third.trim() }.filter { it.isNotEmpty() }
        val name = all("FN").firstOrNull() ?: all("N").firstOrNull()?.split(';')?.let { p ->
            listOfNotNull(p.getOrNull(1), p.getOrNull(0)).joinToString(" ").trim()
        }.orEmpty()
        val address = all("ADR").firstOrNull()?.split(';')?.filter { it.isNotBlank() }?.joinToString("، ").orEmpty()
        return QrPayload.Contact(
            raw, name, all("TEL"), all("EMAIL"), all("ORG").firstOrNull()?.replace(';', ' ')?.trim().orEmpty(),
            all("TITLE").firstOrNull().orEmpty(), address, all("URL").firstOrNull().orEmpty(), all("NOTE").firstOrNull().orEmpty(),
        )
    }

    private fun event(raw: String): QrPayload {
        val l = lines(raw)
        fun one(k: String) = l.firstOrNull { it.first == k }
        val start = one("DTSTART")
        val end = one("DTEND")
        return QrPayload.Event(
            raw,
            one("SUMMARY")?.third.orEmpty(), one("LOCATION")?.third.orEmpty(), one("DESCRIPTION")?.third.orEmpty(),
            start?.let { icalTime(it.third) }, end?.let { icalTime(it.third) },
            allDay = start?.third?.trim()?.length == 8,
        )
    }

    /** "20261217T183000Z", "20261217T183000" (treated as UTC) or "20261217". */
    internal fun icalTime(value: String): Long? {
        val v = value.trim()
        val m = Regex("""(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2})(\d{2})?)?Z?""").matchEntire(v) ?: return null
        val (y, mo, d) = m.destructured
        val h = m.groupValues[4].ifEmpty { "0" }.toInt()
        val mi = m.groupValues[5].ifEmpty { "0" }.toInt()
        val s = m.groupValues[6].ifEmpty { "0" }.toInt()
        val days = daysFromCivil(y.toInt(), mo.toInt(), d.toInt())
        return ((days * 24 + h) * 60 + mi) * 60_000L + s * 1000L
    }

    /** Days since 1970-01-01 (Howard Hinnant's algorithm), no java.time needed. */
    private fun daysFromCivil(y0: Int, m: Int, d: Int): Long {
        val y = if (m <= 2) y0 - 1 else y0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468
    }

    // ---- URI schemes ----------------------------------------------------------------------

    private fun sms(raw: String): QrPayload {
        val rest = raw.substringAfter(':')
        // smsto:NUMBER:BODY  or  sms:NUMBER?body=BODY
        return if ('?' in rest) {
            QrPayload.Sms(raw, rest.substringBefore('?'), query(rest.substringAfter('?'))["body"].orEmpty())
        } else {
            QrPayload.Sms(raw, rest.substringBefore(':'), rest.substringAfter(':', ""))
        }
    }

    private fun mailto(raw: String): QrPayload {
        val rest = raw.substring(7)
        val q = query(rest.substringAfter('?', ""))
        return QrPayload.Email(raw, decode(rest.substringBefore('?')), q["subject"].orEmpty(), q["body"].orEmpty())
    }

    private fun geo(raw: String): QrPayload? {
        val rest = raw.substring(4)
        val coords = rest.substringBefore('?').substringBefore(';').split(',')
        val lat = coords.getOrNull(0)?.trim()?.toDoubleOrNull() ?: return null
        val lng = coords.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return null
        return QrPayload.Geo(raw, lat, lng, query(rest.substringAfter('?', ""))["q"].orEmpty())
    }

    private fun query(q: String): Map<String, String> =
        q.split('&').filter { '=' in it }.associate { it.substringBefore('=').lowercase() to decode(it.substringAfter('=')) }

    /** Percent-decoding (UTF-8) without java.net, '+' kept as a space. */
    internal fun decode(s: String): String {
        val bytes = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            val hex = if (c == '%' && i + 3 <= s.length) s.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (hex != null) {
                bytes.write(hex); i += 3
            } else {
                (if (c == '+') " " else c.toString()).toByteArray(Charsets.UTF_8).forEach { bytes.write(it.toInt()) }; i++
            }
        }
        return bytes.toString("UTF-8")
    }
}
