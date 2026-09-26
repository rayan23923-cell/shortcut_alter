package com.shortcutalter.app.speech

import android.content.Context
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.zip.ZipInputStream

/**
 * Downloads, unpacks, and loads the offline [VoskModelInfo] models Settings lets the user
 * pick between (Phase 10 of docs/SMART_AI_PLAN.md). Models live under
 * `filesDir/vosk_models/<folderName>/` — app-private storage, no extra permission needed
 * beyond the `INTERNET` this app already declares for `web.get_contents`/the Anthropic
 * features (see `docs/PERMISSIONS.md`).
 *
 * Blocking throughout, same convention as [com.shortcutalter.app.ai.AnthropicClient] and
 * `WebActions.getContents` — callers run this on `Dispatchers.IO` themselves.
 */
object VoskModelManager {
    class VoskModelException(message: String) : Exception(message)

    private var logLevelSet = false

    private fun ensureLogLevelSet() {
        if (!logLevelSet) {
            LibVosk.setLogLevel(LogLevel.WARNINGS)
            logLevelSet = true
        }
    }

    private fun modelsRoot(context: Context) = File(context.filesDir, "vosk_models")

    private fun modelDir(context: Context, model: VoskModelInfo) = File(modelsRoot(context), model.folderName)

    fun isDownloaded(context: Context, model: VoskModelInfo): Boolean {
        val dir = modelDir(context, model)
        return dir.isDirectory && dir.listFiles()?.isNotEmpty() == true
    }

    /** Loads an already-downloaded model. Throws [VoskModelException] if [isDownloaded]
     * would return false — callers must check/download first. Expensive (reads the whole
     * acoustic model from disk, several seconds for even the small models) — call through
     * [com.shortcutalter.app.speech.VoskModelCache] rather than directly so repeated
     * listening sessions reuse the same loaded [Model] instead of paying this cost every
     * single time. */
    fun loadModel(context: Context, model: VoskModelInfo): Model {
        if (!isDownloaded(context, model)) {
            throw VoskModelException("Model ${model.displayName} isn't downloaded yet")
        }
        ensureLogLevelSet()
        return Model(modelDir(context, model).absolutePath)
    }

    fun delete(context: Context, model: VoskModelInfo) {
        modelDir(context, model).deleteRecursively()
    }

    /**
     * Downloads [model]'s .zip to a temp file (reporting 0f..1f progress via [onProgress]
     * as bytes arrive), extracts it into place, then removes the temp file. Safe to call
     * again if a previous attempt failed partway — [isDownloaded] only reports true once
     * extraction fully succeeds, and any partial extraction from a failed attempt is wiped
     * before retrying. A [VoskModelInfo.bundledAsset] model is copied out of the APK's
     * assets instead of the network, then extracted the same way.
     */
    fun download(context: Context, model: VoskModelInfo, onProgress: (Float) -> Unit) {
        modelsRoot(context).mkdirs()
        delete(context, model) // wipe any partial extraction from a previous failed attempt
        val tempZip = File(modelsRoot(context), "${model.folderName}.download.zip")
        try {
            val asset = model.bundledAsset
            if (asset != null) {
                copyAsset(context, asset, tempZip, onProgress)
            } else {
                downloadTo(model.downloadUrl!!, tempZip, onProgress)
            }
            extractZip(tempZip, modelsRoot(context))
            if (!isDownloaded(context, model)) {
                throw VoskModelException(
                    "Downloaded ${model.displayName} but didn't find the expected " +
                        "${model.folderName} folder inside its .zip",
                )
            }
        } finally {
            tempZip.delete()
        }
    }

    private fun copyAsset(context: Context, assetPath: String, dest: File, onProgress: (Float) -> Unit) {
        // .zip assets are stored uncompressed in the APK, so openFd() can report the size;
        // if a build ever compresses it, progress just stays indeterminate.
        val total = try {
            context.assets.openFd(assetPath).use { it.length }
        } catch (e: IOException) {
            -1L
        }
        try {
            context.assets.open(assetPath).use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var readSoFar = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readSoFar += read
                        if (total > 0) onProgress((readSoFar.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } catch (e: IOException) {
            throw VoskModelException("Couldn't unpack the bundled model: ${e.message}")
        }
    }

    private fun downloadTo(url: String, dest: File, onProgress: (Float) -> Unit) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 30_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            val ok = connection.responseCode in 200..299
            if (!ok) {
                throw VoskModelException("Model download failed (HTTP ${connection.responseCode})")
            }
            val total = connection.contentLengthLong
            var readSoFar = 0L
            connection.inputStream.use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readSoFar += read
                        if (total > 0) onProgress((readSoFar.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } catch (e: UnknownHostException) {
            throw VoskModelException("No internet connection")
        } catch (e: SocketTimeoutException) {
            throw VoskModelException("Model download timed out")
        } catch (e: IOException) {
            throw VoskModelException("Couldn't download the model: ${e.message}")
        } finally {
            connection.disconnect()
        }
    }

    /** Extracts [zipFile] into [targetDir], rejecting any entry whose path would escape
     * [targetDir] ("zip-slip") — the archive comes from a network download, so it's treated
     * as untrusted input even though the URL itself is fixed/hardcoded in [VoskModelCatalog]. */
    private fun extractZip(zipFile: File, targetDir: File) {
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            val targetRoot = targetDir.canonicalFile
            while (true) {
                val entry = zip.nextEntry ?: break
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalFile.path.startsWith(targetRoot.path + File.separator)) {
                    throw VoskModelException("Model archive contained an unsafe path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out -> zip.copyTo(out) }
                }
                zip.closeEntry()
            }
        }
    }
}
