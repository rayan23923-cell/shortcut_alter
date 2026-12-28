package com.shortcutalter.app.di

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.shortcutalter.app.ai.AiCommandFallback
import com.shortcutalter.app.ai.AiShortcutGenerator
import com.shortcutalter.app.ai.VoicePhraseGenerator
import com.shortcutalter.app.data.BackupManager
import com.shortcutalter.app.data.FileShortcutRepository
import com.shortcutalter.app.data.NoteRepository
import com.shortcutalter.app.data.RecentActionsStore
import com.shortcutalter.app.data.RecentRunsStore
import com.shortcutalter.app.data.ShortcutExporter
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.data.TaskRepository
import com.shortcutalter.app.platform.DocumentImporter
import com.shortcutalter.app.platform.FilePicker
import com.shortcutalter.app.platform.PhotoCapture
import com.shortcutalter.app.platform.PhotoPicker
import com.shortcutalter.app.platform.PlatformActionRegistry
import com.shortcutalter.app.platform.permissions.PermissionDisclosure
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.trigger.AiSettingsStore
import com.shortcutalter.app.trigger.AirplaneModeTriggerStore
import com.shortcutalter.app.trigger.BluetoothEventStore
import com.shortcutalter.app.trigger.BootTriggerStore
import com.shortcutalter.app.trigger.ChargerEventStore
import com.shortcutalter.app.trigger.EmergencySettingsStore
import com.shortcutalter.app.trigger.FloatingButtonStore
import com.shortcutalter.app.trigger.HeadsetButtonService
import com.shortcutalter.app.trigger.HeadsetButtonStore
import com.shortcutalter.app.trigger.NfcTagRepository
import com.shortcutalter.app.trigger.NotificationRuleRepository
import com.shortcutalter.app.trigger.NotificationTriggerService
import com.shortcutalter.app.trigger.OnboardingStore
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.ShakeDetectorService
import com.shortcutalter.app.trigger.ShakeTriggerStore
import com.shortcutalter.app.trigger.TimeTriggerRepository
import com.shortcutalter.app.trigger.TimeTriggerScheduler
import com.shortcutalter.app.trigger.ThemeStore
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.VoiceLanguageStore
import com.shortcutalter.app.trigger.WifiTriggerStore
import com.shortcutalter.app.widget.FloatingButtonService
import com.shortcutalter.app.widget.QuickRunNotification
import com.shortcutalter.app.widget.host.HostedWidgetStore
import com.shortcutalter.app.widget.host.WidgetHostController
import com.shortcutalter.core.actions.CoreActions
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Manual DI root — no Hilt/Dagger. The dependency graph here is shallow and static
 * (one repository, one registry, one runner), so a reflection-based framework would
 * add build time and indirection without earning its keep. Grows into Hilt the day
 * a second build variant or a scoped (per-screen) dependency shows up.
 */
class AppContainer(context: Context) {
    /** Safe to retain past any single Activity's lifetime, unlike [context] itself. */
    val appContext: Context = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val permissionGate = PermissionGate(
        appContext = context,
        request = { permissions -> permissionRequester?.invoke(permissions) },
        requestWriteSettings = { writeSettingsRequester?.invoke() ?: false },
    )

    /** Optional in-app requester; when null, PermissionGate uses PermissionRequestActivity,
     * which works from widgets, tiles and voice runs as well as from inside the app. */
    var permissionRequester: (suspend (List<String>) -> Boolean)? = null

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var writeSettingsRequester: (suspend () -> Boolean)? = null

    val photoCapture = PhotoCapture(context) { uri -> photoCaptureRequester?.invoke(uri) ?: false }

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var photoCaptureRequester: (suspend (Uri) -> Boolean)? = null

    val repository: ShortcutRepository = FileShortcutRepository(
        file = File(context.filesDir, "shortcuts.json"),
        externalScope = appScope,
    )

    val recentActionsStore = RecentActionsStore(context)

    val recentRunsStore = RecentRunsStore(context)

    val shortcutExporter = ShortcutExporter(context)

    val documentImporter = DocumentImporter(context) { documentImportRequester?.invoke() }

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var documentImportRequester: (suspend () -> Uri?)? = null

    val timeTriggerRepository = TimeTriggerRepository(File(context.filesDir, "time_triggers.json"))

    val timeTriggerScheduler = TimeTriggerScheduler(context)

    val chargerEventStore = ChargerEventStore(context)

    val bluetoothEventStore = BluetoothEventStore(context)

    val airplaneModeTriggerStore = AirplaneModeTriggerStore(context)

    val bootTriggerStore = BootTriggerStore(context)

    val wifiTriggerStore = WifiTriggerStore(context)

    val shakeTriggerStore = ShakeTriggerStore(context)

    val quickRunStore = QuickRunStore(context)

    /** Function-typed vals for the same reason [startShakeService]/[stopShakeService]
     * are: `context` is only in scope inside property initializers here, not a regular
     * external caller like `NavGraph`. */
    val postQuickRunNotification: () -> Unit = { QuickRunNotification.post(context) }

    val cancelQuickRunNotification: () -> Unit = { QuickRunNotification.cancel(context) }

    val floatingButtonStore = FloatingButtonStore(context)

    val voiceBorderStore = VoiceBorderStore(context)

    val voiceLanguageStore = VoiceLanguageStore(context)


    val onboardingStore = OnboardingStore(context)

    val themeStore = ThemeStore(context)

    val ttsStore = TtsStore(context)

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var overlayPermissionRequester: (suspend () -> Boolean)? = null

    /** "Display over other apps" is a special permission (same shape as
     * `PermissionGate.ensureWriteSettings`) — already-granted short-circuits before ever
     * touching [overlayPermissionRequester], same as `Settings.System.canWrite` does there. */
    val ensureOverlayPermission: suspend () -> Boolean = {
        Settings.canDrawOverlays(context) || (overlayPermissionRequester?.invoke() ?: false)
    }

    val startFloatingButton: () -> Unit = {
        // Not in the manifest when the build leaves specialUse services out.
        if (com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) {
            com.shortcutalter.app.platform.SafeStart.foregroundService(context, Intent(context, FloatingButtonService::class.java))
        }
    }

    val stopFloatingButton: () -> Unit = {
        context.stopService(Intent(context, FloatingButtonService::class.java))
    }

    /** Starts/stops ShakeDetectorService — a foreground service, so starting must use
     * startForegroundService (plain startService would crash on O+ once the service
     * calls Service.startForeground itself). Function-typed vals, not member funs,
     * because `context` is a plain constructor parameter — only in scope inside
     * property initializers (these lambdas included), not inside a regular fun body. */
    val startShakeService: () -> Unit = {
        // Not in the manifest when the build leaves specialUse services out.
        if (com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) {
            com.shortcutalter.app.platform.SafeStart.foregroundService(context, Intent(context, ShakeDetectorService::class.java))
        }
    }

    val stopShakeService: () -> Unit = {
        context.stopService(Intent(context, ShakeDetectorService::class.java))
    }

    val headsetButtonStore = HeadsetButtonStore(context)

    val startHeadsetButtonService: () -> Unit = {
        // Not in the manifest when the build leaves specialUse services out.
        if (com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) {
            com.shortcutalter.app.platform.SafeStart.foregroundService(context, Intent(context, HeadsetButtonService::class.java))
        }
    }

    val stopHeadsetButtonService: () -> Unit = {
        context.stopService(Intent(context, HeadsetButtonService::class.java))
    }

    val notificationRuleRepository = NotificationRuleRepository(File(context.filesDir, "notification_rules.json"))

    /** No request-and-result flow exists for "Notification access" either (same shape
     * as WRITE_SETTINGS/overlay) — the user finds Settings' notification-access screen
     * themselves and toggles it on, so this just re-checks the live state on demand. */
    val isNotificationAccessEnabled: () -> Boolean = { NotificationTriggerService.isEnabled(context) }

    /** Set by MainActivity: shows a Play "prominent disclosure" and returns whether the
     * user agreed. Null (no activity on screen) = no UI to explain in, so don't proceed. */
    var disclosurePresenter: (suspend (PermissionDisclosure.Kind) -> Boolean)? = null

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val openNotificationAccessSettings: () -> Unit = {
        uiScope.launch {
            val agreed = disclosurePresenter?.invoke(PermissionDisclosure.Kind.NOTIFICATION_ACCESS) ?: false
            if (agreed) {
                com.shortcutalter.app.platform.SafeStart.activity(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
    }

    /** Same special-permission shape again, for "Set Ringer Mode"'s "Do Not Disturb
     * access" instead of the notification listener. */
    val isRingerAccessEnabled: () -> Boolean = {
        context.getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted
    }

    val openRingerAccessSettings: () -> Unit = {
        com.shortcutalter.app.platform.SafeStart.activity(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    val emergencySettingsStore = EmergencySettingsStore(context)

    val noteRepository = NoteRepository(File(context.filesDir, "notes.json"))

    val taskRepository = TaskRepository(File(context.filesDir, "tasks.json")) {
        com.shortcutalter.app.widget.glass.GlassWidgets.refreshKind(appContext, com.shortcutalter.app.widget.glass.GlassWidgetKind.TODO)
        com.shortcutalter.app.todo.TodoWidgetService.notifyChanged(appContext)
    }

    val nfcTagRepository = NfcTagRepository(File(context.filesDir, "nfc_tags.json"))

    val hostedWidgetStore = HostedWidgetStore(File(context.filesDir, "hosted_widgets.json"))

    val widgetHostController = WidgetHostController(
        context = context,
        bindIfNeeded = { appWidgetId, provider -> bindWidgetRequester?.invoke(appWidgetId, provider) ?: false },
        configureIfNeeded = { appWidgetId -> configureWidgetRequester?.invoke(appWidgetId) ?: false },
    )

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var bindWidgetRequester: (suspend (appWidgetId: Int, provider: ComponentName) -> Boolean)? = null

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var configureWidgetRequester: (suspend (appWidgetId: Int) -> Boolean)? = null

    /** Set by LibraryScreen to a shortcut id while "Register NFC Tag" is awaiting a scan;
     * MainActivity checks this first when a tag is discovered. Null the rest of the time. */
    var pendingNfcRegistration: String? = null

    /** Set right before navigating to the editor with an AI-generated draft (Phase 3 of
     * docs/SMART_AI_PLAN.md) — the editor route reads this once by id, same transient-holder
     * shape as [pendingNfcRegistration], so the generated (still unsaved) `Shortcut` survives
     * the navigation call without being written to [repository] first. */
    var pendingAiDraft: Shortcut? = null

    val aiSettingsStore = AiSettingsStore(context)

    val backupManager = BackupManager(
        context = context,
        repository = repository,
        createBackupFile = { createBackupFileRequester?.invoke() },
        pickBackupFile = { restoreBackupFileRequester?.invoke() },
    )

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var createBackupFileRequester: (suspend () -> Uri?)? = null

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var restoreBackupFileRequester: (suspend () -> Uri?)? = null

    val filePicker = FilePicker(
        context = context,
        pickFile = { pickFileRequester?.invoke() },
        createFile = { name -> createFileRequester?.invoke(name) },
    )

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var pickFileRequester: (suspend () -> Uri?)? = null

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var createFileRequester: (suspend (String) -> Uri?)? = null

    val photoPicker = PhotoPicker { pickPhotoRequester?.invoke() }

    /** Set by MainActivity once its ActivityResultLauncher exists; nullable so core tests need no Activity. */
    var pickPhotoRequester: (suspend () -> Uri?)? = null

    val actionRegistry: ActionRegistry = ActionRegistry(
        CoreActions.all + PlatformActionRegistry.build(
            context, permissionGate, photoCapture, filePicker, photoPicker, noteRepository, taskRepository,
            aiSettingsStore,
        ),
    )

    val voicePhraseGenerator = VoicePhraseGenerator(aiSettingsStore, repository, appScope)
    val aiShortcutGenerator = AiShortcutGenerator(appContext, aiSettingsStore, actionRegistry, voicePhraseGenerator)

    val aiCommandFallback = AiCommandFallback(aiSettingsStore)
    val aiCommandBrain = com.shortcutalter.app.ai.AiCommandBrain(aiSettingsStore)
    val aiAnswer = com.shortcutalter.app.ai.AiAnswer(aiSettingsStore)

    val runner = ShortcutRunner(actionRegistry, lookup = { nameOrId ->
        repository.shortcuts.value.find { it.id == nameOrId } ?: repository.shortcuts.value.find { it.name == nameOrId }
    })
}
