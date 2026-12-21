package com.shortcutalter.app.trigger

import android.content.Context
import com.shortcutalter.app.brain.Actuator
import com.shortcutalter.app.brain.Brain
import com.shortcutalter.app.brain.Utterance

/**
 * The one entry point for running a typed or spoken command without a screen to ask on:
 * [QuickRunReceiver] (a notification reply) and fallbacks in `VoiceRunActivity`. The
 * [Brain] decides what the words mean (shortcuts, smart commands, the Iraqi intent catalog,
 * the AI model when unsure) and the [Actuator] runs it, queuing anything for unlock while
 * the phone is locked. A close call ([com.shortcutalter.app.brain.Decision.Ask]) has nobody
 * to ask here, so it ends as [QuickRunOutcome.NoMatch]. See docs/VOICE_BRAIN.md.
 */
object QuickRunExecutor {
    /** Decides with [Brain] and acts with [Actuator]; see docs/VOICE_BRAIN.md. */
    suspend fun execute(context: Context, query: String): QuickRunOutcome {
        val trace = Brain.think(context, Utterance(query))
        return Actuator.run(context, query, trace.decision)
    }
}
