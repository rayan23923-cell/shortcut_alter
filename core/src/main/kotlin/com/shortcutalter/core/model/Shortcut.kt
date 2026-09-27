package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * A user-defined shortcut: an ordered list of [ActionStep]s executed top to bottom,
 * mirroring the flat, block-structured layout of iOS Shortcuts.
 */
@Serializable
data class Shortcut(
    val id: String,
    val name: String,
    val glyph: String = "⚡",
    val color: Long = 0xFF5E5CE6,
    val actions: List<ActionStep> = emptyList(),
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** A flat grouping label, same shape as iOS Shortcuts' own folders (no nesting) —
     * `null` means ungrouped. A `@Serializable` default keeps decoding old exports
     * (with no `folder` key at all) working unchanged. */
    val folder: String? = null,
    /** An optional voice-command alias, wholly unrelated to [name] if the user wants —
     * "يلا نطلع" running a shortcut actually named "Leave for work", exactly like iOS
     * Shortcuts' own custom Siri phrase. `null`/blank means "no alias — [name] is the
     * only thing that runs it", matched by [com.shortcutalter.app.trigger.QuickRunMatcher]
     * alongside (never instead of) the name itself. */
    val voicePhrase: String? = null,
    /** Extra spoken variants of the same command — the same request phrased across Iraqi
     * and other Arabic dialects (and English), e.g. "افتحلي شوفلي شغلي" / "شغّللي شاهد" /
     * "افتح لي شاهد". Filled by "Create with AI" so one shortcut answers however the user
     * happens to say it; matched exactly like [voicePhrase], alongside the name. Empty by
     * default, so older exports decode unchanged. */
    val voicePhrases: List<String> = emptyList(),
    /** Off switch that keeps a shortcut around (and editable) without letting it actually
     * run — from a tap, a voice command, or any physical/scheduled trigger. Checked once,
     * centrally, in [com.shortcutalter.core.engine.ShortcutRunner.run] rather than at every
     * individual caller, so disabling a shortcut reliably blocks it everywhere at once.
     * `true` by default so every existing saved shortcut and older export decodes as
     * enabled, unchanged. */
    val enabled: Boolean = true,
)

/**
 * One step in a shortcut. [params] hold raw user text that may contain
 * `{{variable}}` placeholders, resolved at run time.
 */
@Serializable
data class ActionStep(
    val id: String,
    val type: String,
    val params: Map<String, String> = emptyMap(),
)
