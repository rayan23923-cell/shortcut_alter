package com.shortcutalter.app.platform.permissions

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import com.shortcutalter.app.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * A transparent screen that asks for runtime permissions on behalf of a running shortcut,
 * from anywhere (app, widget, voice button, tile, trigger). It shows the app's own
 * explanation first (Play's prominent-disclosure rule), then the system dialog, and when
 * Android won't show the dialog any more ("don't ask again") it offers the app's settings.
 */
class PermissionRequestActivity : ComponentActivity() {

    private var requestId = -1
    private var permissions: Array<String> = emptyArray()

    private val launcher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val denied = result.filterValues { !it }.keys
        val blocked = denied.any { !ActivityCompat.shouldShowRequestPermissionRationale(this, it) }
        if (denied.isNotEmpty() && blocked) offerSettings(denied.first()) else finishWith()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestId = intent.getIntExtra(EXTRA_ID, -1)
        permissions = intent.getStringArrayExtra(EXTRA_PERMISSIONS) ?: emptyArray()
        started[requestId]?.complete(Unit)
        if (savedInstanceState != null) return
        if (permissions.isEmpty()) { finishWith(); return }
        val disclosures = permissions.mapNotNull(PermissionDisclosure::forPermission).distinct()
        showDisclosures(disclosures)
    }

    private fun showDisclosures(remaining: List<PermissionDisclosure.Kind>) {
        val kind = remaining.firstOrNull() ?: run { launcher.launch(permissions); return }
        AlertDialog.Builder(this)
            .setTitle(kind.title)
            .setMessage(kind.body)
            .setPositiveButton(R.string.disclosure_continue) { _, _ -> showDisclosures(remaining.drop(1)) }
            .setNegativeButton(R.string.disclosure_not_now) { _, _ -> finishWith() }
            .setOnCancelListener { finishWith() }
            .show()
    }

    private fun offerSettings(permission: String) {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_blocked_title)
            .setMessage(getString(R.string.permission_blocked_body, getString(PermissionGate.labelRes(permission))))
            .setPositiveButton(R.string.permission_open_settings) { _, _ ->
                runCatching {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }
                finishWith()
            }
            .setNegativeButton(R.string.disclosure_not_now) { _, _ -> finishWith() }
            .setOnCancelListener { finishWith() }
            .show()
    }

    private fun finishWith() {
        pending.remove(requestId)?.complete(Unit)
        finish()
    }

    override fun onDestroy() {
        // Closed some other way (back, recents): don't leave the shortcut waiting.
        if (isFinishing) pending.remove(requestId)?.complete(Unit)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_ID = "request_id"
        private const val EXTRA_PERMISSIONS = "permissions"
        private val ids = AtomicInteger()
        private val pending = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()
        private val started = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()

        /**
         * Shows the request and waits until the user is done. Returns false if the screen
         * couldn't open (Android blocks activity starts from the background); the caller
         * re-checks what was actually granted either way.
         */
        suspend fun request(context: Context, permissions: List<String>): Boolean {
            val id = ids.incrementAndGet()
            val done = CompletableDeferred<Unit>().also { pending[id] = it }
            val opened = CompletableDeferred<Unit>().also { started[id] = it }
            try {
                val intent = Intent(context, PermissionRequestActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(EXTRA_ID, id)
                    .putExtra(EXTRA_PERMISSIONS, permissions.toTypedArray())
                runCatching { context.startActivity(intent) }.onFailure { return false }
                if (withTimeoutOrNull(4_000) { opened.await() } == null) return false
                return withTimeoutOrNull(5 * 60_000L) { done.await() } != null
            } finally {
                pending.remove(id)
                started.remove(id)
            }
        }
    }
}
