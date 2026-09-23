package com.shortcutalter.app.widget

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.shortcutalter.app.trigger.QuickRunReceiver
import java.util.Locale

/**
 * A trampoline with no UI of its own (translucent theme, same trick as
 * [RunShortcutActivity]) — launches the system's own speech recognizer, then hands
 * whatever it heard to [QuickRunReceiver] exactly like a typed RemoteInput reply would.
 * Android itself requires the device to be unlocked before this can show over a locked
 * screen, so voice never bypasses the "don't run anything sight-unseen while locked" rule
 * [QuickRunReceiver] enforces for the typed path.
 */
class VoiceRunActivity : ComponentActivity() {
    private val recognize = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (text != null) {
            // QuickRunReceiver's own post() calls (a match, no match, or queued-for-unlock)
            // land moments later and overwrite this — it exists only so the notification
            // doesn't sit on "Type or say a shortcut's name" while that lookup is in
            // flight, which reads as if the voice input was never heard at all.
            QuickRunNotification.post(this, "Searching for \"$text\"…")
            sendBroadcast(Intent(this, QuickRunReceiver::class.java).putExtra(QuickRunReceiver.EXTRA_QUERY, text))
        } else {
            Toast.makeText(this, "Didn't catch that", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Which shortcut?")
        }
        if (intent.resolveActivity(packageManager) == null) {
            Toast.makeText(this, "No speech recognizer available on this device", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        recognize.launch(intent)
    }
}
