package com.shortcutalter.app.brain

import android.content.Context

/** The user's choices for the back-and-forth around a request ([Conversation]). */
object ConversationSettings {
    private const val PREFS = "voice_conversation"
    private const val KEY_CONFIRM = "confirm_sensitive"
    private const val KEY_FOLLOW_UP = "follow_up"

    /** Ask "sure?" before calling or sending a message. */
    fun confirmSensitive(context: Context): Boolean = prefs(context).getBoolean(KEY_CONFIRM, true)
    fun setConfirmSensitive(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_CONFIRM, on).apply()

    /** Keep listening a few seconds after a command for "الغي", "لا قصدي ..." or a next command. */
    fun followUp(context: Context): Boolean = prefs(context).getBoolean(KEY_FOLLOW_UP, true)
    fun setFollowUp(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_FOLLOW_UP, on).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
