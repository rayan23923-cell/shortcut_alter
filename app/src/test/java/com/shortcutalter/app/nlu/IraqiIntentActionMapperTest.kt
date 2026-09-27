package com.shortcutalter.app.nlu

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [IraqiIntentActionMapper] builds plain [com.shortcutalter.core.model.ActionStep] lists —
 * pure Kotlin, no Android dependency — so this runs as a plain JVM unit test. Covers the
 * newly-added media/volume/time/calendar mappings; the existing curated subset (OPEN_APP,
 * SET_ALARM, ...) already has coverage via [IraqiEntityParsersTest]/[IraqiCalendarParserTest]
 * for the parsing they depend on. */
class IraqiIntentActionMapperTest {
    @Test
    fun `play and resume both send a Play media command`() {
        for (intentId in listOf("PLAY_MEDIA", "RESUME_MEDIA")) {
            val steps = IraqiIntentActionMapper.buildSteps(intentId, "")
            assertEquals(listOf("media.control"), steps?.map { it.type })
            assertEquals("Play", steps?.single()?.params?.get("command"))
        }
    }

    @Test
    fun `pause next and previous send their own media command`() {
        assertEquals("Pause", IraqiIntentActionMapper.buildSteps("PAUSE_MEDIA", "")?.single()?.params?.get("command"))
        assertEquals("Next", IraqiIntentActionMapper.buildSteps("NEXT_MEDIA", "")?.single()?.params?.get("command"))
        assertEquals("Previous", IraqiIntentActionMapper.buildSteps("PREVIOUS_MEDIA", "")?.single()?.params?.get("command"))
    }

    @Test
    fun `volume up and down step the device volume instead of setting an absolute percent`() {
        val up = IraqiIntentActionMapper.buildSteps("VOLUME_UP", "")
        assertEquals("device.adjust_volume", up?.single()?.type)
        assertEquals("Up", up?.single()?.params?.get("direction"))

        val down = IraqiIntentActionMapper.buildSteps("VOLUME_DOWN", "")
        assertEquals("Down", down?.single()?.params?.get("direction"))
    }

    @Test
    fun `battery level result is shown with a percent sign`() {
        val steps = IraqiIntentActionMapper.buildSteps("GET_BATTERY_LEVEL", "")
        requireNotNull(steps)
        assertEquals(listOf("device.battery_level", "interaction.show_result"), steps.map { it.type })
        assertEquals("{{input}}%", steps.last().params["text"])
    }

    @Test
    fun `open calendar maps to opening the app named calendar`() {
        val steps = IraqiIntentActionMapper.buildSteps("OPEN_CALENDAR", "")
        assertEquals(listOf("apps.open_app"), steps?.map { it.type })
        assertEquals("calendar", steps?.single()?.params?.get("name"))
    }

    @Test
    fun `get current time shows the result of date-current`() {
        val steps = IraqiIntentActionMapper.buildSteps("GET_CURRENT_TIME", "")
        requireNotNull(steps)
        assertEquals(listOf("date.current", "interaction.show_result"), steps.map { it.type })
    }

    @Test
    fun `calendar event with a recognizable day maps to calendar add_event`() {
        val steps = IraqiIntentActionMapper.buildSteps("CREATE_CALENDAR_EVENT", "اليوم اجتماع الفريق الساعه خمسه المسا")
        requireNotNull(steps)
        val step = steps.single()
        assertEquals("calendar.add_event", step.type)
        assertEquals("اجتماع الفريق", step.params["title"])
        val today = DateTimeFormatter.ofPattern("yyyy-MM-dd").format(LocalDate.now())
        assertEquals("$today 17:00", step.params["start"])
        assertEquals("$today 18:00", step.params["end"])
    }

    @Test
    fun `calendar event with no recognizable day is left unmapped`() {
        assertNull(IraqiIntentActionMapper.buildSteps("CREATE_CALENDAR_EVENT", "اجتماع الفريق الساعه خمسه"))
    }

    @Test
    fun `record voice note maps to the record-audio action with no params`() {
        val steps = IraqiIntentActionMapper.buildSteps("RECORD_VOICE_NOTE", "")
        assertEquals(listOf("media.record_audio"), steps?.map { it.type })
    }

    @Test
    fun `current weather splits the device location into two params for weather-current`() {
        val steps = IraqiIntentActionMapper.buildSteps("GET_CURRENT_WEATHER", "")
        requireNotNull(steps)
        assertEquals(
            listOf(
                "device.get_location", "text.split", "variable.set", "data.get_value",
                "variable.set", "data.get_value", "weather.current", "interaction.show_result",
            ),
            steps.map { it.type },
        )
        val weatherStep = steps.single { it.type == "weather.current" }
        assertEquals("{{voice_wx_lat}}", weatherStep.params["latitude"])
        assertEquals("{{input}}", weatherStep.params["longitude"])
    }

    @Test
    fun `weather forecast reuses the same location-splitting chain`() {
        val steps = IraqiIntentActionMapper.buildSteps("GET_WEATHER_FORECAST", "")
        assertEquals("weather.forecast", steps?.get(6)?.type)
    }

    @Test
    fun `mobile data and network settings open the internet panel, airplane mode opens its settings screen`() {
        assertEquals(listOf("device.internet_panel"), IraqiIntentActionMapper.buildSteps("OPEN_NETWORK_SETTINGS", "")?.map { it.type })
        assertEquals(listOf("device.internet_panel"), IraqiIntentActionMapper.buildSteps("TOGGLE_MOBILE_DATA", "")?.map { it.type })
        assertEquals(listOf("device.airplane_mode_settings"), IraqiIntentActionMapper.buildSteps("TOGGLE_AIRPLANE_MODE", "")?.map { it.type })
    }

    @Test
    fun `power menu opens the power menu instead of rebooting directly`() {
        assertEquals(listOf("device.power_menu"), IraqiIntentActionMapper.buildSteps("POWER_MENU", "")?.map { it.type })
    }

    @Test
    fun `list voices get volume file pick unzip and random number need no params`() {
        assertEquals(listOf("media.list_voices", "interaction.show_result"), IraqiIntentActionMapper.buildSteps("LIST_TTS_VOICES", "")?.map { it.type })
        assertEquals(listOf("device.get_volume", "interaction.show_result"), IraqiIntentActionMapper.buildSteps("GET_VOLUME_LEVEL", "")?.map { it.type })
        assertEquals(listOf("file.pick", "interaction.show_result"), IraqiIntentActionMapper.buildSteps("PICK_TEXT_FILE", "")?.map { it.type })
        assertEquals(listOf("file.unzip", "interaction.show_result"), IraqiIntentActionMapper.buildSteps("EXTRACT_ZIP_FILE", "")?.map { it.type })
        assertEquals(listOf("math.random", "interaction.show_result"), IraqiIntentActionMapper.buildSteps("GENERATE_RANDOM_NUMBER", "")?.map { it.type })
    }
}
