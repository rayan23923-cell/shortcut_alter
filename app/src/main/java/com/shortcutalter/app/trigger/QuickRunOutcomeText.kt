package com.shortcutalter.app.trigger

import android.content.Context
import com.shortcutalter.app.R

/** The notification/dialog text for a [QuickRunOutcome] — shared by [QuickRunReceiver]'s
 * notification post and `TypeRunActivity`'s dialog so the two stay byte-for-byte identical
 * (same intent as before this was pulled out: "the always-on Quick Run notification reads
 * the same regardless of whether this run started from typing, voice, or the notification's
 * own reply"). Null means nothing to post — [QuickRunOutcome.SmartHandled] already gave its
 * own feedback. */
fun QuickRunOutcome.notificationText(context: Context, query: String): String? = when (this) {
    is QuickRunOutcome.Ran -> context.getString(R.string.quickrun_ran, shortcut.name)
    is QuickRunOutcome.QueuedForUnlock -> context.getString(R.string.quickrun_queued, shortcut.name)
    QuickRunOutcome.SmartHandled -> null
    is QuickRunOutcome.Answered -> text
    QuickRunOutcome.NoMatch -> context.getString(R.string.quickrun_no_match, query)
    is QuickRunOutcome.Blocked -> message
}
