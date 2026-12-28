package com.shortcutalter.app.brain

import com.shortcutalter.app.nlu.IraqiIntentCommand
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.nlu.IraqiNormalizerConfig
import com.shortcutalter.core.model.Shortcut
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Runs every sentence of src/test/resources/brain/corpus.tsv through the on-device brain
 * (the real intent catalog, a typical shortcut library, no AI) and checks what it decides.
 * This is the brain's contract: add the sentence here first, then change the brain until it
 * passes, without breaking the others. See docs/VOICE_BRAIN.md.
 */
class BrainCorpusTest {
    private data class Case(val line: Int, val sentence: String, val expected: Set<String>, val note: String)

    private val matcher by lazy {
        IraqiIntentMatcher.from(
            Json { ignoreUnknownKeys = true }.decodeFromString(
                IraqiNormalizerConfig.serializer(), File("src/main/assets/iraqi_normalizer_master.json").readText(),
            ),
        )
    }

    private val corpus by lazy { File("src/test/resources/brain/corpus.tsv").readLines() }

    private val library: List<Shortcut> by lazy {
        corpus.first { it.startsWith("@library\t") }.substringAfter('\t').split('|')
            .mapIndexed { i, n -> Shortcut(id = "s$i", name = n.trim()) }
    }

    private val cases: List<Case> by lazy {
        corpus.mapIndexedNotNull { i, raw ->
            if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("@")) return@mapIndexedNotNull null
            val cols = raw.split('\t')
            require(cols.size >= 2) { "corpus.tsv:${i + 1}: needs sentence<TAB>expected" }
            Case(i + 1, cols[0].trim(), cols[1].split('|').map { it.trim() }.toSet(), cols.getOrElse(2) { "" })
        }
    }

    private val apps: List<String> by lazy {
        corpus.firstOrNull { it.startsWith("@apps\t") }?.substringAfter('\t')?.split('|')?.map { it.trim() }.orEmpty()
    }

    private fun ctx() = BrainContext(shortcuts = library, matcher = matcher, apps = apps)

    /** The decision in the corpus's own words. */
    private fun label(d: Decision): String = when (d) {
        is Decision.Run -> when (val t = d.proposal.target) {
            is Target.Intent -> "intent:${t.id}"
            is Target.Shortcut -> "shortcut:${t.name}"
            is Target.AppSearch -> "search:${t.app}"
            is Target.Smart -> "smart:${t.kind}"
            is Target.Design -> if (t.widget) "design:widget" else "design:shortcut"
        }
        is Decision.Ask -> "ask"
        Decision.Nothing -> "nothing"
        is Decision.Blocked -> "blocked"
    }

    @Test
    fun `every corpus sentence leads where it should`() {
        val c = ctx()
        val misses = cases.mapNotNull { case ->
            val trace = Brain.decideLocally(Utterance(case.sentence), c)
            val got = label(trace.decision)
            if (got in case.expected) {
                null
            } else {
                val top = trace.proposals.sortedByDescending { it.confidence }.take(3)
                    .joinToString { "${it.source}:${(it.target as? Target.Intent)?.id ?: it.target}=%.2f".format(it.confidence) }
                "corpus.tsv:${case.line} \"${case.sentence}\" want ${case.expected.joinToString("|")} got $got  [$top]"
            }
        }
        misses.forEach { println("  MISS $it") }
        assertTrue(misses.isEmpty(), "${misses.size} of ${cases.size} sentences went wrong:\n" + misses.joinToString("\n"))
    }

    @Test
    fun `corpus names only real commands and shortcuts`() {
        val ids = matcher.intents.map { it.id }.toSet()
        val names = library.map { it.name }.toSet()
        val bad = cases.flatMap { case ->
            case.expected.filter { e ->
                when {
                    e.startsWith("intent:") -> e.removePrefix("intent:") !in ids
                    e.startsWith("shortcut:") -> e.removePrefix("shortcut:") !in names
                    e.startsWith("search:") || e.startsWith("smart:") || e.startsWith("design:") -> false
                    else -> e !in setOf("ask", "nothing")
                }
            }.map { "corpus.tsv:${case.line} $it" }
        }
        assertEquals(emptyList(), bad)
    }

    @Test
    fun `every catalog command can run`() {
        // An understood command with no way to run it is the worst outcome: the user said it
        // right and nothing happens. New catalog intents need an executor (IraqiIntentActionMapper,
        // SystemIntentCommands or WamidVoiceIntents) in the same change.
        val samples = listOf("", "احمد", "https://example.com", "50", "الساعة سبعة الصبح", "خمس دقايق", "2+2", "باجر الساعة خمسة اجتماع", "اجتماع مع الفريق اليوم الساعه خمسه المسا", "صامت", "مرحبا")
        val dead = matcher.intents.map { it.id }.filter { id -> samples.none { IraqiIntentCommand.canRun(id, it) || IraqiIntentCommand.canRun(id, matcher.entityText(id, it)) } }
        assertEquals(emptyList(), dead, "catalog commands nothing can run")
    }

    @Test
    fun `the arbiter asks between close readings instead of guessing`() {
        val a = Proposal(Target.Intent("A", "a", ""), 0.80, Source.INTENT_ENGINE)
        val b = Proposal(Target.Intent("B", "b", ""), 0.78, Source.INTENT_ENGINE)
        assertTrue(Arbiter.decide(listOf(a, b)) is Decision.Ask)
        val exact = Proposal(Target.Shortcut("s", "s"), 1.05, Source.SHORTCUT_EXACT)
        assertEquals(Decision.Run(exact), Arbiter.decide(listOf(a, b, exact)))
        assertEquals(Decision.Nothing, Arbiter.decide(listOf(a.copy(confidence = 0.3))))
    }
}
