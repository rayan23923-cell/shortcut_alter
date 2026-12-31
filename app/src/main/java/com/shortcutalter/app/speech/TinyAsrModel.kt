package com.shortcutalter.app.speech

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Telegram's TinyASR models (Apache-2.0): Wamid's own speech recogniser, on the phone, with
 * no internet. One model ("pack") covers one language or a family (Arabic with its dialects,
 * Iraqi among them). Each is downloaded once, on the user's tap ([download], [downloadAll]),
 * or Arabic by itself on Wi-Fi at first start ([autoDownload]).
 *
 * The user listens in one language at a time ([language], default Iraqi Arabic); any number of
 * packs can sit on the phone. Addresses are pinned to one commit each and the unpacked files
 * are checked against their SHA-256, so a changed or damaged file is never loaded.
 */
object TinyAsrModel {
    sealed interface State {
        data object Unsupported : State
        data object Missing : State
        data class Downloading(val percent: Int) : State
        data object Failed : State
        data object Ready : State
    }

    /** One model file and the language codes it recognises (the model's own codes). */
    class Pack(val file: String, val sha256: String, val gzipBytes: Long, val languages: List<String>) {
        val id: String get() = file.removeSuffix(".tzf")
        val megabytes: Int get() = ((gzipBytes + 999_999) / 1_000_000).toInt()
    }

    /** Silero VAD: shared by every pack, downloaded with the first one. */
    private val vad = Pack("silero_vad.onnx", "f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31", 1_936_861, emptyList())

    /** Every pack of TinyASR at the pinned commit, Arabic first. Generated from the models themselves. */
    val packs: List<Pack> = listOf(
        Pack("am.tzf", "a055c0c0e7b50a5ee20f1a7185f8da096138e3f6f863abac93cb2eae8f4b59e6", 36_730_123, listOf("am")),
        Pack("ar.tzf", "9d7104277ee5cb5e6e2b66ad135ea1eea841ea43b1eb4108227e1ad47bcfaf41", 31_288_207, listOf("ar", "ar-EG", "ar-Levantine", "ar-Gulf", "ar-IQ", "ar-MA", "ar-DZ", "ar-TN", "ar-LY", "ar-SD", "ar-YE", "ar-MR")),
        Pack("be.tzf", "9a7deed4e0a6d5e9a6c700b4f50a450fccd0866c13aebea8cd6600aca3491e40", 36_771_925, listOf("be")),
        Pack("bg-sr-hr-bs-sl-mk.tzf", "e368b3d48c6cf6d33f7b601eda3eed32c29240ac84ee03950daedcc41e4f9eb3", 36_792_926, listOf("bg", "sr", "sr_latn", "hr", "bs", "sl", "mk")),
        Pack("bn.tzf", "4ffebaba81f6b29ea4a17e36c7027469b582ef53bd813c640176db3418bb8d04", 35_834_382, listOf("bn")),
        Pack("el.tzf", "1812d4438bf59356ffc03658f2a6889b59a7dec00269f3735a0c7465e55c5c6a", 35_845_004, listOf("el")),
        Pack("en-es-it-pt.tzf", "93d31b5893148bc52012611ad0075fd84d1b51eee5b32bac8fca39fa1c8afdf3", 32_201_841, listOf("en", "es", "it", "pt")),
        Pack("en-fa.tzf", "35464d05b0f542c898a1194fb7d5abcb99f2743760abcf4dc48934e08a0583c8", 30_111_631, listOf("en", "fa")),
        Pack("en-km.tzf", "5ab914b9d8e694ebfbb97483e732b0988ba2921baf4d36ce65f75182ca8d92d1", 30_127_841, listOf("en", "km")),
        Pack("en-ru-uk.tzf", "78ab8bfdf294829dcc804ec9403283bb9ce4e69483ea59812c49ea5934b7ee69", 33_400_935, listOf("en", "ru", "uk")),
        Pack("fa.tzf", "a80a02ad9ebf8d07b44ab748f7117a76406dab060b4db24d919095e4aab18d8e", 35_815_700, listOf("fa")),
        Pack("fr-de.tzf", "18d414e8063fc51930fde88790432d1072043f8a23962c494371471d3cdbb4dc", 32_274_593, listOf("fr", "de")),
        Pack("gu-bn-pa-si-or-as.tzf", "51e11a0bd0b8f4d5ca1f5fd30211fb9f5f06e9de6a19a7a14af079e7c96bbab1", 38_290_793, listOf("gu", "bn", "pa", "si", "or", "as")),
        Pack("he.tzf", "5e31c234cc34fa53237b0064ddf077f2d82379948b7897390817b63c9e6e02bf", 37_799_563, listOf("he")),
        Pack("hi-mr-ur.tzf", "8b936c34c4aa1857425c016e5e304db87419129d3509835fd539ade5ddd4a133", 31_845_599, listOf("hi", "hi-Deva", "mr", "mr-Deva", "ur")),
        Pack("hu-fi-et.tzf", "0195c174615b8ebf537631b4d7e701afccb4267fbca371d0db6b58ab89790566", 37_774_766, listOf("hu", "fi", "et")),
        Pack("id-ms.tzf", "6cf71c6dff66da4e56b82cba4aa1b2042674cd3da3ba599e84e9fdf9b3533b3b", 31_307_751, listOf("id", "ms")),
        Pack("ja.tzf", "a26b9d0a81371d26fd8bb53feff6488051496d9843da86a74f5838dc560b6da8", 38_764_152, listOf("ja", "ja-Hira", "ja-Kana")),
        Pack("ka-hy.tzf", "597b4283e5d0656afa6442e6e01d080370b4706e089fc518c429cc75a971d2df", 36_813_389, listOf("ka", "hy")),
        Pack("kk-ky.tzf", "10a4794ec58ad81a25be9e41e15c06f7a0e8fb567091730cdf69309a50a094fd", 37_766_871, listOf("kk", "ky")),
        Pack("ko.tzf", "e35c44fd5da9f41daed7a7a2f18ef5cf3c00946a828de698258a28dce367dc4b", 37_771_646, listOf("ko")),
        Pack("ku.tzf", "0c0a05fb7876b20ebe3abbe58ccddf56f2294561bd75ee175e4a8939f26d20ca", 36_787_172, listOf("ku-Kurmanji", "ku-Sorani")),
        Pack("lt-lv.tzf", "6b9cd898258b9e7eef85879e0b41a2af56e91ca6975aa5a570ef3e5f3b388148", 36_807_639, listOf("lt", "lv")),
        Pack("mn.tzf", "499b413f1e53cedb90c535c62ed024622130e67bfe0762fcf4b8a075b583d32d", 36_715_471, listOf("mn")),
        Pack("my.tzf", "98a6517d220300f8fe9ff2a40b54097a0157149f2efbdf3bc453377b4c65ea09", 35_838_550, listOf("my")),
        Pack("nl-sv-no-da-is-af.tzf", "e1e95c3cee91f2c3f812ef772588260b91312858924b791976af831baa1604be", 38_278_216, listOf("nl", "sv", "no-Bokmål", "no-Nynorsk", "da", "is", "af")),
        Pack("pl-cs-sk.tzf", "85fe86f3c4dd21c290d8e564def1b3c0b45c92590a39f17baf3205d16189ca84", 31_813_790, listOf("pl", "cs", "sk")),
        Pack("ro-sq.tzf", "4e87e1938a0ec5c6e709c9e8188cb206e70c85abaa02097ce4ea2d7e6da335bf", 36_809_390, listOf("ro", "sq")),
        Pack("ta-te-kn-ml.tzf", "f00f25e36f8c93b2fa5dc013551082da6084efc23154eab9f60aaf35500659e4", 38_749_394, listOf("ta", "te", "kn", "ml")),
        Pack("tg.tzf", "1b08f1e609a6d5f92e7f1e38ef9177318736edba49846278df07078a0ae0fd21", 36_742_404, listOf("tg")),
        Pack("th-lo.tzf", "2d80ed75a6ac3e7e7bf7a584f8ec3c879e82f100e5d0a5559147623e1764a42e", 36_804_890, listOf("th", "lo")),
        Pack("tk.tzf", "949368e54cf9627e7efb169359b4efbc371a05f72db30a0065d5cb939d579fac", 36_778_359, listOf("tk")),
        Pack("tr-az.tzf", "7026d94521e77c9a85daa14a24a5b255cb27fce9455de2bb4d1c92a3ff2cd3e6", 31_313_514, listOf("tr", "az")),
        Pack("tt-ba.tzf", "ec7282b816c9a8f2086b3ca97ee88a585f14b576c27fed3679b79039700b326c", 37_754_690, listOf("tt", "ba")),
        Pack("uz.tzf", "1d792a998e99f902e9fb5222efcbf9c0672bcd933f7b547f796dc5e29586058a", 34_192_850, listOf("en", "uz-Latn", "uz-Latin-Russian", "uz-Cyrl")),
        Pack("vi.tzf", "6c4f2ad58ad6444bae8c636c98d0ed6ef8305f266bac5769d948dcb366ade31f", 36_794_081, listOf("vi")),
        Pack("yue.tzf", "a1976fee77ded43003a17bfd6c77645b264c79b3d09543e2bb07d26fa648132c", 39_728_127, listOf("yue")),
        Pack("zh.tzf", "77e634e6b16298862169df056b9f279dc9d4fd13f982eccc4f690c86a35e1bdd", 37_248_441, listOf("zh-Hans", "zh-Hant")),
    ).sortedBy { if (it.id == "ar") "" else it.id }

    const val DEFAULT_LANGUAGE = "ar-IQ"

    private val mirrors = listOf(
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/444b8ff30da9237f4b0e9532bf483d158dde40cb/models/",
        "https://raw.githubusercontent.com/dkaraush/tinyasr/c2e03f26442ab2e4b9e14c3919a85eede2f86d84/models/",
    )

    private const val PREFS = "tinyasr"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_AUTO_TRIED = "auto_tried"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val states = MutableStateFlow<Map<String, State>>(emptyMap())
    private val queue = ArrayDeque<Pack>()
    private var job: Job? = null
    @Volatile private var loaded = false

    /** Each pack's state by [Pack.id]. */
    fun states(context: Context): StateFlow<Map<String, State>> {
        ensureLoaded(context)
        return states
    }

    fun packFor(language: String): Pack? =
        packs.firstOrNull { p -> p.languages.any { it.equals(language, true) } }
            ?: packs.firstOrNull { p -> p.languages.any { it.substringBefore('-').substringBefore('_').equals(language.substringBefore('-').substringBefore('_'), true) } }

    /** The language the user listens in: one of the model's own codes. */
    fun language(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, null) ?: DEFAULT_LANGUAGE

    fun setLanguage(context: Context, code: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANGUAGE, code).apply()
        TinyAsrEngine.unload()
    }

    /**
     * The model's code for [tag] (a screen's own language, e.g. "en-US" for dictation), when a
     * downloaded pack has it; null [tag] is the user's chosen language.
     */
    fun codeFor(context: Context, tag: String?): String? {
        val wanted = tag ?: language(context)
        // English is in four packs: whichever of them is on the phone.
        val base = wanted.substringBefore('-').substringBefore('_')
        val pack = packs.filter { stateOf(context, it) == State.Ready }.let { ready ->
            ready.firstOrNull { p -> p.languages.any { it.equals(wanted, true) } }
                ?: ready.firstOrNull { p -> p.languages.any { it.substringBefore('-').substringBefore('_').equals(base, true) } }
        } ?: return null
        return pack.languages.firstOrNull { it.equals(wanted, true) }
            ?: pack.languages.firstOrNull { it.equals(language(context), true) }
            ?: pack.languages.first { it.substringBefore('-').substringBefore('_').equals(wanted.substringBefore('-').substringBefore('_'), true) }
    }

    /** Whether the user's chosen language can be heard now. */
    fun isReady(context: Context): Boolean = codeFor(context, null) != null

    fun anyReady(context: Context): Boolean = states(context).value.values.any { it == State.Ready }

    fun stateOf(context: Context, pack: Pack): State = states(context).value[pack.id] ?: State.Missing

    /** The downloaded pack that has [code] (one of [codeFor]'s answers). */
    internal fun fileFor(context: Context, code: String): File {
        val pack = packs.firstOrNull { p -> stateOf(context, p) == State.Ready && p.languages.any { it.equals(code, true) } } ?: packFor(code)!!
        return File(dir(context), pack.file)
    }
    internal fun vadFile(context: Context) = File(dir(context), vad.file)

    /** Not in the phone's backup: it can always be downloaded again. */
    private fun dir(context: Context) = File(context.applicationContext.noBackupFilesDir, "tinyasr")

    @Synchronized
    private fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val d = dir(context)
        val vadThere = File(d, vad.file).isFile
        states.value = packs.associate { p ->
            p.id to when {
                !TinyAsrNative.available -> State.Unsupported
                vadThere && File(d, p.file).isFile -> State.Ready
                else -> State.Missing
            }
        }
    }

    private fun set(pack: Pack, state: State) {
        states.value = states.value + (pack.id to state)
    }

    /** Queues [pack] for download (one at a time, in the order asked). */
    @Synchronized
    fun download(context: Context, pack: Pack) {
        ensureLoaded(context)
        if (!TinyAsrNative.available || stateOf(context, pack) == State.Ready || pack in queue) return
        if (states.value[pack.id] is State.Downloading) return
        queue.addLast(pack)
        set(pack, State.Downloading(0))
        if (job?.isActive != true) job = scope.launch { drain(context.applicationContext) }
    }

    /** Every pack not on the phone yet. */
    fun downloadAll(context: Context) = packs.forEach { download(context, it) }

    /** MB still to download for "all". */
    fun missingMegabytes(context: Context): Int = packs.filter { stateOf(context, it) != State.Ready }.sumOf { it.megabytes }

    /**
     * First start on Wi-Fi with nothing downloaded: fetch the pack of the user's language, so
     * the assistant hears without internet from then on. Once only: a delete is respected.
     */
    fun autoDownload(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_AUTO_TRIED, false) || !TinyAsrNative.available || anyReady(context) || !onWifi(context)) return
        prefs.edit().putBoolean(KEY_AUTO_TRIED, true).apply()
        packFor(language(context))?.let { download(context, it) }
    }

    private fun onWifi(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private suspend fun drain(context: Context) {
        while (true) {
            val pack = synchronized(this) { queue.removeFirstOrNull() } ?: return
            set(pack, runCatching {
                val d = dir(context)
                d.mkdirs()
                val vadFile = File(d, vad.file)
                val total = pack.gzipBytes + if (vadFile.isFile) 0 else vad.gzipBytes
                var before = 0L
                for (p in listOf(vad, pack)) {
                    val target = File(d, p.file)
                    if (target.isFile) continue
                    fetch(p, target) { done -> set(pack, State.Downloading(((before + done) * 100 / total).toInt().coerceIn(0, 99))) }
                    before += p.gzipBytes
                }
                State.Ready
            }.getOrElse { if (it is CancellationException) throw it else State.Failed })
        }
    }

    @Synchronized
    fun delete(context: Context, pack: Pack) {
        ensureLoaded(context)
        if (queue.remove(pack)) set(pack, State.Missing)
        if (states.value[pack.id] is State.Downloading) return
        TinyAsrEngine.unload()
        File(dir(context), pack.file).delete()
        set(pack, if (TinyAsrNative.available) State.Missing else State.Unsupported)
    }

    /** "Arabic (Iraqi)" in the phone's language; Arabic dialects by their Arabic names. */
    fun displayName(code: String, locale: Locale = Locale.getDefault()): String {
        val arabicUi = locale.language == "ar"
        dialects[code]?.let { (ar, en) -> return if (arabicUi) ar else en }
        val parts = code.split('-', '_')
        val base = Locale(parts[0]).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
        val rest = parts.drop(1).joinToString(" ")
        return if (rest.isEmpty()) base else "$base ($rest)"
    }

    private val dialects = mapOf(
        "ar" to ("العربية الفصحى" to "Arabic (standard)"),
        "ar-IQ" to ("العراقية" to "Arabic (Iraqi)"),
        "ar-EG" to ("المصرية" to "Arabic (Egyptian)"),
        "ar-Levantine" to ("الشامية" to "Arabic (Levantine)"),
        "ar-Gulf" to ("الخليجية" to "Arabic (Gulf)"),
        "ar-MA" to ("المغربية" to "Arabic (Moroccan)"),
        "ar-DZ" to ("الجزائرية" to "Arabic (Algerian)"),
        "ar-TN" to ("التونسية" to "Arabic (Tunisian)"),
        "ar-LY" to ("الليبية" to "Arabic (Libyan)"),
        "ar-SD" to ("السودانية" to "Arabic (Sudanese)"),
        "ar-YE" to ("اليمنية" to "Arabic (Yemeni)"),
        "ar-MR" to ("الموريتانية" to "Arabic (Mauritanian)"),
    )

    private suspend fun fetch(part: Pack, target: File, onBytes: (Long) -> Unit) {
        val temp = File(target.path + ".part")
        var problem: Exception? = null
        for (base in mirrors) {
            try {
                val c = URL(base + part.file + ".gz").openConnection() as HttpURLConnection
                c.connectTimeout = TIMEOUT_MS
                c.readTimeout = TIMEOUT_MS
                // The body is itself a .gz: ask for it as it is, not compressed again (and undone) on the way.
                c.setRequestProperty("Accept-Encoding", "identity")
                try {
                    if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
                    val coroutine = currentCoroutineContext()
                    unpack(c.inputStream, temp, part.sha256) { coroutine.ensureActive(); onBytes(it) }
                } finally {
                    c.disconnect()
                }
                if (!temp.renameTo(target)) throw IOException("can't save ${target.name}")
                return
            } catch (e: IOException) {
                problem = e
                temp.delete()
            }
        }
        throw problem ?: IOException("no mirror")
    }

    /** Unpacks [gz] into [out] and checks it. [onBytes]: how much of the download has been read. */
    internal fun unpack(gz: InputStream, out: File, sha256: String, onBytes: (Long) -> Unit = {}) {
        val counted = object : FilterInputStream(gz) {
            var count = 0L
            override fun read(): Int = super.read().also { if (it >= 0) count++ }
            override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) count += it }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        GZIPInputStream(counted, BUFFER).use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(BUFFER)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                    output.write(buf, 0, n)
                    onBytes(counted.count)
                }
            }
        }
        val got = digest.digest().joinToString("") { "%02x".format(it) }
        if (got != sha256) {
            out.delete()
            throw IOException("checksum mismatch")
        }
    }

    private const val TIMEOUT_MS = 20_000
    private const val BUFFER = 64 * 1024
}
