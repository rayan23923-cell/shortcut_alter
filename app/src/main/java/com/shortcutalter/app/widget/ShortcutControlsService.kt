package com.shortcutalter.app.widget

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.controls.Control
import android.service.controls.ControlsProviderService
import android.service.controls.DeviceTypes
import android.service.controls.actions.ControlAction
import android.service.controls.templates.StatelessTemplate
import androidx.annotation.RequiresApi
import com.shortcutalter.app.MainActivity
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.launch
import java.util.concurrent.Flow
import java.util.function.Consumer

/**
 * Puts shortcuts in the system "Device controls" panel (the power-button menu on many
 * phones, a Quick Settings tile on others), the way Tasker does: every shortcut is offered
 * as a control, the user picks which to show, and a tap runs it in the background with the
 * same headless rules a widget tap has ([HeadlessUserInteraction]).
 */
@RequiresApi(Build.VERSION_CODES.R)
class ShortcutControlsService : ControlsProviderService() {
    private val container get() = (application as ShortcutAlterApp).container

    /** Open publishers for the controls on screen, so a run can update their status text. */
    private val live = mutableListOf<ListPublisher>()

    override fun createPublisherForAllAvailable(): Flow.Publisher<Control> =
        ListPublisher(listOf(assistant(stateful = false)) + container.repository.shortcuts.value.map { stateless(it) }, complete = true)

    override fun createPublisherFor(controlIds: MutableList<String>): Flow.Publisher<Control> {
        val controls = controlIds.map { id ->
            if (id == ASSISTANT_ID) assistant(stateful = true) else container.repository.get(id)?.let { stateful(it, null) } ?: missing(id)
        }
        return ListPublisher(controls, complete = false).also { synchronized(live) { live += it } }
    }

    override fun performControlAction(controlId: String, action: ControlAction, consumer: Consumer<Int>) {
        if (controlId == ASSISTANT_ID) {
            consumer.accept(ControlAction.RESPONSE_OK)
            com.shortcutalter.app.trigger.AssistantLauncher.open(this, com.shortcutalter.app.trigger.AssistantLauncher.Source.POWER_MENU)
            return
        }
        val shortcut = container.repository.get(controlId)
        if (shortcut == null) {
            consumer.accept(ControlAction.RESPONSE_FAIL)
            return
        }
        consumer.accept(ControlAction.RESPONSE_OK)
        publish(stateful(shortcut, getString(R.string.controls_running)))
        container.appScope.launch {
            val result = container.runner.run(shortcut, HeadlessUserInteraction(this@ShortcutControlsService), Value.Empty)
            val status = when (result) {
                is RunResult.Failure -> getString(R.string.controls_failed)
                else -> getString(R.string.controls_done)
            }
            publish(stateful(shortcut, status))
        }
    }

    private fun publish(control: Control) {
        val publishers = synchronized(live) { live.toList() }
        publishers.forEach { it.push(control) }
    }

    private fun appIntent(): PendingIntent =
        PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun stateless(shortcut: Shortcut): Control =
        Control.StatelessBuilder(shortcut.id, appIntent())
            .setTitle(shortcut.name)
            .setSubtitle(shortcut.folder ?: getString(R.string.controls_subtitle))
            .setStructure(getString(R.string.app_name))
            .setZone(shortcut.folder ?: getString(R.string.controls_zone))
            .setDeviceType(DeviceTypes.TYPE_ROUTINE)
            .setCustomIcon(QuickTiles.icon(this, shortcut))
            .build()

    private fun stateful(shortcut: Shortcut, status: String?): Control =
        Control.StatefulBuilder(shortcut.id, appIntent())
            .setTitle(shortcut.name)
            .setSubtitle(shortcut.folder ?: getString(R.string.controls_subtitle))
            .setStructure(getString(R.string.app_name))
            .setZone(shortcut.folder ?: getString(R.string.controls_zone))
            .setDeviceType(DeviceTypes.TYPE_ROUTINE)
            .setCustomIcon(QuickTiles.icon(this, shortcut))
            .setStatus(Control.STATUS_OK)
            .setStatusText(status ?: getString(R.string.controls_tap_to_run))
            .setControlTemplate(StatelessTemplate(shortcut.id))
            .build()

    /**
     * "ريان" in the power menu: on phones where holding the power button opens this menu
     * instead of the assistant (Tecno HiOS, owner 2026-12-26), one tap here calls him.
     */
    private fun assistant(stateful: Boolean): Control {
        val open = PendingIntent.getActivity(
            this, 1,
            com.shortcutalter.app.trigger.AssistantLauncher.intent(this, com.shortcutalter.app.trigger.AssistantLauncher.Source.POWER_MENU),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val name = com.shortcutalter.app.wake.WakeWordStore(this).assistantName
        val b = if (stateful) Control.StatefulBuilder(ASSISTANT_ID, open) else Control.StatelessBuilder(ASSISTANT_ID, open)
        return when (b) {
            is Control.StatefulBuilder -> b.setTitle(name).setSubtitle(getString(R.string.controls_assistant_sub))
                .setStructure(getString(R.string.app_name)).setZone(getString(R.string.controls_zone))
                .setDeviceType(DeviceTypes.TYPE_ROUTINE).setStatus(Control.STATUS_OK)
                .setStatusText(getString(R.string.controls_assistant_tap)).setControlTemplate(StatelessTemplate(ASSISTANT_ID)).build()
            is Control.StatelessBuilder -> b.setTitle(name).setSubtitle(getString(R.string.controls_assistant_sub))
                .setStructure(getString(R.string.app_name)).setZone(getString(R.string.controls_zone))
                .setDeviceType(DeviceTypes.TYPE_ROUTINE).build()
            else -> error("unreachable")
        }
    }

    /** A control whose shortcut was deleted: the system shows it as "not found". */
    private fun missing(id: String): Control =
        Control.StatefulBuilder(id, appIntent())
            .setTitle(getString(R.string.run_shortcut_gone))
            .setStatus(Control.STATUS_NOT_FOUND)
            .build()

    /** A minimal [Flow.Publisher]: emits [initial] as demand allows, then [push]ed updates;
     * completes after [initial] when [complete] is set (the "all available" list). */
    private companion object {
        const val ASSISTANT_ID = "wamid_assistant"
    }

    private inner class ListPublisher(initial: List<Control>, private val complete: Boolean) : Flow.Publisher<Control> {
        private val pending = ArrayDeque(initial)
        private var subscriber: Flow.Subscriber<in Control>? = null
        private var demand = 0L
        private var done = false

        override fun subscribe(s: Flow.Subscriber<in Control>) {
            synchronized(this) { subscriber = s }
            s.onSubscribe(object : Flow.Subscription {
                override fun request(n: Long) {
                    synchronized(this@ListPublisher) {
                        demand = if (Long.MAX_VALUE - demand < n) Long.MAX_VALUE else demand + n
                    }
                    drain()
                }

                override fun cancel() {
                    synchronized(this@ListPublisher) { done = true; subscriber = null; pending.clear() }
                    synchronized(live) { live -= this@ListPublisher }
                }
            })
        }

        fun push(control: Control) {
            synchronized(this) {
                if (done) return
                pending.removeAll { it.controlId == control.controlId }
                pending.addLast(control)
            }
            drain()
        }

        private fun drain() {
            while (true) {
                val (s, next) = synchronized(this) {
                    val s = subscriber ?: return
                    if (pending.isEmpty()) {
                        if (complete && !done) { done = true; subscriber = null; s.onComplete() }
                        return
                    }
                    if (demand <= 0) return
                    demand--
                    s to pending.removeFirst()
                }
                s.onNext(next)
            }
        }
    }
}
