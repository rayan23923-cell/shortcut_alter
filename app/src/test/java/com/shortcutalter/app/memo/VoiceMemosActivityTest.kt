package com.shortcutalter.app.memo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Environment
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.shortcutalter.app.FakeAndroidKeyStore
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.NavigationSmokeTest
import com.shortcutalter.core.memo.MemoText
import com.shortcutalter.core.memo.VoiceMemo
import com.shortcutalter.core.memo.VoiceMemoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import kotlin.math.PI
import kotlin.math.sin

/** Opens the real screen on a recorded memo, taps a word and corrects it. WAMID_SHOTS=1 saves pictures (memo-*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = NavigationSmokeTest.App::class, qualifiers = "ar-rIQ-ldrtl-w411dp-h891dp-night-xhdpi")
class VoiceMemosActivityTest {
    companion object {
        @JvmStatic @BeforeClass fun keyStore() = FakeAndroidKeyStore.install()

        /** From TinyASR on the owner's own recording. */
        private const val HEARD = "400\t760\t0\tذكرني\tذكرني\t0.8600\tتذكرني\t0.0260\n" +
            "1040\t1520\t0\tأطفي\tأطفي\t0.6490\tأطفى\t0.1440\tاطفي\t0.0720\tأطف\t0.0440\tأطفئ\t0.0400\n" +
            "1520\t2040\t0\tالطباق\tالطباخ\t0.4460\tالطباق\t0.4290\tالطباخ،\t0.0460\tالطباق،\t0.0360\tالطباغ\t0.0120\tالطبق\t0.0040\n" +
            "2320\t2480\t0\tبعد\tبعد\t0.9930\n" +
            "2480\t2960\t0\t10\t10\t0.9770\tعشر\t0.0070\t20\t0.0060\n" +
            "2960\t3480\t0\tدقايق.\tدقايق.\t0.4000\tدقائق.\t0.3000\tدقايق،\t0.2500\n" +
            "4200\t4500\t0\tشوكت\tشوكت\t0.6910\tشو وقت\t0.1160\tشوقت\t0.1130\n" +
            "4600\t5000\t0\tأذان\tأذان\t0.7150\tآذان\t0.2090\n" +
            "5100\t5600\t0\tالمغرب؟\tالمغرب؟\t0.5200\tالمغرب،\t0.4450"
    }

    private lateinit var activity: VoiceMemosActivity
    private val app get() = RuntimeEnvironment.getApplication()
    private val dir get() = File(app.getExternalFilesDir(Environment.DIRECTORY_MUSIC), MemoStore.FOLDER).apply { mkdirs() }

    private fun word(id: Int, vararg args: Any) = activity.getString(id, *args)

    private fun picture(): Bitmap = activity.window.decorView.let { v -> Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) } }

    private fun settle() = repeat(8) {
        Thread.sleep(20) // the files are read on other threads
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60))
        picture()
    }

    private fun roots(view: View): List<RootForTest> =
        (if (view is RootForTest) listOf(view) else emptyList()) + ((view as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { roots(g.getChildAt(it)) } } ?: emptyList())

    private fun below(n: SemanticsNode): List<SemanticsNode> = if (n.layoutInfo.isPlaced) listOf(n) + n.children.flatMap(::below) else emptyList()
    private fun nodes() = roots(activity.window.decorView).flatMap { below(it.semanticsOwner.unmergedRootSemanticsNode) }
    private fun texts(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    private fun shown() = nodes().flatMap(::texts)

    private fun tap(text: String) {
        val hits = nodes().filter { n -> n.config.getOrNull(SemanticsActions.OnClick) != null && below(n).any { text in texts(it) } }
        assertTrue("nothing to tap called \"$text\" in ${shown()}", hits.isNotEmpty())
        hits.last().config[SemanticsActions.OnClick].action!!.invoke()
        settle()
    }

    /** Taps the word at [index] of the memo's text, through the link a finger would hit. */
    private fun tapWord(index: Int) {
        val text = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.first { t -> t.getLinkAnnotations(0, t.length).any { (it.item as androidx.compose.ui.text.LinkAnnotation.Clickable).tag == "$index" } }
        val link = text.getLinkAnnotations(0, text.length).map { it.item as androidx.compose.ui.text.LinkAnnotation.Clickable }.first { it.tag == "$index" }
        link.linkInteractionListener!!.onClick(link)
        settle()
    }

    private fun stop(name: String) {
        if (System.getenv("WAMID_SHOTS") == null) return
        File("build/widget-shots").apply { mkdirs() }.resolve("memo-$name.png").outputStream().use { picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `a word can be heard, corrected and put back`() {
        val memo = VoiceMemo("ar-IQ", MemoText.read(HEARD))
        File(dir, "voice_1.m4a").writeText("sound")
        File(dir, "voice_1.json").writeText(VoiceMemoCodec.encode(memo))
        // syllable-like bursts where the words are
        val pcm = ShortArray(16 * 6_000) { i ->
            val ms = i / 16
            val w = memo.words.firstOrNull { ms in it.start..it.end }
            if (w == null) 0 else (12_000 * sin(PI * (ms - w.start) / (w.end - w.start)) * sin(i * 0.11) * (0.6 + 0.4 * sin(ms * 0.07))).toInt().toShort()
        }
        File(app.cacheDir, "memos").apply { mkdirs() }.resolve("voice_1.pcm")
            .writeBytes(ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply { asShortBuffer().put(pcm) }.array())

        activity = Robolectric.buildActivity(VoiceMemosActivity::class.java).setup().get()
        settle()
        stop("list")
        tap(memo.text)
        stop("page")
        tapWord(2)
        stop("word")
        assertTrue("${shown()}", word(R.string.memo_word_place, 3, 9) in shown())

        tap("الطباخ")
        val store = MemoStore.get(activity)
        assertEquals("ذكرني أطفي الطباخ بعد 10 دقايق. شوكت أذان المغرب؟", store.find("voice_1")!!.memo!!.text)
        assertEquals("الطباق", store.find("voice_1")!!.memo!!.words[2].heard)
        assertEquals(mapOf("الطباق" to listOf("الطباخ")), store.corrections.learned())
        stop("corrected")
        assertTrue("saved", "الطباخ" in File(dir, "voice_1.json").readText())

        tap(word(R.string.common_undo))
        assertEquals(memo.text, store.find("voice_1")!!.memo!!.text)
        tap(word(R.string.memo_word_delete))
        assertEquals(8, store.find("voice_1")!!.memo!!.words.size)
        tap(word(R.string.memo_word_close))
        tap(word(R.string.common_back))
        assertTrue("${shown()}", word(R.string.memo_title) in shown())
    }
}
