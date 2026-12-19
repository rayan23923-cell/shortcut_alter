package com.shortcutalter.core.automation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * "If this happens, do that" — the simple automation model behind the Automations screen.
 *
 * Deliberately smaller than a shortcut: one trigger and one action, both picked from short
 * fixed lists, so a rule can always be read back as one plain sentence ([RuleSentence]).
 * Anything bigger is a shortcut, and [AutoAction.RunShortcut] is the bridge to it.
 */
@Serializable
sealed interface AutoTrigger {
    @Serializable @SerialName("headphones_in") data object HeadphonesIn : AutoTrigger
    @Serializable @SerialName("headphones_out") data object HeadphonesOut : AutoTrigger
    @Serializable @SerialName("charger_in") data object ChargerIn : AutoTrigger
    @Serializable @SerialName("charger_out") data object ChargerOut : AutoTrigger
    @Serializable @SerialName("battery_low") data object BatteryLow : AutoTrigger

    /** At the adhan of [prayer] (a [com.shortcutalter.core.prayer.Prayer] name), or of all
     * five daily prayers when it is null. */
    @Serializable @SerialName("prayer") data class PrayerTime(val prayer: String? = null) : AutoTrigger

    /** Every day at [hour]:[minute] (24 h, device time zone). */
    @Serializable @SerialName("time") data class TimeOfDay(val hour: Int, val minute: Int) : AutoTrigger
}

enum class RingerMode { SILENT, VIBRATE, NORMAL }

@Serializable
sealed interface AutoAction {
    /** Resumes whatever was last playing (a media "play" key press, any app). */
    @Serializable @SerialName("play") data object ResumeMusic : AutoAction
    @Serializable @SerialName("pause") data object PauseMusic : AutoAction

    @Serializable @SerialName("open_app") data class OpenApp(val packageName: String, val label: String) : AutoAction

    /** Switches the ringer; when [restoreAfterMinutes] is set, the previous mode comes back
     * on its own after that long (prayer: silent for 20 minutes). */
    @Serializable @SerialName("ringer")
    data class Ringer(val mode: RingerMode, val restoreAfterMinutes: Int? = null) : AutoAction

    @Serializable @SerialName("remind") data class Remind(val text: String) : AutoAction

    @Serializable @SerialName("shortcut") data class RunShortcut(val shortcutId: String, val name: String) : AutoAction
}

@Serializable
data class AutomationRule(
    val id: String,
    val trigger: AutoTrigger,
    val action: AutoAction,
    val enabled: Boolean = true,
    /** The [AutomationTemplates] entry this came from, so the template shows as added. */
    val templateId: String? = null,
)

object AutomationCodec {
    const val FORMAT_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    @Serializable
    private data class Envelope(val version: Int, val rules: List<AutomationRule>)

    fun encode(rules: List<AutomationRule>): String =
        json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, rules))

    /** Unreadable or newer data yields an empty list rather than a crash at startup. */
    fun decode(text: String): List<AutomationRule> = runCatching {
        val envelope = json.decodeFromString(Envelope.serializer(), text)
        if (envelope.version > FORMAT_VERSION) emptyList() else envelope.rules
    }.getOrDefault(emptyList())
}

/** Which kind of trigger an event is, for matching rules against an incoming event. */
fun AutoTrigger.matches(event: AutoTrigger): Boolean = when (this) {
    is AutoTrigger.PrayerTime -> event is AutoTrigger.PrayerTime && (prayer == null || prayer == event.prayer)
    is AutoTrigger.TimeOfDay -> event is AutoTrigger.TimeOfDay && hour == event.hour && minute == event.minute
    else -> this == event
}
