package com.shortcutalter.app.trigger

/**
 * Which "bring your own API key" backend the AI features (shortcut generation, dialect
 * fallback, image description — see [AiSettingsStore]) send requests to.
 *
 * [ANTHROPIC] was the only option through Phase 3/4/8 of docs/SMART_AI_PLAN.md. [GEMINI] is
 * a free-tier alternative (Google AI Studio issues a Gemini API key with no payment method
 * required, unlike Anthropic's) added per user request — same "bring your own key" shape,
 * just a different provider and a different, free, way to get that key.
 */
enum class AiProvider(val id: String) {
    ANTHROPIC("anthropic"),
    GEMINI("gemini"),
}
