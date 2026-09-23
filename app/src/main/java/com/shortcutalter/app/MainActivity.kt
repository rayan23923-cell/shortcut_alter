package com.shortcutalter.app

import android.net.Uri
import android.os.Bundle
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

    private val requestPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingGrant?.trySend(granted)
    }

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        pendingCapture?.trySend(saved)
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

        setContent {
            ShortcutAlterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShortcutAlterNavGraph(container)
                }
            }
        }
    }
}
