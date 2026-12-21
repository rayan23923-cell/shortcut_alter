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
    /** `ic:<name>` for a bundled icon (see the app's ShortcutIcons), or legacy emoji text. */
    val glyph: String = "ic:bolt",
    val color: Long = 0xFF6F8FAF,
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
    /** Off = it never runs by itself: no time/Wi-Fi/charger/Bluetooth/shake/notification
     * trigger, no voice command, no automation. Running it by hand still works. Defaults to
     * on so older exports decode unchanged. */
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
