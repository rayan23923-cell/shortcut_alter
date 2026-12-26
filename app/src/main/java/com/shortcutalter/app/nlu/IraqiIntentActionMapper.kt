package com.shortcutalter.app.nlu

import com.shortcutalter.core.model.ActionStep

/**
 * Maps a matched [IraqiIntent] id + its leftover entity text (from
 * [IraqiIntentMatcher.Match]) to the concrete [ActionStep]s that carry it out — reusing
 * exactly the same platform actions (and whatever permission/confirmation handling they
 * already have) every other shortcut step goes through, via
 * [com.shortcutalter.app.trigger.runEphemeralShortcut].
 *
 * Deliberately covers a curated subset of the full ~94-intent catalog in
 * `data/iraqi_normalizer/`, not all of it. Left unmapped (returns `null`, so
 * [IraqiIntentCommand] falls through exactly as if the query hadn't matched anything):
 * - `CREATE_CALENDAR_EVENT` only maps when [IraqiCalendarParser] recognizes an actual
 *   relative day (today/tomorrow/day-after-tomorrow) in the remainder — an explicit
 *   Gregorian date ("15 نيسان") isn't handled yet, and a query with no day at all is left
 *   unmapped rather than silently defaulting to "today" (see [IraqiCalendarParser]'s own
 *   doc comment). `FIND_CALENDAR_EVENTS` (a date *range*, not a single point) still has no
 *   reliable connector to split its remainder on either.
 * - `SEND_EMAIL`, `SEND_SMS`/`COMPOSE_SMS`/`WHATSAPP_MESSAGE`/`TELEGRAM_MESSAGE` — need a
 *   recipient *and* a message body with no reliable connector to split the remainder on.
 * - The various `OPEN_*_SETTINGS` screen-openers — this app has no generic "open this one
 *   specific system settings screen" action, only the two Quick Settings panels below.
 * - Meta/control intents tied to voice-session state, not a runnable step on their own
 *   (`CONFIRM`, `CANCEL`, `REPEAT_LAST`, `STOP_EXECUTION`).
 * - A handful needing a source (image/text) this app has no way to invent from a bare voice
 *   command (`SAVE_TO_GALLERY`, `MAKE_PDF`, `SHARE_CONTENT`, `GET_ADDRESS_FROM_LOCATION`).
 *
 * A query matching one of those is still classified correctly by [IraqiIntentMatcher] — it
 * just isn't auto-executed, so there is no regression risk from leaving it unmapped.
 *
 * `EMERGENCY_SOS` never reaches [buildSteps] at all — [IraqiIntentCommand] intercepts it
 * before calling this and runs [EmergencySosExecutor] directly instead, since it needs to
 * skip the sensitive-step confirmation this mapper's `ActionStep`s would otherwise go
 * through (see [EmergencySosExecutor]'s own doc comment for exactly why).
 */
object IraqiIntentActionMapper {
    fun buildSteps(intentId: String, entityText: String): List<ActionStep>? {
        val e = entityText.trim()
        // Local counter, not shared object state — each call builds one independent
        // ephemeral shortcut's step list, and ids only need to be unique within it.
        var nextId = 1
        fun step(type: String, vararg params: Pair<String, String>) =
            ActionStep(id = (nextId++).toString(), type = type, params = params.toMap())
        fun showResult() = step("interaction.show_result", "text" to INPUT)

        return when (intentId) {
            "OPEN_APP" -> requireText(e) { listOf(step("apps.open_app", "name" to it)) }
            "OPEN_URL" -> requireText(e) { listOf(step("web.open_url", "url" to it)) }
            "OPEN_BROWSER" -> listOf(step("web.open_url", "url" to "https://www.google.com"))
            "OPEN_CAMERA", "TAKE_PHOTO" -> listOf(step("device.take_photo"))

            "SET_VOLUME" -> IraqiEntityParsers.parsePercent(e)?.let {
                listOf(step("device.set_volume", "percent" to it.toString()))
            }
            "MUTE" -> listOf(step("device.set_volume", "percent" to "0"))
            "UNMUTE" -> listOf(step("device.set_volume", "percent" to "50"))
            "VOLUME_UP" -> listOf(step("device.adjust_volume", "direction" to "Up"))
            "VOLUME_DOWN" -> listOf(step("device.adjust_volume", "direction" to "Down"))
            "BRIGHTNESS_UP" -> listOf(step("device.set_brightness", "percent" to "50", "change" to "25"))
            "BRIGHTNESS_DOWN" -> listOf(step("device.set_brightness", "percent" to "50", "change" to "-25"))

            "PLAY_MEDIA", "RESUME_MEDIA" -> listOf(step("media.control", "command" to "Play"))
            "PAUSE_MEDIA" -> listOf(step("media.control", "command" to "Pause"))
            "NEXT_MEDIA" -> listOf(step("media.control", "command" to "Next"))
            "PREVIOUS_MEDIA" -> listOf(step("media.control", "command" to "Previous"))
            "SET_BRIGHTNESS" -> IraqiEntityParsers.parsePercent(e)?.let {
                listOf(step("device.set_brightness", "percent" to it.toString()))
            }

            "SET_FLASHLIGHT_ON" -> listOf(step("device.torch", "on" to "On"))
            "SET_FLASHLIGHT_OFF" -> listOf(step("device.torch", "on" to "Off"))

            "OPEN_WIFI_SETTINGS" -> listOf(step("device.wifi_panel"))
            "OPEN_BLUETOOTH_SETTINGS", "REQUEST_BLUETOOTH_ENABLE" -> listOf(step("device.bluetooth_panel"))

            "DIAL_CONTACT", "CALL_CONTACT" -> requireText(e) {
                listOf(
                    step("communication.get_contact", "name" to it),
                    step("communication.call", "number" to INPUT),
                )
            }
            "DIAL_NUMBER" -> requireText(e) { listOf(step("communication.call", "number" to it)) }
            "FIND_CONTACT" -> requireText(e) {
                listOf(step("communication.get_contact", "name" to it), showResult())
            }
            "ADD_CONTACT_FAVORITE" -> requireText(e) { listOf(step("communication.add_favorite", "name" to it)) }
            "BLOCK_NUMBER" -> requireText(e) { listOf(step("communication.block_number", "number" to it)) }
            "UNBLOCK_NUMBER" -> requireText(e) { listOf(step("communication.unblock_number", "number" to it)) }

            "WEB_SEARCH" -> requireText(e) { listOf(step("web.open_url", "url" to IraqiEntityParsers.googleSearchUrl(it))) }
            "SEARCH_PLACE" -> requireText(e) {
                listOf(step("location.maps_link", "query" to it), step("web.open_url", "url" to INPUT))
            }
            "NAVIGATE_TO_PLACE" -> requireText(e) {
                listOf(step("device.run_intent", "data_uri" to "google.navigation:q=${IraqiEntityParsers.urlEncode(it)}"))
            }
            "OPEN_MAP" -> listOf(step("device.run_intent", "data_uri" to "geo:0,0?q=${IraqiEntityParsers.urlEncode(e)}"))
            "GET_MAPS_LINK" -> requireText(e) {
                listOf(step("location.maps_link", "query" to it), step("web.open_url", "url" to INPUT))
            }
            "GET_DIRECTIONS_LINK" -> requireText(e) {
                listOf(step("location.directions_link", "destination" to it), step("web.open_url", "url" to INPUT))
            }

            "RUN_SHORTCUT" -> requireText(e) { listOf(step("scripting.run_shortcut", "shortcut" to it)) }

            "ADD_NOTE" -> requireText(e) { listOf(step("notes.add", "text" to it)) }
            "ADD_TASK" -> requireText(e) { listOf(step("tasks.add", "text" to it)) }
            "SHOW_NOTIFICATION" -> requireText(e) { listOf(step("interaction.notify", "text" to it)) }

            "GET_BATTERY_LEVEL" -> listOf(step("device.battery_level"), showResult())
            "CHECK_IS_CHARGING" -> listOf(step("device.is_charging"), showResult())
            "GET_CURRENT_LOCATION" -> listOf(step("device.get_location"), showResult())
            "GET_CLIPBOARD" -> listOf(step("device.paste"), showResult())
            "GET_CURRENT_TIME" -> listOf(step("date.current", "format" to "hh:mm a"), showResult())

            "COPY_TO_CLIPBOARD" -> requireText(e) { listOf(step("device.copy", "text" to it)) }
            "VIBRATE_DEVICE" -> listOf(step("device.vibrate", "milliseconds" to "300"))
            "TAKE_SCREENSHOT" -> listOf(step("device.take_screenshot"))

            "SET_RINGER_MODE" -> listOf(step("device.set_ringer_mode", "mode" to IraqiEntityParsers.mapRingerMode(e)))

            "SPEAK_TEXT" -> requireText(e) { listOf(step("media.speak_text", "text" to it)) }
            "GENERATE_QR_CODE" -> requireText(e) { listOf(step("media.generate_qr_code", "text" to it)) }
            "SCAN_BARCODE" -> listOf(step("device.take_photo"), step("media.scan_barcode", "image" to INPUT))
            "RECOGNIZE_TEXT_OCR" -> listOf(step("device.take_photo"), step("media.recognize_text", "image" to INPUT))
            "DESCRIBE_IMAGE" -> listOf(
                step("device.take_photo"),
                step("vision.describe_image", "image" to INPUT),
                showResult(),
            )
            "PICK_PHOTO" -> listOf(step("media.pick_photo"))

            "TRANSLATE_TEXT" -> requireText(e) { listOf(step("text.translate", "text" to it), showResult()) }
            "GET_URL_CONTENTS" -> requireText(e) { listOf(step("web.get_contents", "url" to it), showResult()) }

            "CALCULATE_MATH" -> IraqiEntityParsers.parseArabicMathExpression(e)?.let {
                listOf(step("math.calculate", "expression" to it), showResult())
            }
            "SET_TIMER" -> IraqiEntityParsers.parseDurationSeconds(e)?.let {
                listOf(step("device.set_timer", "seconds" to it.toString()))
            }
            "SET_ALARM" -> IraqiEntityParsers.parseAlarmTime(e)?.let { (hour, minute) ->
                listOf(step("device.set_alarm", "hour" to hour.toString(), "minute" to minute.toString()))
            }
            // "ذكرني بعد ربع ساعة اطفي الطباخ", "ذكرني الساعة خمسة اتصل بامي": a labelled timer
            // or alarm in the phone's own clock (it rings even if Wamid is closed). No time: a task.
            "SET_REMINDER" -> {
                val label = IraqiEntityParsers.reminderLabel(e)
                // "الساعة خمسة" is a time of day; "بعد ساعة" / "ربع ساعة" is a wait.
                val clock = e.split(' ').contains("الساعه") && !e.split(' ').any { it == "بعد" || it == "خلال" }
                (if (clock) null else IraqiEntityParsers.parseDurationSeconds(e))?.let { listOf(step("device.set_timer", "seconds" to it.toString(), "label" to label.ifBlank { "تذكير" })) }
                    ?: IraqiEntityParsers.parseAlarmTime(e)?.let { (hour, minute) ->
                        listOf(step("device.set_alarm", "hour" to hour.toString(), "minute" to minute.toString(), "label" to label.ifBlank { "تذكير" }))
                    }
                    ?: label.takeIf { it.isNotBlank() }?.let { listOf(step("tasks.add", "text" to it)) }
            }
            "CREATE_CALENDAR_EVENT" -> IraqiCalendarParser.parse(e)?.let { fields ->
                listOf(
                    step(
                        "calendar.add_event",
                        "title" to fields.title, "start" to fields.start, "end" to fields.end,
                    ),
                )
            }

            else -> null
        }
    }

    private const val INPUT = "{{input}}"

    private inline fun requireText(text: String, build: (String) -> List<ActionStep>?): List<ActionStep>? =
        if (text.isBlank()) null else build(text)
}
