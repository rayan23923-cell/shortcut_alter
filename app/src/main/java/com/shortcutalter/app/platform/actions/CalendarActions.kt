package com.shortcutalter.app.platform.actions

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Phase 10 of docs/IOS_SHORTCUTS_PARITY.md: calendar actions via `CalendarContract` —
 * same `ContentResolver` query/insert shape [ContactActions] already establishes, one
 * permission-gated dangerous capability each. Dates are a plain `"yyyy-MM-dd HH:mm"`
 * text format (matching `date.current`'s own default format) rather than a dedicated
 * `Value.Date` type, which doesn't exist yet — see Phase 7's `date.format` note for
 * the same reasoning.
 */
class CalendarActions(private val context: Context, private val permissions: PermissionGate) {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    val addEvent = actionHandler(
        ActionDefinition(
            "calendar.add_event", "Add New Event", ActionCategory.APPS,
            "Adds an event to the device's default writable calendar.",
            listOf(
                ParamSpec("title", "Title", default = "{{input}}"),
                ParamSpec("start", "Start (yyyy-MM-dd HH:mm)", ParamKind.DATE_TIME),
                ParamSpec("end", "End (yyyy-MM-dd HH:mm)", ParamKind.DATE_TIME),
                ParamSpec("location", "Location (optional)"),
                ParamSpec("notes", "Notes (optional)", ParamKind.MULTILINE),
            ),
        ),
    ) { input, _ ->
        permissions.ensure("calendar.add_event")
        val start = parseDateTime(input.text("start"))
        val end = parseDateTime(input.text("end"))
        if (!end.isAfter(start)) throw ShortcutException("The event's end time must be after its start time")

        withContext(Dispatchers.IO) {
            val calendarId = defaultCalendarId()
                ?: throw ShortcutException("No writable calendar was found on this device")
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, input.text("title"))
                put(CalendarContract.Events.DTSTART, start.toInstant().toEpochMilli())
                put(CalendarContract.Events.DTEND, end.toInstant().toEpochMilli())
                put(CalendarContract.Events.EVENT_TIMEZONE, ZoneId.systemDefault().id)
                input.text("location").takeIf { it.isNotBlank() }?.let { put(CalendarContract.Events.EVENT_LOCATION, it) }
                input.text("notes").takeIf { it.isNotBlank() }?.let { put(CalendarContract.Events.DESCRIPTION, it) }
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: throw ShortcutException("Couldn't add that event")
            Value.Text(ContentUris.parseId(uri).toString())
        }
    }

    val findEvents = actionHandler(
        ActionDefinition(
            "calendar.find_events", "Find Events", ActionCategory.APPS,
            "Finds calendar events between two times, as a list of dictionaries (title/start/end/location).",
            listOf(
                ParamSpec("start", "From (yyyy-MM-dd HH:mm)", ParamKind.DATE_TIME),
                ParamSpec("end", "To (yyyy-MM-dd HH:mm)", ParamKind.DATE_TIME),
            ),
        ),
    ) { input, _ ->
        permissions.ensure("calendar.find_events")
        val rangeStart = parseDateTime(input.text("start")).toInstant().toEpochMilli()
        val rangeEnd = parseDateTime(input.text("end")).toInstant().toEpochMilli()

        withContext(Dispatchers.IO) {
            val projection = arrayOf(
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.DTEND,
                CalendarContract.Events.EVENT_LOCATION,
            )
            val selection = "${CalendarContract.Events.DTSTART} < ? AND ${CalendarContract.Events.DTEND} > ?"
            val args = arrayOf(rangeEnd.toString(), rangeStart.toString())
            val events = mutableListOf<Value>()
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI, projection, selection, args,
                "${CalendarContract.Events.DTSTART} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    events += Value.Dictionary(
                        mapOf(
                            "title" to Value.Text(cursor.getString(0).orEmpty()),
                            "start" to Value.Text(formatMillis(cursor.getLong(1))),
                            "end" to Value.Text(formatMillis(cursor.getLong(2))),
                            "location" to Value.Text(cursor.getString(3).orEmpty()),
                        ),
                    )
                }
            }
            Value.ListValue(events)
        }
    }

    private fun formatMillis(epochMillis: Long): String =
        formatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

    private fun parseDateTime(text: String): java.time.ZonedDateTime = try {
        LocalDateTime.parse(text.trim(), formatter).atZone(ZoneId.systemDefault())
    } catch (e: Exception) {
        throw ShortcutException("\"$text\" isn't a valid date/time (expected yyyy-MM-dd HH:mm)")
    }

    /** The first calendar this account can actually write events to — mirroring what
     * the system Calendar app treats as "the default calendar" when none is picked
     * explicitly, since this action has no calendar-picker UI. */
    private fun defaultCalendarId(): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID)
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val args = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())
        context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getLong(0)
        }
        return null
    }

    val all = listOf(addEvent, findEvents)
}
