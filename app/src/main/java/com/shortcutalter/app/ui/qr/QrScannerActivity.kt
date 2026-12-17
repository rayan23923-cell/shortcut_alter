package com.shortcutalter.app.ui.qr

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.shortcutalter.app.R
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.qr.QrPayload
import com.shortcutalter.core.qr.QrPayloadParser
import java.text.DateFormat
import java.util.Date

/**
 * QR and barcode scanner that works like a phone camera's: it recognises what the code holds
 * (link, Wi-Fi, contact, phone, SMS, e-mail, place, event, product, text) and offers the
 * matching action. Live scanning uses the open-source ZXing scanner (no Play services needed,
 * works on every device); codes in a photo are read on-device with ML Kit.
 */
class QrScannerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        val autoStart = savedInstanceState == null && intent?.getBooleanExtra(EXTRA_AUTO_SCAN, true) != false
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) {
                QrScannerScreen(autoStart, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_AUTO_SCAN = "auto_scan"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QrScannerScreen(autoStart: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val history = remember { QrHistory(context) }
    var raw by rememberSaveable { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf(history.load()) }

    fun found(value: String) {
        raw = value
        history.add(value)
        items = history.load()
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let(::found)
    }
    val scope = rememberCoroutineScope()
    val gate = remember { (context.applicationContext as ShortcutAlterApp).container.permissionGate }

    fun scanLive() {
        scope.launch {
            // Our own explanation first, then Android's camera dialog (Play disclosure rule).
            val allowed = runCatching { gate.ensure("media.scan_qr") }.isSuccess
            if (!allowed) { toast(context, R.string.qr_scan_unavailable); return@launch }
            runCatching {
                scanner.launch(
                    ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
                        .setPrompt(context.getString(R.string.qr_scan_prompt))
                        .setBeepEnabled(false)
                        .setOrientationLocked(false),
                )
            }.onFailure { toast(context, R.string.qr_scan_unavailable) }
        }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
            if (image == null) {
                toast(context, R.string.qr_none_in_image)
            } else {
                BarcodeScanning.getClient().process(image)
                    .addOnSuccessListener { codes ->
                        val value = codes.firstNotNullOfOrNull { it.rawValue }
                        if (value != null) found(value) else toast(context, R.string.qr_none_in_image)
                    }
                    .addOnFailureListener { toast(context, R.string.qr_none_in_image) }
            }
        }
    }

    LaunchedEffect(Unit) { if (autoStart) scanLive() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.qr_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { scanLive() }, modifier = Modifier.weight(1f).height(56.dp)) {
                        Icon(Icons.Default.QrCodeScanner, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.qr_scan_camera), fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) {
                        Icon(Icons.Default.PhotoLibrary, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.qr_scan_photo))
                    }
                }
            }
            raw?.let { value -> item(key = "result:$value") { ResultCard(QrPayloadParser.parse(value)) } }
            if (items.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.qr_history), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { history.clear(); items = emptyList() }) {
                            Icon(Icons.Default.DeleteOutline, stringResource(R.string.qr_history_clear))
                        }
                    }
                }
                items(items, key = { it.time }) { entry ->
                    val payload = remember(entry.raw) { QrPayloadParser.parse(entry.raw) }
                    GlassCard(Modifier.fillMaxWidth(), onClick = { raw = entry.raw }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            TypeBadge(payload, small = true)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(headline(payload), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text(
                                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(entry.time)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- Result card -----------------------------------------------------------------------

private data class QrAction(val label: String, val icon: ImageVector, val primary: Boolean = false, val run: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultCard(payload: QrPayload) {
    val context = LocalContext.current
    val actions = actionsFor(context, payload)
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(payload, small = false)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(typeName(payload)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(headline(payload), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            details(payload).filter { it.second.isNotBlank() }.forEach { (label, value) ->
                Spacer(Modifier.height(8.dp))
                Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium)
            }
            if (payload is QrPayload.Url && payload.url.startsWith("http://", ignoreCase = true)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = Color(0xFFC9A05A), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.qr_insecure_link), style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9A05A))
                }
            }
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { a ->
                    if (a.primary) {
                        Button(onClick = a.run) { Icon(a.icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(a.label) }
                    } else {
                        FilledTonalButton(onClick = a.run) { Icon(a.icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(a.label) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeBadge(payload: QrPayload, small: Boolean) {
    val (icon, tint) = typeIcon(payload)
    Box(
        Modifier.size(if (small) 36.dp else 46.dp).clip(RoundedCornerShape(if (small) 10.dp else 13.dp)).background(tint.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(if (small) 20.dp else 26.dp)) }
}

private fun typeIcon(p: QrPayload): Pair<ImageVector, Color> = when (p) {
    is QrPayload.Url -> Icons.Default.Link to Color(0xFF6F8FAF)
    is QrPayload.Wifi -> Icons.Default.Wifi to Color(0xFF5F9A9A)
    is QrPayload.Contact -> Icons.Default.Person to Color(0xFF9A86B0)
    is QrPayload.Phone -> Icons.Default.Phone to Color(0xFF7E9F86)
    is QrPayload.Sms -> Icons.Default.Sms to Color(0xFF7E9F86)
    is QrPayload.Email -> Icons.Default.Email to Color(0xFFB07C86)
    is QrPayload.Geo -> Icons.Default.Place to Color(0xFFC08A5E)
    is QrPayload.Event -> Icons.Default.Event to Color(0xFFB0905E)
    is QrPayload.Product -> Icons.Default.ShoppingBag to Color(0xFF8A8F98)
    is QrPayload.Text -> Icons.Default.TextFields to Color(0xFF8A8F98)
}

private fun typeName(p: QrPayload): Int = when (p) {
    is QrPayload.Url -> R.string.qr_type_url
    is QrPayload.Wifi -> R.string.qr_type_wifi
    is QrPayload.Contact -> R.string.qr_type_contact
    is QrPayload.Phone -> R.string.qr_type_phone
    is QrPayload.Sms -> R.string.qr_type_sms
    is QrPayload.Email -> R.string.qr_type_email
    is QrPayload.Geo -> R.string.qr_type_geo
    is QrPayload.Event -> R.string.qr_type_event
    is QrPayload.Product -> if (p.isbn) R.string.qr_type_book else R.string.qr_type_product
    is QrPayload.Text -> R.string.qr_type_text
}

private fun headline(p: QrPayload): String = when (p) {
    is QrPayload.Url -> p.host.ifBlank { p.url }
    is QrPayload.Wifi -> p.ssid
    is QrPayload.Contact -> p.name.ifBlank { p.phones.firstOrNull() ?: p.emails.firstOrNull().orEmpty() }
    is QrPayload.Phone -> p.number
    is QrPayload.Sms -> p.number
    is QrPayload.Email -> p.to
    is QrPayload.Geo -> p.query.ifBlank { "%.5f, %.5f".format(java.util.Locale.US, p.lat, p.lng) }
    is QrPayload.Event -> p.summary
    is QrPayload.Product -> p.code
    is QrPayload.Text -> p.raw
}.ifBlank { p.raw }

private fun details(p: QrPayload): List<Pair<Int, String>> = when (p) {
    is QrPayload.Url -> listOf(R.string.qr_field_link to p.url)
    is QrPayload.Wifi -> listOf(
        R.string.qr_field_password to p.password,
        R.string.qr_field_security to p.security,
    )
    is QrPayload.Contact -> listOf(
        R.string.qr_field_phone to p.phones.joinToString("\n"),
        R.string.qr_field_email to p.emails.joinToString("\n"),
        R.string.qr_field_org to listOf(p.title, p.organization).filter { it.isNotBlank() }.joinToString(" · "),
        R.string.qr_field_address to p.address,
        R.string.qr_field_link to p.url,
        R.string.qr_field_note to p.note,
    )
    is QrPayload.Sms -> listOf(R.string.qr_field_message to p.body)
    is QrPayload.Email -> listOf(R.string.qr_field_subject to p.subject, R.string.qr_field_message to p.body)
    is QrPayload.Event -> listOf(
        R.string.qr_field_time to (p.startMillis?.let { s ->
            val f = if (p.allDay) DateFormat.getDateInstance(DateFormat.FULL) else DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT)
            f.format(Date(s)) + (p.endMillis?.takeIf { !p.allDay }?.let { " – " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) } ?: "")
        } ?: ""),
        R.string.qr_field_address to p.location,
        R.string.qr_field_note to p.description,
    )
    else -> emptyList()
}

// ---- Actions ---------------------------------------------------------------------------

private fun actionsFor(context: Context, p: QrPayload): List<QrAction> {
    fun s(id: Int) = context.getString(id)
    val copy = QrAction(s(R.string.qr_copy), Icons.Default.ContentCopy) { copy(context, p.raw) }
    val share = QrAction(s(R.string.qr_share), Icons.Default.Share) {
        start(context, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, p.raw), null))
    }
    val search = { q: String -> QrAction(s(R.string.qr_search), Icons.Default.Search) { webSearch(context, q) } }
    return when (p) {
        is QrPayload.Url -> listOf(
            QrAction(s(R.string.qr_open_link), Icons.Default.OpenInBrowser, primary = true) { start(context, Intent(Intent.ACTION_VIEW, Uri.parse(p.url))) },
            copy, share,
        )
        is QrPayload.Wifi -> listOfNotNull(
            QrAction(s(R.string.qr_join_wifi), Icons.Default.Wifi, primary = true) { joinWifi(context, p) },
            p.password.takeIf { it.isNotEmpty() }?.let { pw -> QrAction(s(R.string.qr_copy_password), Icons.Default.ContentCopy) { copy(context, pw) } },
        )
        is QrPayload.Contact -> listOfNotNull(
            QrAction(s(R.string.qr_add_contact), Icons.Default.PersonAdd, primary = true) { addContact(context, p.name, p.phones, p.emails, p.organization, p.title, p.address, p.note) },
            p.phones.firstOrNull()?.let { n -> QrAction(s(R.string.qr_call), Icons.Default.Call) { dial(context, n) } },
            p.emails.firstOrNull()?.let { e -> QrAction(s(R.string.qr_send_email), Icons.Default.Email) { email(context, e, "", "") } },
            share,
        )
        is QrPayload.Phone -> listOf(
            QrAction(s(R.string.qr_call), Icons.Default.Call, primary = true) { dial(context, p.number) },
            QrAction(s(R.string.qr_send_sms), Icons.Default.Sms) { sms(context, p.number, "") },
            QrAction(s(R.string.qr_add_contact), Icons.Default.PersonAdd) { addContact(context, "", listOf(p.number), emptyList(), "", "", "", "") },
            copy,
        )
        is QrPayload.Sms -> listOf(
            QrAction(s(R.string.qr_send_sms), Icons.Default.Sms, primary = true) { sms(context, p.number, p.body) },
            QrAction(s(R.string.qr_call), Icons.Default.Call) { dial(context, p.number) },
            copy,
        )
        is QrPayload.Email -> listOf(
            QrAction(s(R.string.qr_send_email), Icons.Default.Email, primary = true) { email(context, p.to, p.subject, p.body) },
            copy,
        )
        is QrPayload.Geo -> listOf(
            QrAction(s(R.string.qr_open_map), Icons.Default.Map, primary = true) {
                val label = p.query.ifBlank { "" }.let { if (it.isEmpty()) "" else "(${Uri.encode(it)})" }
                start(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:${p.lat},${p.lng}?q=${p.lat},${p.lng}$label")))
            },
            copy, share,
        )
        is QrPayload.Event -> listOf(
            QrAction(s(R.string.qr_add_event), Icons.Default.Event, primary = true) {
                val i = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, p.summary)
                    .putExtra(CalendarContract.Events.EVENT_LOCATION, p.location)
                    .putExtra(CalendarContract.Events.DESCRIPTION, p.description)
                    .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, p.allDay)
                p.startMillis?.let { i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
                p.endMillis?.let { i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
                start(context, i)
            },
            copy,
        )
        is QrPayload.Product -> listOf(
            QrAction(s(R.string.qr_search_product), Icons.Default.Search, primary = true) { webSearch(context, p.code) },
            copy,
        )
        is QrPayload.Text -> listOf(
            QrAction(s(R.string.qr_copy), Icons.Default.ContentCopy, primary = true) { copy(context, p.raw) },
            share, search(p.raw),
        )
    }
}

private fun start(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        toast(context, R.string.qr_no_app)
    } catch (e: SecurityException) {
        toast(context, R.string.qr_no_app)
    }
}

private fun toast(context: Context, res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("QR", text))
    // Android 13+ shows its own "copied" confirmation.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) toast(context, R.string.qr_copied)
}

private fun dial(context: Context, number: String) = start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))

private fun sms(context: Context, number: String, body: String) =
    start(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).putExtra("sms_body", body))

private fun email(context: Context, to: String, subject: String, body: String) = start(
    context,
    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
        .putExtra(Intent.EXTRA_SUBJECT, subject)
        .putExtra(Intent.EXTRA_TEXT, body),
)

private fun webSearch(context: Context, query: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, query))
    } catch (e: ActivityNotFoundException) {
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
    }
}

private fun addContact(
    context: Context, name: String, phones: List<String>, emails: List<String>,
    org: String, title: String, address: String, note: String,
) {
    val i = Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
    if (name.isNotBlank()) i.putExtra(ContactsContract.Intents.Insert.NAME, name)
    phones.getOrNull(0)?.let { i.putExtra(ContactsContract.Intents.Insert.PHONE, it) }
    phones.getOrNull(1)?.let { i.putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, it) }
    phones.getOrNull(2)?.let { i.putExtra(ContactsContract.Intents.Insert.TERTIARY_PHONE, it) }
    emails.getOrNull(0)?.let { i.putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
    emails.getOrNull(1)?.let { i.putExtra(ContactsContract.Intents.Insert.SECONDARY_EMAIL, it) }
    if (org.isNotBlank()) i.putExtra(ContactsContract.Intents.Insert.COMPANY, org)
    if (title.isNotBlank()) i.putExtra(ContactsContract.Intents.Insert.JOB_TITLE, title)
    if (address.isNotBlank()) i.putExtra(ContactsContract.Intents.Insert.POSTAL, address)
    if (note.isNotBlank()) i.putExtra(ContactsContract.Intents.Insert.NOTES, note)
    start(context, i)
}

/**
 * Android 11+: the system "Add Wi-Fi network?" sheet (ACTION_WIFI_ADD_NETWORKS), the same
 * one-tap flow a phone camera offers, with no location or Wi-Fi permission. Older versions
 * and WEP networks: copy the password and open Wi-Fi settings.
 */
private fun joinWifi(context: Context, w: QrPayload.Wifi) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && w.security != "WEP" && w.ssid.isNotEmpty()) {
        val suggestion = runCatching {
            WifiNetworkSuggestion.Builder().setSsid(w.ssid).setIsHiddenSsid(w.hidden).apply {
                when {
                    w.password.isEmpty() || w.security.isEmpty() -> Unit
                    w.security == "SAE" -> setWpa3Passphrase(w.password)
                    else -> setWpa2Passphrase(w.password)
                }
            }.build()
        }.getOrNull()
        if (suggestion != null) {
            start(
                context,
                Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                    .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(suggestion)),
            )
            return
        }
    }
    if (w.password.isNotEmpty()) copy(context, w.password)
    start(context, Intent(Settings.ACTION_WIFI_SETTINGS))
}

// ---- History ---------------------------------------------------------------------------

private data class QrHistoryEntry(val raw: String, val time: Long)

/** Last scans, newest first, kept only on the device. */
private class QrHistory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("qr_history", Context.MODE_PRIVATE)

    fun load(): List<QrHistoryEntry> = runCatching {
        val arr = org.json.JSONArray(prefs.getString(KEY, "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it).let { o -> QrHistoryEntry(o.getString("r"), o.getLong("t")) } }
    }.getOrDefault(emptyList())

    fun add(raw: String) {
        val list = listOf(QrHistoryEntry(raw, System.currentTimeMillis())) + load().filter { it.raw != raw }
        val arr = org.json.JSONArray()
        list.take(MAX).forEach { arr.put(org.json.JSONObject().put("r", it.raw).put("t", it.time)) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    fun clear() = prefs.edit().remove(KEY).apply()

    private companion object {
        const val KEY = "items"
        const val MAX = 40
    }
}
