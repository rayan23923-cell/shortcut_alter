package com.shortcutalter.app.platform.actions

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.shortcutalter.app.platform.FilePicker
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.UserCancelledException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.delay
import java.io.File

/**
 * Records audio for a fixed duration and lets the user pick where to save it — reuses
 * [FilePicker] (Phase 9) rather than inventing a new "audio" [com.shortcutalter.core.engine.Value]
 * type, same "no generic file Value yet" limitation [FileActions]/[ZipBuilder] already
 * document. A fixed duration (rather than a start/stop pair of actions) keeps this a
 * single, self-contained step like every other action in the engine.
 */
class AudioActions(
    private val context: Context,
    private val permissions: PermissionGate,
    private val filePicker: FilePicker,
) {
    val recordAudio = actionHandler(
        ActionDefinition(
            "media.record_audio", "Record Audio", ActionCategory.DEVICE,
            "Records audio for a fixed duration, then lets the user pick where to save it.",
            listOf(
                ParamSpec("seconds", "Seconds", ParamKind.NUMBER, "5"),
                ParamSpec("filename", "Suggested file name", default = "recording.m4a"),
            ),
        ),
    ) { input, ctx ->
        permissions.ensure("media.record_audio")
        val seconds = input.number("seconds")
        if (seconds <= 0 || seconds > 300) throw ShortcutException("Recording length must be between 0 and 300 seconds")

        val tempFile = File.createTempFile("recording", ".m4a", context.cacheDir)
        val recorder = newRecorder(tempFile)
        try {
            recorder.prepare()
            recorder.start()
            delay((seconds * 1000).toLong())
        } finally {
            try {
                recorder.stop()
            } catch (e: Exception) {
                // A recorder that never really started (no mic available, say) throws
                // on stop(); its output file is unusable either way, handled below.
            }
            recorder.release()
        }

        val bytes = tempFile.readBytes()
        tempFile.delete()
        if (bytes.isEmpty()) throw ShortcutException("The recording is empty — no microphone available?")
        if (!filePicker.saveBytes(input.text("filename"), bytes)) throw UserCancelledException()
        ctx.lastResult
    }

    @Suppress("DEPRECATION")
    private fun newRecorder(outputFile: File): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        recorder.setOutputFile(outputFile.absolutePath)
        return recorder
    }

    val all = listOf(recordAudio)
}
