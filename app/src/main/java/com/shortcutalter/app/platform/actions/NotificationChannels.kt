package com.shortcutalter.app.platform.actions

/** Shared channel ids so a headless/background notification (HeadlessUserInteraction)
 * and the "Show Notification" action post to the same channel — kept as one small
 * shared constant instead of two string literals that would have to stay in sync. */
object NotificationChannels {
    const val DEFAULT = "shortcut_alter.default"
}
