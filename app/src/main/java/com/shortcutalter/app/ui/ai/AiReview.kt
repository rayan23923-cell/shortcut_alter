package com.shortcutalter.app.ui.ai

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.LocalGlass

/**
 * Shown at the top of the editor when it opens an AI-generated draft. Google Play's
 * AI-generated content policy requires apps with generative AI to let users report or
 * flag problematic output from inside the app; this banner also reminds them that
 * every generated step must be reviewed before it's saved or run (a step can call,
 * message or change settings).
 */
@Composable
fun AiReviewBanner(shortcutName: String, stepSummary: String, modifier: Modifier = Modifier) {
    var reporting by remember { mutableStateOf(false) }
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AutoAwesome, null, tint = LocalGlass.current.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ai_review_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.ai_review_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { reporting = true }) {
                Icon(Icons.Outlined.Flag, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.ai_report_action))
            }
        }
    }
    if (reporting) {
        AiReportDialog(shortcutName, stepSummary, onDismiss = { reporting = false })
    }
}

private enum class ReportReason(val label: Int) {
    WRONG(R.string.ai_report_reason_wrong),
    HARMFUL(R.string.ai_report_reason_harmful),
    OFFENSIVE(R.string.ai_report_reason_offensive),
    OTHER(R.string.ai_report_reason_other),
}

@Composable
private fun AiReportDialog(shortcutName: String, stepSummary: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var reason by remember { mutableStateOf(ReportReason.WRONG) }
    var details by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_report_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ReportReason.entries.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = r == reason, onClick = { reason = r }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = r == reason, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(r.label))
                    }
                }
                Spacer(Modifier.padding(4.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(1000) },
                    label = { Text(stringResource(R.string.ai_report_details)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                sendReport(context, context.getString(reason.label), details, shortcutName, stepSummary)
                onDismiss()
            }) { Text(stringResource(R.string.ai_report_send)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Opens the user's email app with the report pre-filled — this app has no server of its
 * own, so the developer's support address is the report destination. */
private fun sendReport(context: Context, reason: String, details: String, shortcutName: String, stepSummary: String) {
    val body = buildString {
        appendLine("Reason: $reason")
        if (details.isNotBlank()) appendLine("Details: $details")
        appendLine()
        appendLine("Shortcut: $shortcutName")
        appendLine("Generated steps: $stepSummary")
    }
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(context.getString(R.string.support_email)))
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.ai_report_subject))
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
        Toast.makeText(context, R.string.ai_report_thanks, Toast.LENGTH_SHORT).show()
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.ai_report_no_email, Toast.LENGTH_LONG).show()
    }
}
