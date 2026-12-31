package com.shortcutalter.app.nlu

import android.app.NotificationManager
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import com.shortcutalter.app.memo.VoiceMemosActivity
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.weather.WeatherActivity
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.glass.TorchToggleReceiver
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.flow.first

/**
 * Catalog commands that Android itself carries out: settings screens, the system camera,
 * gallery, clock, calendar, contacts, files, messaging apps, Do Not Disturb, weather.
 * [IraqiIntentActionMapper] covers the commands built from shortcut steps and
 * [WamidVoiceIntents] Wamid's own features; together the three must cover every intent in
 * the catalog (CatalogCoverageTest fails otherwise), so nothing is ever understood but
 * impossible to run.
 *
 * Only standard, documented Intents and APIs (Play-policy safe, no Play services).
 */
object SystemIntentCommands {
    sealed interface Outcome {
        /** Open the first of these that the phone can handle. */
        data class Open(val intents: List<Intent>) : Outcome
        /** Show and speak an answer. */
        data class Say(val text: String) : Outcome
        /** Already done here. */
        data object Done : Outcome
    }

    /** The intent ids handled here. Pure, for canRun and the coverage test. */
    val ids: Set<String> = setOf(
        "OPEN_FRONT_CAMERA", "RECORD_VIDEO", "RECORD_VOICE_NOTE", "OPEN_GALLERY", "SAVE_TO_GALLERY",
        "OPEN_SETTINGS", "OPEN_SOUND_SETTINGS", "OPEN_NETWORK_SETTINGS", "OPEN_DISPLAY_SETTINGS",
        "OPEN_BATTERY_SETTINGS", "OPEN_LOCATION_SETTINGS", "OPEN_NOTIFICATION_SETTINGS", "OPEN_DND_SETTINGS",
        "SET_DND", "DISABLE_DND", "TOGGLE_FLASHLIGHT",
        "OPEN_ALARM_APP", "OPEN_CALENDAR", "FIND_CALENDAR_EVENTS", "OPEN_CONTACTS", "OPEN_FILES",
        "PLAY_MEDIA_SEARCH", "APP_SEARCH",
        "SEND_SMS", "COMPOSE_SMS", "WHATSAPP_MESSAGE", "TELEGRAM_MESSAGE", "SEND_EMAIL", "SHARE_CONTENT",
        "GET_CURRENT_WEATHER", "GET_WEATHER_FORECAST", "GET_ADDRESS_FROM_LOCATION", "MAKE_PDF",
        "REPEAT_LAST", "STOP_EXECUTION", "CONFIRM", "CANCEL",
    )

    /** Whether [handle] can carry out [id] with [entity]. */
    fun canRun(id: String, entity: String): Boolean = id in ids && !(id in NEEDS_WORDS && entity.isBlank())

    /** Commands that mean nothing without their words ("شغل اغنية" with no song is "play"). */
    private val NEEDS_WORDS = setOf("APP_SEARCH", "PLAY_MEDIA_SEARCH")

    suspend fun handle(context: Context, id: String, entity: String): Outcome? {
        val e = entity.trim()
        return when (id) {
            "OPEN_FRONT_CAMERA" -> open(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                    .putExtra("android.intent.extras.CAMERA_FACING", 1)
                    .putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                    .putExtra("android.intent.extra.USE_FRONT_CAMERA", true),
            )
            "RECORD_VIDEO" -> open(Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA))
            "RECORD_VOICE_NOTE" -> open(VoiceMemosActivity.record(context))
            "OPEN_GALLERY", "SAVE_TO_GALLERY" -> open(
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
                Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
            )

            "OPEN_SETTINGS" -> open(Intent(Settings.ACTION_SETTINGS))
            "OPEN_SOUND_SETTINGS" -> settings(Settings.ACTION_SOUND_SETTINGS)
            "OPEN_NETWORK_SETTINGS" -> settings(Settings.ACTION_WIRELESS_SETTINGS)
            "OPEN_DISPLAY_SETTINGS" -> settings(Settings.ACTION_DISPLAY_SETTINGS)
            "OPEN_BATTERY_SETTINGS" -> open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), Intent(Settings.ACTION_SETTINGS))
            "OPEN_LOCATION_SETTINGS" -> settings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            "OPEN_NOTIFICATION_SETTINGS" -> open(Intent("android.settings.NOTIFICATION_SETTINGS"), Intent(Settings.ACTION_SETTINGS))
            "OPEN_DND_SETTINGS" -> open(Intent("android.settings.ZEN_MODE_SETTINGS"), Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            "SET_DND", "DISABLE_DND" -> dnd(context, on = id == "SET_DND")
            "TOGGLE_FLASHLIGHT" -> {
                val on = !TorchToggleReceiver.isOn(context)
                if (TorchToggleReceiver.setTorch(context, on)) {
                    context.getSharedPreferences("glass_torch", Context.MODE_PRIVATE).edit().putBoolean("torch_on", on).apply()
                    Outcome.Done
                } else {
                    Outcome.Say("ما لگيت فلاش بهالموبايل")
                }
            }

            "OPEN_ALARM_APP" -> open(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            "OPEN_CALENDAR", "FIND_CALENDAR_EVENTS" -> open(
                Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()),
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
            )
            "OPEN_CONTACTS" -> open(
                Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI),
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS),
            )
            "OPEN_FILES" -> open(
                *listOfNotNull(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES) else null,
                    Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),
                ).toTypedArray(),
            )

            "PLAY_MEDIA_SEARCH" -> if (e.isBlank()) {
                open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
            } else {
                open(
                    Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(SearchManager.QUERY, e)
                        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"),
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + IraqiEntityParsers.urlEncode(e))),
                )
            }
            "APP_SEARCH" -> if (e.isBlank()) null else open(Intent(Intent.ACTION_VIEW, Uri.parse(IraqiEntityParsers.googleSearchUrl(e))))

            "SEND_SMS", "COMPOSE_SMS" -> open(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", e))
            "WHATSAPP_MESSAGE" -> open(share(e).setPackage("com.whatsapp"), share(e).setPackage("com.whatsapp.w4b"), chooser(e))
            "TELEGRAM_MESSAGE" -> open(share(e).setPackage("org.telegram.messenger"), share(e).setPackage("org.thunderdog.challegram"), chooser(e))
            "SEND_EMAIL" -> open(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_TEXT, e))
            "SHARE_CONTENT" -> {
                val text = e.ifBlank { clipboardText(context) }
                if (text.isBlank()) Outcome.Say("انسخ الشي اللي تريد تشاركه أول، أو گلي شنو أشارك") else open(chooser(text))
            }

            "GET_CURRENT_WEATHER", "GET_WEATHER_FORECAST" -> open(Intent(context, WeatherActivity::class.java))
            "GET_ADDRESS_FROM_LOCATION" -> open(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + IraqiEntityParsers.urlEncode(e.ifBlank { "موقعي" }))))
            "MAKE_PDF" -> Outcome.Say("للـ PDF: افتح الشي اللي تريده واختار طباعة، بعدين «حفظ كـ PDF»")

            "REPEAT_LAST" -> repeatLast(context)
            "STOP_EXECUTION", "CANCEL" -> Outcome.Say("تمام، ألغيت")
            "CONFIRM" -> Outcome.Say("تمام")
            else -> null
        }
    }

    private fun open(vararg intents: Intent) = Outcome.Open(intents.toList())

    private fun settings(action: String) = open(Intent(action), Intent(Settings.ACTION_SETTINGS))

    private fun share(text: String) = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    private fun chooser(text: String) = Intent.createChooser(share(text), null)

    private fun clipboardText(context: Context): String = runCatching {
        context.getSystemService(android.content.ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
    }.getOrNull().orEmpty()

    /** Do Not Disturb needs the user's one-time "Do Not Disturb access"; without it, open that page. */
    private fun dnd(context: Context, on: Boolean): Outcome {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return Outcome.Say("ما أگدر أوصل لعدم الإزعاج")
        if (!nm.isNotificationPolicyAccessGranted) {
            return open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
        return Outcome.Say(if (on) "فعّلت عدم الإزعاج" else "طفيت عدم الإزعاج")
    }

    private suspend fun repeatLast(context: Context): Outcome {
        val container = (context.applicationContext as ShortcutAlterApp).container
        val lastId = runCatching { container.recentRunsStore.recentRuns.first().firstOrNull()?.shortcutId }.getOrNull()
        val shortcut = container.repository.shortcuts.value.firstOrNull { it.id == lastId }
            ?: return Outcome.Say("ما عندي أمر سابق أكرره")
        container.recentRunsStore.recordRun(shortcut.id)
        container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
        return Outcome.Done
    }
}
