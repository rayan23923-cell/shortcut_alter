package com.shortcutalter.app

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.ui.nav.ShortcutAlterNavGraph
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.ui.theme.glassFor
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.NfcTagBinding
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import com.shortcutalter.app.platform.permissions.PermissionDisclosure
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * Owns the (at most one of each) ActivityResultLaunchers a process may have and turns
 * them into the suspending callbacks [com.shortcutalter.app.di.AppContainer] needs —
 * the engine and its actions never import an Activity type.
 */
class MainActivity : ScaledActivity() {
    /** A top-level tab to jump to (voice commands like "open the widgets"); see [EXTRA_OPEN_TAB]. */
    private val openTab = androidx.compose.runtime.mutableStateOf<String?>(null)

    /** A sentence for the talk screen, from the assistant; see [sayIntent]. */
    private val said = androidx.compose.runtime.mutableStateOf<String?>(null)

    companion object {
        const val EXTRA_OPEN_TAB = "open_tab"
        private const val EXTRA_SAY = "say"

        /** Opens the talk screen already working on [request] ("سويلي اختصار ..." said to the assistant). */
        fun sayIntent(context: android.content.Context, request: String): Intent =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_SAY, request).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        const val TAB_WIDGETS = "glass_widgets"
        const val TAB_STORE = "store"
    }

    private var pendingGrant: Channel<Boolean>? = null
    private var pendingCapture: Channel<Boolean>? = null
    private var pendingWriteSettings: Channel<Boolean>? = null
    private var pendingImport: Channel<Uri?>? = null
    private var pendingBackupCreate: Channel<Uri?>? = null
    private var pendingRestorePick: Channel<Uri?>? = null
    private var pendingFilePick: Channel<Uri?>? = null
    private var pendingFileCreate: Channel<Uri?>? = null
    private var pendingPhotoPick: Channel<Uri?>? = null
    private var pendingWidgetBind: Channel<Boolean>? = null
    private var pendingWidgetConfigure: Channel<Boolean>? = null
    private var pendingOverlayPermission: Channel<Boolean>? = null

    private val requestPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingGrant?.trySend(granted)
    }

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        pendingCapture?.trySend(saved)
    }

    // ACTION_MANAGE_WRITE_SETTINGS never reports a definite result code — it's a Settings
    // screen the user backs out of manually — so we just re-check canWrite() on return.
    private val manageWriteSettings = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        pendingWriteSettings?.trySend(Settings.System.canWrite(this))
    }

    private val openDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImport?.trySend(uri)
    }

    private val createBackupDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        pendingBackupCreate?.trySend(uri)
    }

    private val restoreDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingRestorePick?.trySend(uri)
    }

    // Generic (not backup/import-specific) file pick & create, behind file.pick/
    // file.save/file.zip/file.unzip/file.make_pdf — own dedicated launchers so they
    // never collide with the JSON-import or backup ones above.
    private val pickFileDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingFilePick?.trySend(uri)
    }

    private val createFileDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        pendingFileCreate?.trySend(uri)
    }

    // Android's Photo Picker — a separate system UI process, so no runtime permission
    // is needed to pick a single photo (unlike broad gallery access).
    private val pickVisualMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        pendingPhotoPick?.trySend(uri)
    }

    // The one user-confirmation dialog a non-launcher app needs per widget it hosts —
    // see WidgetHostController's doc comment for why this replaces the launcher-only
    // LauncherApps.getShortcuts() approach.
    private val bindAppWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pendingWidgetBind?.trySend(result.resultCode == RESULT_OK)
    }

    private val configureAppWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pendingWidgetConfigure?.trySend(result.resultCode == RESULT_OK)
    }

    // Same shape as manageWriteSettings above: ACTION_MANAGE_OVERLAY_PERMISSION never
    // reports a definite result code either, so this just re-checks canDrawOverlays().
    private val manageOverlayPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        pendingOverlayPermission?.trySend(Settings.canDrawOverlays(this))
    }

    override fun onResume() {
        super.onResume()
        // The wake word stops on an app update or reboot; Wamid in front is when Android
        // lets it open the mic again, so the user's saved voice just keeps working.
        com.shortcutalter.app.wake.WakeWordService.ensureRunning(this, fromForeground = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
        // Recreated (rotation, process death): the request was already taken.
        if (savedInstanceState == null) said.value = intent?.getStringExtra(EXTRA_SAY)?.take(500)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        container.disclosurePresenter = { kind -> showDisclosure(kind) }
        container.photoCaptureRequester = { outputUri: Uri ->
            val channel = Channel<Boolean>()
            pendingCapture = channel
            takePicture.launch(outputUri)
            channel.receive()
        }
        container.writeSettingsRequester = {
            val channel = Channel<Boolean>()
            pendingWriteSettings = channel
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
            manageWriteSettings.launch(intent)
            channel.receive()
        }
        container.documentImportRequester = {
            val channel = Channel<Uri?>()
            pendingImport = channel
            openDocument.launch(arrayOf("application/json"))
            channel.receive()
        }
        container.createBackupFileRequester = {
            val channel = Channel<Uri?>()
            pendingBackupCreate = channel
            createBackupDocument.launch("shortcut_alter_backup.json")
            channel.receive()
        }
        container.restoreBackupFileRequester = {
            val channel = Channel<Uri?>()
            pendingRestorePick = channel
            restoreDocument.launch(arrayOf("application/json"))
            channel.receive()
        }
        container.pickFileRequester = {
            val channel = Channel<Uri?>()
            pendingFilePick = channel
            pickFileDocument.launch(arrayOf("*/*"))
            channel.receive()
        }
        container.createFileRequester = { suggestedName ->
            val channel = Channel<Uri?>()
            pendingFileCreate = channel
            createFileDocument.launch(suggestedName)
            channel.receive()
        }
        container.pickPhotoRequester = {
            val channel = Channel<Uri?>()
            pendingPhotoPick = channel
            pickVisualMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            channel.receive()
        }
        container.bindWidgetRequester = { appWidgetId, provider ->
            val channel = Channel<Boolean>()
            pendingWidgetBind = channel
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
            }
            bindAppWidget.launch(intent)
            channel.receive()
        }
        container.overlayPermissionRequester = overlay@{
            if (!showDisclosure(PermissionDisclosure.Kind.OVERLAY)) return@overlay false
            val channel = Channel<Boolean>()
            pendingOverlayPermission = channel
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            manageOverlayPermission.launch(intent)
            channel.receive()
        }
        container.configureWidgetRequester = { appWidgetId ->
            val configureComponent = container.widgetHostController.providerInfo(appWidgetId)?.configure
            if (configureComponent == null) {
                true
            } else {
                val channel = Channel<Boolean>()
                pendingWidgetConfigure = channel
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = configureComponent
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                configureAppWidget.launch(intent)
                channel.receive()
            }
        }

        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = glassFor(themeMode, systemDark).isDark
            // Glass redesign: the aurora backdrop runs edge to edge, under transparent
            // system bars whose icon colour follows the app's own light/dark choice (not
            // only the system's), so a forced-dark app never gets dark-on-dark status icons.
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ShortcutAlterTheme(mode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShortcutAlterNavGraph(container, openTab = openTab.value, said = said.value, onSaidTaken = { said.value = null })
                }
            }
        }

        if (savedInstanceState == null) CrashLog.offerReport(this)

        // Cold-launched by a tag scan (see the manifest's TAG_DISCOVERED intent-filter).
        handleNfcIntent(intent)
    }

    // AppWidgetHost's own contract, unrelated to this being a non-launcher host: it must
    // be listening only while something is actually around to receive widget updates.
    override fun onStart() {
        super.onStart()
        (application as ShortcutAlterApp).container.widgetHostController.host.startListening()
        // Home-screen glass widgets show live data (battery, progress, shortcut names) —
        // opening the app is a cheap, natural moment to bring them up to date.
        GlassWidgets.refreshAll(this)
    }

    override fun onStop() {
        (application as ShortcutAlterApp).container.widgetHostController.host.stopListening()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_TAB)?.let { openTab.value = it }
        intent.getStringExtra(EXTRA_SAY)?.let { said.value = it.take(500) }
        handleNfcIntent(intent)
    }

    /** Shows a [PermissionDisclosure] and suspends until the user answers it. */
    private suspend fun showDisclosure(kind: PermissionDisclosure.Kind): Boolean = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val dialog = android.app.AlertDialog.Builder(this@MainActivity)
                .setTitle(kind.title)
                .setMessage(kind.body)
                .setPositiveButton(R.string.disclosure_continue) { _, _ -> if (cont.isActive) cont.resume(true) }
                .setNegativeButton(R.string.disclosure_not_now) { _, _ -> if (cont.isActive) cont.resume(false) }
                .setOnCancelListener { if (cont.isActive) cont.resume(false) }
                .show()
            cont.invokeOnCancellation { dialog.dismiss() }
        }
    }

    /**
     * Either binds the scanned tag to the shortcut awaiting registration
     * ([com.shortcutalter.app.di.AppContainer.pendingNfcRegistration]), or — the normal
     * case — runs whichever shortcut is already bound to it. Silently does nothing for
     * an unregistered tag with no pending registration.
     */
    private fun handleNfcIntent(intent: Intent) {
        if (intent.action != NfcAdapter.ACTION_TAG_DISCOVERED) return
        @Suppress("DEPRECATION")
        val tag = intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG) ?: return
        val tagId = tag.id.joinToString("") { "%02x".format(it) }

        val container = (application as ShortcutAlterApp).container
        val pendingShortcutId = container.pendingNfcRegistration
        if (pendingShortcutId != null) {
            container.nfcTagRepository.save(NfcTagBinding(tagId = tagId, shortcutId = pendingShortcutId))
            container.pendingNfcRegistration = null
            Toast.makeText(this, getString(R.string.nfc_tag_registered), Toast.LENGTH_SHORT).show()
            return
        }

        val binding = container.nfcTagRepository.forTag(tagId) ?: return
        lifecycleScope.launch {
            val shortcut = container.repository.get(binding.shortcutId) ?: return@launch
            container.runner.run(shortcut, HeadlessUserInteraction(this@MainActivity), Value.Empty)
        }
    }
}
