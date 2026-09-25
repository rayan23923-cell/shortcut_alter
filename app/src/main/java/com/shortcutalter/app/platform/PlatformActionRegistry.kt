package com.shortcutalter.app.platform

import android.content.Context
import com.shortcutalter.app.platform.actions.AlarmActions
import com.shortcutalter.app.platform.actions.AppLaunchActions
import com.shortcutalter.app.platform.actions.AudioActions
import com.shortcutalter.app.platform.actions.BarcodeActions
import com.shortcutalter.app.platform.actions.BrightnessActions
import com.shortcutalter.app.platform.actions.CalendarActions
import com.shortcutalter.app.platform.actions.CameraActions
import com.shortcutalter.app.platform.actions.ClipboardActions
import com.shortcutalter.app.platform.actions.LocationActions
import com.shortcutalter.app.platform.actions.ContactActions
import com.shortcutalter.app.platform.actions.DeviceInfoActions
import com.shortcutalter.app.platform.actions.FileActions
import com.shortcutalter.app.platform.actions.GeocodeActions
import com.shortcutalter.app.data.NoteRepository
import com.shortcutalter.app.data.TaskRepository
import com.shortcutalter.app.platform.actions.MediaControlActions
import com.shortcutalter.app.platform.actions.MessagingActions
import com.shortcutalter.app.platform.actions.NoteActions
import com.shortcutalter.app.platform.actions.NotificationActions
import com.shortcutalter.app.platform.actions.OcrActions
import com.shortcutalter.app.platform.actions.PhoneActions
import com.shortcutalter.app.platform.actions.PhotoActions
import com.shortcutalter.app.platform.actions.QrCodeActions
import com.shortcutalter.app.platform.actions.RunIntentActions
import com.shortcutalter.app.platform.actions.SettingsPanelActions
import com.shortcutalter.app.platform.actions.SpeechActions
import com.shortcutalter.app.platform.actions.TaskActions
import com.shortcutalter.app.platform.actions.TorchActions
import com.shortcutalter.app.platform.actions.TranslateActions
import com.shortcutalter.app.platform.actions.VibrationActions
import com.shortcutalter.app.platform.actions.VisionActions
import com.shortcutalter.app.platform.actions.VolumeActions
import com.shortcutalter.app.platform.actions.WeatherActions
import com.shortcutalter.app.platform.actions.WebActions
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.trigger.AiSettingsStore
import com.shortcutalter.core.engine.ActionHandler

/**
 * Everything that needs an Android [Context] to run. Kept separate from
 * `core.actions.CoreActions` (pure Kotlin, unit-testable without Robolectric)
 * so adding a platform action never touches the engine module.
 */
object PlatformActionRegistry {
    fun build(
        context: Context,
        permissions: PermissionGate,
        photoCapture: PhotoCapture,
        filePicker: FilePicker,
        photoPicker: PhotoPicker,
        noteRepository: NoteRepository,
        taskRepository: TaskRepository,
        aiSettingsStore: AiSettingsStore,
    ): List<ActionHandler> {
        val appContext = context.applicationContext
        return AppLaunchActions(appContext).all +
            ClipboardActions(appContext).all +
            VibrationActions(appContext, permissions).all +
            TorchActions(appContext, permissions).all +
            NotificationActions(appContext, permissions).all +
            WebActions(appContext).all +
            DeviceInfoActions(appContext).all +
            ContactActions(appContext, permissions).all +
            VolumeActions(appContext).all +
            MediaControlActions(appContext).all +
            PhoneActions(appContext, permissions).all +
            MessagingActions(appContext).all +
            AlarmActions(appContext).all +
            LocationActions(appContext, permissions).all +
            QrCodeActions(appContext).all +
            CameraActions(photoCapture).all +
            BarcodeActions(appContext).all +
            OcrActions(appContext).all +
            SpeechActions(appContext).all +
            BrightnessActions(appContext, permissions).all +
            SettingsPanelActions(appContext, permissions).all +
            RunIntentActions(appContext).all +
            FileActions(filePicker).all +
            PhotoActions(appContext, photoPicker, permissions).all +
            AudioActions(appContext, permissions, filePicker).all +
            CalendarActions(appContext, permissions).all +
            GeocodeActions(appContext).all +
            WeatherActions.all +
            TranslateActions().all +
            NoteActions(noteRepository).all +
            TaskActions(taskRepository).all +
            VisionActions(appContext, aiSettingsStore).all
    }
}
