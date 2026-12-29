package com.shortcutalter.app.island

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import com.shortcutalter.app.player.NowPlaying

/** One live thing the island can show. [id] is stable while the thing lives. */
sealed interface IslandItem {
    val id: String
    val kind: IslandLogic.Kind

    data class Action(val title: String, val intent: PendingIntent?, val replyInputs: List<RemoteInput> = emptyList()) {
        val isReply get() = replyInputs.any { it.allowFreeFormInput }
    }

    data class Note(
        override val id: String,
        val app: String,
        val title: String,
        val text: String,
        val icon: Bitmap?,
        val postedAt: Long,
        val content: PendingIntent?,
        val actions: List<Action>,
        val fresh: Boolean,
    ) : IslandItem {
        override val kind get() = if (fresh) IslandLogic.Kind.FRESH_NOTE else IslandLogic.Kind.NOTE
    }

    data class Call(
        override val id: String,
        val app: String,
        val name: String,
        val icon: Bitmap?,
        val answer: PendingIntent?,
        val decline: PendingIntent?,
        val content: PendingIntent?,
        val startedAt: Long,
    ) : IslandItem {
        /** Only a call that can still be answered is ringing. */
        val ringing get() = answer != null
        override val kind get() = IslandLogic.Kind.CALL
    }

    data class Timer(
        override val id: String,
        val app: String,
        val title: String,
        val icon: Bitmap?,
        val base: Long,
        val countDown: Boolean,
        val content: PendingIntent?,
        val actions: List<Action>,
    ) : IslandItem {
        override val kind get() = IslandLogic.Kind.TIMER
        fun value(now: Long): Long = if (countDown) base - now else now - base
    }

    data class Media(val info: NowPlaying.Info, val readAt: Long, val content: PendingIntent?) : IslandItem {
        override val id get() = "media"
        override val kind get() = IslandLogic.Kind.MEDIA
        fun position(now: Long): Long =
            (info.positionMs + if (info.playing) now - readAt else 0).coerceIn(0, info.durationMs.coerceAtLeast(0))
    }

    data class Charging(val percent: Int) : IslandItem {
        override val id get() = "charging"
        override val kind get() = IslandLogic.Kind.CHARGING
    }
}
