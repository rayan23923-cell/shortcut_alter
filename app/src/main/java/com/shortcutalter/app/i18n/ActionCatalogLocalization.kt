package com.shortcutalter.app.i18n

import android.content.Context
import androidx.annotation.StringRes
import com.shortcutalter.app.R
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/**
 * i18n (Arabic + English) for the action catalog. `:core`'s [ActionDefinition] is a plain
 * Kotlin/JVM data class with no access to Android string resources (`:core`'s own build has
 * no Android plugin at all), so its `title`/`description` stay English literals — the stable
 * canonical/fallback text `:core`'s own unit tests already assert against. This object is the
 * `:app`-side overlay: a lookup from each definition's stable `type` string to a pair of
 * `@StringRes` ids, resolved at render time by [ActionDefinition.localizedTitle] and
 * [ActionDefinition.localizedDescription] instead of reading the raw fields directly.
 *
 * A `type` with no entry here (only possible if a new action is added to a platform/core
 * actions file without a matching entry added below) falls back to the raw English field
 * rather than crashing — missing a translation should never break the picker.
 */
object ActionCatalogLocalization {
    private val entries: Map<String, Pair<Int, Int>> = mapOf(
        "control.if" to (R.string.act_control_if_title to R.string.act_control_if_desc),
        "control.repeat" to (R.string.act_control_repeat_title to R.string.act_control_repeat_desc),
        "control.repeat_each" to (R.string.act_control_repeat_each_title to R.string.act_control_repeat_each_desc),
        "control.stop" to (R.string.act_control_stop_title to R.string.act_control_stop_desc),
        "control.otherwise" to (R.string.act_control_otherwise_title to R.string.act_control_otherwise_desc),
        "control.end_if" to (R.string.act_control_end_if_title to R.string.act_control_end_if_desc),
        "control.end_repeat" to (R.string.act_control_end_repeat_title to R.string.act_control_end_repeat_desc),

        "text.text" to (R.string.act_text_text_title to R.string.act_text_text_desc),
        "text.replace" to (R.string.act_text_replace_title to R.string.act_text_replace_desc),
        "text.case" to (R.string.act_text_case_title to R.string.act_text_case_desc),
        "text.split" to (R.string.act_text_split_title to R.string.act_text_split_desc),
        "text.combine" to (R.string.act_text_combine_title to R.string.act_text_combine_desc),
        "variable.set" to (R.string.act_variable_set_title to R.string.act_variable_set_desc),
        "variable.add" to (R.string.act_variable_add_title to R.string.act_variable_add_desc),
        "variable.get" to (R.string.act_variable_get_title to R.string.act_variable_get_desc),
        "list.count" to (R.string.act_list_count_title to R.string.act_list_count_desc),
        "math.calculate" to (R.string.act_math_calculate_title to R.string.act_math_calculate_desc),
        "math.random" to (R.string.act_math_random_title to R.string.act_math_random_desc),
        "date.current" to (R.string.act_date_current_title to R.string.act_date_current_desc),
        "scripting.wait" to (R.string.act_scripting_wait_title to R.string.act_scripting_wait_desc),
        "scripting.comment" to (R.string.act_scripting_comment_title to R.string.act_scripting_comment_desc),
        "scripting.run_shortcut" to (R.string.act_scripting_run_shortcut_title to R.string.act_scripting_run_shortcut_desc),
        "interaction.show_result" to (R.string.act_interaction_show_result_title to R.string.act_interaction_show_result_desc),
        "interaction.ask" to (R.string.act_interaction_ask_title to R.string.act_interaction_ask_desc),
        "interaction.choose" to (R.string.act_interaction_choose_title to R.string.act_interaction_choose_desc),

        "text.match_regex" to (R.string.act_text_match_regex_title to R.string.act_text_match_regex_desc),
        "text.base64_encode" to (R.string.act_text_base64_encode_title to R.string.act_text_base64_encode_desc),
        "text.base64_decode" to (R.string.act_text_base64_decode_title to R.string.act_text_base64_decode_desc),
        "text.url_encode" to (R.string.act_text_url_encode_title to R.string.act_text_url_encode_desc),
        "text.url_decode" to (R.string.act_text_url_decode_title to R.string.act_text_url_decode_desc),
        "text.extract" to (R.string.act_text_extract_title to R.string.act_text_extract_desc),

        "data.parse_json" to (R.string.act_data_parse_json_title to R.string.act_data_parse_json_desc),
        "data.get_value" to (R.string.act_data_get_value_title to R.string.act_data_get_value_desc),
        "data.set_value" to (R.string.act_data_set_value_title to R.string.act_data_set_value_desc),

        "location.maps_link" to (R.string.act_location_maps_link_title to R.string.act_location_maps_link_desc),
        "location.directions_link" to (R.string.act_location_directions_link_title to R.string.act_location_directions_link_desc),

        "device.set_volume" to (R.string.act_device_set_volume_title to R.string.act_device_set_volume_desc),
        "device.get_volume" to (R.string.act_device_get_volume_title to R.string.act_device_get_volume_desc),
        "device.set_ringer_mode" to (R.string.act_device_set_ringer_mode_title to R.string.act_device_set_ringer_mode_desc),
        "communication.get_contact" to (R.string.act_communication_get_contact_title to R.string.act_communication_get_contact_desc),
        "communication.add_favorite" to (R.string.act_communication_add_favorite_title to R.string.act_communication_add_favorite_desc),
        "communication.block_number" to (R.string.act_communication_block_number_title to R.string.act_communication_block_number_desc),
        "communication.unblock_number" to (R.string.act_communication_unblock_number_title to R.string.act_communication_unblock_number_desc),
        "communication.call" to (R.string.act_communication_call_title to R.string.act_communication_call_desc),
        "tasks.add" to (R.string.act_tasks_add_title to R.string.act_tasks_add_desc),
        "notes.add" to (R.string.act_notes_add_title to R.string.act_notes_add_desc),
        "device.battery_level" to (R.string.act_device_battery_level_title to R.string.act_device_battery_level_desc),
        "device.is_charging" to (R.string.act_device_is_charging_title to R.string.act_device_is_charging_desc),
        "text.translate" to (R.string.act_text_translate_title to R.string.act_text_translate_desc),
        "device.set_alarm" to (R.string.act_device_set_alarm_title to R.string.act_device_set_alarm_desc),
        "device.set_timer" to (R.string.act_device_set_timer_title to R.string.act_device_set_timer_desc),
        "media.pick_photo" to (R.string.act_media_pick_photo_title to R.string.act_media_pick_photo_desc),
        "media.save_to_gallery" to (R.string.act_media_save_to_gallery_title to R.string.act_media_save_to_gallery_desc),
        "media.resize_image" to (R.string.act_media_resize_image_title to R.string.act_media_resize_image_desc),
        "media.rotate_image" to (R.string.act_media_rotate_image_title to R.string.act_media_rotate_image_desc),
        "media.crop_image" to (R.string.act_media_crop_image_title to R.string.act_media_crop_image_desc),
        "media.convert_image_format" to (R.string.act_media_convert_image_format_title to R.string.act_media_convert_image_format_desc),
        "device.take_screenshot" to (R.string.act_device_take_screenshot_title to R.string.act_device_take_screenshot_desc),
        "web.open_url" to (R.string.act_web_open_url_title to R.string.act_web_open_url_desc),
        "web.share" to (R.string.act_web_share_title to R.string.act_web_share_desc),
        "web.get_contents" to (R.string.act_web_get_contents_title to R.string.act_web_get_contents_desc),
        "apps.open_app" to (R.string.act_apps_open_app_title to R.string.act_apps_open_app_desc),
        "weather.current" to (R.string.act_weather_current_title to R.string.act_weather_current_desc),
        "weather.forecast" to (R.string.act_weather_forecast_title to R.string.act_weather_forecast_desc),
        "media.record_audio" to (R.string.act_media_record_audio_title to R.string.act_media_record_audio_desc),
        "media.speak_text" to (R.string.act_media_speak_text_title to R.string.act_media_speak_text_desc),
        "media.list_voices" to (R.string.act_media_list_voices_title to R.string.act_media_list_voices_desc),
        "device.wifi_panel" to (R.string.act_device_wifi_panel_title to R.string.act_device_wifi_panel_desc),
        "device.bluetooth_panel" to (R.string.act_device_bluetooth_panel_title to R.string.act_device_bluetooth_panel_desc),
        "device.internet_panel" to (R.string.act_device_internet_panel_title to R.string.act_device_internet_panel_desc),
        "device.airplane_mode_settings" to (R.string.act_device_airplane_mode_settings_title to R.string.act_device_airplane_mode_settings_desc),
        "device.power_menu" to (R.string.act_device_power_menu_title to R.string.act_device_power_menu_desc),
        "location.geocode" to (R.string.act_location_geocode_title to R.string.act_location_geocode_desc),
        "calendar.add_event" to (R.string.act_calendar_add_event_title to R.string.act_calendar_add_event_desc),
        "calendar.find_events" to (R.string.act_calendar_find_events_title to R.string.act_calendar_find_events_desc),
        "file.pick" to (R.string.act_file_pick_title to R.string.act_file_pick_desc),
        "file.save" to (R.string.act_file_save_title to R.string.act_file_save_desc),
        "file.make_pdf" to (R.string.act_file_make_pdf_title to R.string.act_file_make_pdf_desc),
        "file.zip" to (R.string.act_file_zip_title to R.string.act_file_zip_desc),
        "file.unzip" to (R.string.act_file_unzip_title to R.string.act_file_unzip_desc),
        "device.run_intent" to (R.string.act_device_run_intent_title to R.string.act_device_run_intent_desc),
        "interaction.notify" to (R.string.act_interaction_notify_title to R.string.act_interaction_notify_desc),
        "device.set_brightness" to (R.string.act_device_set_brightness_title to R.string.act_device_set_brightness_desc),
        "media.recognize_text" to (R.string.act_media_recognize_text_title to R.string.act_media_recognize_text_desc),
        "media.scan_barcode" to (R.string.act_media_scan_barcode_title to R.string.act_media_scan_barcode_desc),
        "device.take_photo" to (R.string.act_device_take_photo_title to R.string.act_device_take_photo_desc),
        "media.generate_qr_code" to (R.string.act_media_generate_qr_code_title to R.string.act_media_generate_qr_code_desc),
        "device.get_location" to (R.string.act_device_get_location_title to R.string.act_device_get_location_desc),
        "communication.send_sms" to (R.string.act_communication_send_sms_title to R.string.act_communication_send_sms_desc),
        "communication.send_email" to (R.string.act_communication_send_email_title to R.string.act_communication_send_email_desc),
        "device.torch" to (R.string.act_device_torch_title to R.string.act_device_torch_desc),
        "device.vibrate" to (R.string.act_device_vibrate_title to R.string.act_device_vibrate_desc),
        "device.copy" to (R.string.act_device_copy_title to R.string.act_device_copy_desc),
        "device.paste" to (R.string.act_device_paste_title to R.string.act_device_paste_desc),
        "vision.describe_image" to (R.string.act_vision_describe_image_title to R.string.act_vision_describe_image_desc),
    )

    @StringRes
    fun titleRes(type: String): Int? = entries[type]?.first

    @StringRes
    fun descriptionRes(type: String): Int? = entries[type]?.second

    private val categoryTitles: Map<ActionCategory, Int> = mapOf(
        ActionCategory.SCRIPTING to R.string.cat_scripting,
        ActionCategory.VARIABLES to R.string.cat_variables,
        ActionCategory.DATA to R.string.cat_data,
        ActionCategory.TEXT to R.string.cat_text,
        ActionCategory.MATH to R.string.cat_math,
        ActionCategory.INTERACTION to R.string.cat_interaction,
        ActionCategory.WEB to R.string.cat_web,
        ActionCategory.APPS to R.string.cat_apps,
        ActionCategory.DEVICE to R.string.cat_device,
        ActionCategory.COMMUNICATION to R.string.cat_communication,
    )

    @StringRes
    fun categoryTitleRes(category: ActionCategory): Int? = categoryTitles[category]
}

fun ActionDefinition.localizedTitle(context: Context): String =
    ActionCatalogLocalization.titleRes(type)?.let { context.getString(it) } ?: title

fun ActionDefinition.localizedDescription(context: Context): String =
    ActionCatalogLocalization.descriptionRes(type)?.let { context.getString(it) } ?: description

fun ActionCategory.localizedTitle(context: Context): String =
    ActionCatalogLocalization.categoryTitleRes(this)?.let { context.getString(it) } ?: title
