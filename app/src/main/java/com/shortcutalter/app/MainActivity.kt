package com.shortcutalter.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.shortcutalter.app.ui.nav.ShortcutAlterNavGraph
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import kotlinx.coroutines.channels.Channel

/**
 * Owns the (at most one of each) ActivityResultLaunchers a process may have and turns
 * them into the suspending callbacks [com.shortcutalter.app.di.AppContainer] needs —
 * the engine and its actions never import an Activity type.
 */
class MainActivity : ComponentActivity() {
    private var pendingGrant: Channel<Boolean>? = null
    private var pendingCapture: Channel<Boolean>? = null
    private var pendingWriteSettings: Channel<Boolean>? = null
    private var pendingImport: Channel<Uri?>? = null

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ShortcutAlterApp).container
        container.permissionRequester = { permission ->
            val channel = Channel<Boolean>()
            pendingGrant = channel
            requestPermission.launch(permission)
            channel.receive()
        }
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

        setContent {
            ShortcutAlterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShortcutAlterNavGraph(container)
                }
            }
        }
    }
}
