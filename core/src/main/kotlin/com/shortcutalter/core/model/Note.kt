package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * A plain text note saved from a shortcut (`notes.add`). Android has no single built-in
 * "Notes" app/API the way iOS has Notes — this is a minimal in-app store instead of
 * integrating with one specific third-party notes app (see docs/SMART_AI_PLAN.md's Phase 1).
 */
@Serializable
data class Note(val id: String, val text: String, val createdAt: Long)
