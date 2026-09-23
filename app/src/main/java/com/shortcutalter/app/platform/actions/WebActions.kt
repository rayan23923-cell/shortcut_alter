package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Intent-based actions (opening a URL, the share sheet) plus a real HTTP fetch. None
 * of these need a runtime-dialog permission — `web.get_contents` needs `INTERNET`,
 * but that's a normal, install-time permission like `RECEIVE_BOOT_COMPLETED`/`NFC`. */
class WebActions(private val context: Context) {

    val openUrl = actionHandler(
        ActionDefinition(
            "web.open_url", "Open URL", ActionCategory.WEB, "Opens a link in the browser.",
            listOf(ParamSpec("url", "URL", default = "{{input}}")),
        ),
    ) { input, ctx ->
        launch(Intent(Intent.ACTION_VIEW, Uri.parse(UrlNormalizer.withScheme(input.text("url")))), "open that link")
        ctx.lastResult
    }

    val share = actionHandler(
        ActionDefinition(
            "web.share", "Share", ActionCategory.WEB, "Opens the system share sheet.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, ctx ->
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, input.text("text"))
        }
        launch(Intent.createChooser(intent, null), "share")
        ctx.lastResult
    }

    /** Fetches a URL and returns the response body as text — unlike [openUrl], nothing
     * opens on screen; the result becomes `{{input}}` for the next step, same as any
     * other action. Headers are "one per line, key=value" for the same reason
     * `RunIntentActions`' extras field is: an arbitrary, unbounded set of keys doesn't
     * fit a fixed `ParamSpec` list. */
    val getContents = actionHandler(
        ActionDefinition(
            "web.get_contents", "Get Contents of URL", ActionCategory.WEB,
            "Fetches a URL and returns the response body as text.",
            listOf(
                ParamSpec("url", "URL", default = "{{input}}"),
                ParamSpec("method", "Method", ParamKind.CHOICE, "GET", listOf("GET", "POST", "PUT", "DELETE")),
                ParamSpec("headers", "Headers — one per line, key=value", ParamKind.MULTILINE),
                ParamSpec("body", "Request body (optional)", ParamKind.MULTILINE),
            ),
        ),
    ) { input, _ ->
        val url = UrlNormalizer.withScheme(input.text("url"))
        val method = input.text("method").ifBlank { "GET" }.uppercase()
        val headers = IntentExtras.parse(input.text("headers"))
        val body = input.text("body")

        withContext(Dispatchers.IO) {
            val parsed = try {
                URL(url)
            } catch (e: Exception) {
                throw ShortcutException("\"$url\" isn't a valid URL")
            }
            if (parsed.protocol == "http" && !ClearTextPolicy.isAllowed(parsed.host)) {
                throw ShortcutException(
                    "\"$url\" uses plain http, which is only allowed for local-network addresses. Use https:// for public URLs.",
                )
            }
            val connection = parsed.openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 15_000
                connection.readTimeout = 15_000
                headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
                if (body.isNotBlank() && method != "GET") {
                    connection.doOutput = true
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }

                val ok = connection.responseCode in 200..299
                val text = (if (ok) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (!ok) throw ShortcutException("Request failed (HTTP ${connection.responseCode}): ${text.take(200)}")
                Value.Text(text)
            } catch (e: UnknownHostException) {
                // Same "no internet" signal as WeatherActions.fetchField — DNS
                // resolution failing is HttpURLConnection's clearest way of saying
                // the device has no working connection right now.
                throw ShortcutException("No internet connection")
            } catch (e: SocketTimeoutException) {
                throw ShortcutException("\"$url\" didn't respond in time")
            } catch (e: IOException) {
                throw ShortcutException("Couldn't reach \"$url\": ${e.message}")
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun launch(intent: Intent, verb: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            throw ShortcutException("No app on this device can $verb")
        }
        context.startActivity(intent)
    }

    val all = listOf(openUrl, share, getContents)
}

/** Pure logic split out so it's unit-testable without a Context, same as [PhoneNumbers.sanitize]. */
object UrlNormalizer {
    fun withScheme(url: String): String = if ("://" in url) url else "https://$url"
}

/** Gate for `http://` (not `https://`) requests: `usesCleartextTraffic="true"` in the manifest is
 * an all-or-nothing switch at the OS level (Android's network security config can't express "only
 * for private IPs" — it only matches literal hostnames/IPs, not CIDR ranges), so the same
 * restriction is enforced here instead, before [WebActions.getContents] ever opens a connection.
 * Public plaintext HTTP stays blocked; local devices (a router, a printer, a home-lab server) work. */
object ClearTextPolicy {
    fun isAllowed(host: String): Boolean = try {
        val addr = InetAddress.getByName(host)
        addr.isSiteLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress
    } catch (e: Exception) {
        false // unresolvable host: fail closed, same as any other bad address
    }
}
