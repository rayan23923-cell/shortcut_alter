package com.shortcutalter.app.memo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.speech.SpeechLanguagesActivity
import com.shortcutalter.app.speech.TinyAsrModel
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.widget.VoiceNoteRecordingService
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.memo.MemoText
import com.shortcutalter.core.memo.VoiceMemo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Voice memos: record one, read it as text, tap a word to hear just that word and pick or type the
 * right one. The list and one memo's page; [MemoStore] does the work.
 */
class VoiceMemosActivity : ScaledActivity() {
    private var open by mutableStateOf<String?>(null)
    private val store by lazy { MemoStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        open = savedInstanceState?.getString(EXTRA_MEMO)
        if (savedInstanceState == null) act(intent)
        val container = (application as ShortcutAlterApp).container
        setContent {
            val mode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = mode) { Screen() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        act(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_MEMO, open)
    }

    private fun act(intent: Intent) {
        open = intent.getStringExtra(EXTRA_MEMO)
        if (intent.getBooleanExtra(EXTRA_RECORD, false)) startRecording()
    }

    private fun startRecording() {
        if (VoiceNoteRecordingService.isRecording) return
        lifecycleScope.launch {
            try {
                (application as ShortcutAlterApp).container.permissionGate.ensure("media.record_audio")
                VoiceNoteRecordingService.start(this@VoiceMemosActivity)
            } catch (e: ShortcutException) {
                Toast.makeText(this@VoiceMemosActivity, e.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    @Composable
    private fun Screen() {
        val entries by store.entries.collectAsState()
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val recordingSince by VoiceNoteRecordingService.recordingSince.collectAsState()
        val saved by VoiceNoteRecordingService.lastSaved.collectAsState()
        // The memo that was just recorded here opens by itself.
        var waiting by remember { mutableStateOf(false) }
        LaunchedEffect(recordingSince) { if (recordingSince != null) waiting = true }
        val entry = entries?.firstOrNull { it.name == open }
        LaunchedEffect(saved, entries) {
            if (waiting && recordingSince == null && saved != null && entries.orEmpty().any { it.name == saved }) {
                open = saved
                waiting = false
            }
        }
        BackHandler(open != null) { open = null }

        Box(Modifier.fillMaxSize()) {
            if (entry != null) {
                Memo(entry) {
                    open = null
                    store.delete(entry.name)
                    scope.launch {
                        val picked = snackbar.showSnackbar(getString(R.string.memo_deleted), getString(R.string.common_undo), duration = SnackbarDuration.Long)
                        if (picked == SnackbarResult.ActionPerformed) store.restore(entry)
                    }
                }
            } else {
                MemoList(
                    entries = entries,
                    recordingSince = recordingSince,
                    level = VoiceNoteRecordingService::level,
                    onOpen = { open = it.name },
                    onRecord = { if (recordingSince != null) VoiceNoteRecordingService.stop(this@VoiceMemosActivity) else startRecording() },
                    onBack = { finish() },
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
        }
    }

    @Composable
    private fun Memo(entry: MemoEntry, onDelete: () -> Unit) {
        val scope = rememberCoroutineScope()
        val player = remember(entry.name) { MemoPlayer(applicationContext, scope) }
        DisposableEffect(player) { onDispose { player.stop() } }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }
        val place by player.place.collectAsState()
        val packs by remember { TinyAsrModel.states(applicationContext) }.collectAsState()
        val ready = remember(packs) { TinyAsrModel.isReady(applicationContext) }
        val pack = remember(packs) { TinyAsrModel.packFor(TinyAsrModel.language(applicationContext)) }

        // An older recording, or one whose text was cut short: heard as soon as it is opened and can be.
        LaunchedEffect(entry.name, ready) { if (ready && entry.memo == null && entry.work == MemoEntry.Work.None) store.hear(entry.name) }
        val sound by produceState<MemoSound?>(null, entry.name) { value = runCatching { store.sound(entry.name) }.getOrNull() }
        val vocabulary by produceState(emptyMap<String, Int>(), entry.name) {
            value = withContext(Dispatchers.Default) { MemoText.vocabulary(store.entries.value.orEmpty().mapNotNull { it.memo?.text }) }
        }
        val history = remember(entry.name) { ArrayDeque<VoiceMemo>() }
        var undos by remember(entry.name) { mutableStateOf(0) }
        var learned by remember { mutableStateOf(store.corrections.learned()) }

        MemoPage(
            entry = entry,
            place = place,
            sound = sound,
            learned = learned,
            vocabulary = vocabulary,
            model = when {
                ready -> ModelState.Ready
                pack == null || packs[pack.id] == TinyAsrModel.State.Unsupported -> ModelState.Unsupported
                else -> (packs[pack.id] as? TinyAsrModel.State.Downloading)?.let { ModelState.Downloading(it.percent) } ?: ModelState.Missing(pack.megabytes)
            },
            canUndo = undos > 0,
            actions = object : MemoActions {
                override fun back() { open = null }
                override fun play(fromMs: Int, toMs: Int, clip: Boolean, slow: Boolean) {
                    sound?.let { player.play(it, fromMs, toMs, clip, if (slow) 0.65f else 1f) }
                }
                override fun stop() = player.stop()
                override fun change(index: Int, text: String?) {
                    val memo = entry.memo ?: return
                    val word = memo.words.getOrNull(index) ?: return
                    history.addLast(memo)
                    undos = history.size
                    val words = memo.words.toMutableList()
                    if (text == null) {
                        words.removeAt(index)
                    } else {
                        val heard = word.heard ?: word.text
                        words[index] = word.copy(text = MemoText.replace(word.text, text), heard = heard.takeIf { MemoText.bare(it) != MemoText.bare(text) })
                        store.corrections.add(heard, text)
                        learned = store.corrections.learned()
                    }
                    store.put(entry.name, memo.copy(words = words))
                }
                override fun undo() {
                    val before = history.removeLastOrNull() ?: return
                    undos = history.size
                    store.put(entry.name, before)
                }
                override fun hearAgain() {
                    player.stop()
                    history.clear()
                    undos = 0
                    store.hear(entry.name)
                }
                override fun download() {
                    pack?.let { TinyAsrModel.download(applicationContext, it) }
                }
                override fun languages() = startActivity(Intent(this@VoiceMemosActivity, SpeechLanguagesActivity::class.java))
                override fun copy() {
                    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, entry.memo?.text.orEmpty()))
                    Toast.makeText(this@VoiceMemosActivity, R.string.memo_copied, Toast.LENGTH_SHORT).show()
                }
                override fun shareText() = share(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, entry.memo?.text.orEmpty()))
                override fun shareSound() {
                    val uri = FileProvider.getUriForFile(this@VoiceMemosActivity, "$packageName.fileprovider", store.recording(entry.name))
                    share(Intent(Intent.ACTION_SEND).setType("audio/mp4").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }
                override fun delete() = onDelete()
            },
        )
    }

    private fun share(intent: Intent) = startActivity(Intent.createChooser(intent, null))

    companion object {
        private const val EXTRA_MEMO = "memo"
        private const val EXTRA_RECORD = "record"

        /** The page of the memo called [name]. */
        fun open(context: Context, name: String): Intent = Intent(context, VoiceMemosActivity::class.java).putExtra(EXTRA_MEMO, name)

        /** Opens on a recording that has already begun. */
        fun record(context: Context): Intent = Intent(context, VoiceMemosActivity::class.java).putExtra(EXTRA_RECORD, true)
    }
}
