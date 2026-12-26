package com.shortcutalter.app.brain

import com.shortcutalter.app.nlu.IraqiEntityParsers
import com.shortcutalter.app.nlu.IraqiIntentActionMapper
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.nlu.IraqiNormalizerConfig
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Follow-ups, several commands in one sentence and reminders (see docs/VOICE_BRAIN.md). */
class EverydayCommandsTest {
    private val matcher by lazy {
        IraqiIntentMatcher.from(
            Json { ignoreUnknownKeys = true }.decodeFromString(
                IraqiNormalizerConfig.serializer(), File("src/main/assets/iraqi_normalizer_master.json").readText(),
            ),
        )
    }

    private fun intent(id: String) = Proposal(Target.Intent(id, id, ""), 0.9, Source.INTENT_ENGINE)

    private fun idOf(p: Proposal?) = (p?.target as? Target.Intent)?.id

    @Test
    fun `a follow-up continues the last command`() {
        assertEquals("VOLUME_UP", idOf(FollowUp.read("بعد", intent("VOLUME_UP"))))
        assertEquals("VOLUME_DOWN", idOf(FollowUp.read("اقل", intent("VOLUME_UP"))))
        assertEquals("BRIGHTNESS_DOWN", idOf(FollowUp.read("اقل شوي", intent("BRIGHTNESS_UP"))))
        assertEquals("SET_FLASHLIGHT_OFF", idOf(FollowUp.read("طفيه", intent("SET_FLASHLIGHT_ON"))))
        assertNull(FollowUp.read("بعد", null), "nothing to continue")
        assertNull(FollowUp.read("شغل الفلاش", intent("VOLUME_UP")), "a new command is not a follow-up")
    }

    @Test
    fun `one sentence can hold several commands`() {
        val ctx = BrainContext(shortcuts = emptyList(), matcher = matcher)
        val parts = Brain.split(Utterance("شغل الفلاش وعلي الصوت"), ctx)
        assertNotNull(parts)
        assertEquals(listOf("SET_FLASHLIGHT_ON", "VOLUME_UP"), parts.map { idOf(it.second) })
        assertNull(Brain.split(Utterance("شغل الفلاش"), ctx), "one command is not split")
    }

    @Test
    fun `a reminder rings in the clock with its words`() {
        val e = matcher.entityText("SET_REMINDER", "بعد ربع ساعة اطفي الطباخ")
        val steps = assertNotNull(IraqiIntentActionMapper.buildSteps("SET_REMINDER", e))
        assertEquals("device.set_timer", steps.single().type)
        assertEquals("900", steps.single().params["seconds"])
        assertEquals("طفي الطباخ", steps.single().params["label"])
        val at = assertNotNull(IraqiIntentActionMapper.buildSteps("SET_REMINDER", matcher.entityText("SET_REMINDER", "الساعة خمسة اتصل بامي")))
        assertEquals("device.set_alarm", at.single().type)
        assertEquals("اتصل بامي", at.single().params["label"])
        assertEquals(7200, IraqiEntityParsers.parseDurationSeconds("2 ساعه"))
        assertEquals(5400, IraqiEntityParsers.parseDurationSeconds("ساعه ونص"))
    }

    @Test
    fun `prayer and charge questions work without any saved shortcut`() {
        val ctx = BrainContext(shortcuts = emptyList(), matcher = matcher)
        for ((sentence, ids) in listOf(
            "صلاه الفجر" to setOf("WAMID_PRAYER_TIMES", "WAMID_NEXT_PRAYER"),
            "موعد صلاه الفجر" to setOf("WAMID_PRAYER_TIMES", "WAMID_NEXT_PRAYER"),
            "الشحن" to setOf("GET_BATTERY_LEVEL"),
        )) {
            val d = Brain.decideLocally(Utterance(sentence), ctx).decision
            assertTrue(d is Decision.Run && idOf(d.proposal) in ids, "$sentence -> $d")
        }
    }
}
