package com.shortcutalter.app.island

import kotlinx.coroutines.withContext
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.VoiceRunActivity
import com.shortcutalter.app.widget.TypeRunActivity
import com.shortcutalter.app.widget.RunShortcutActivity
import com.shortcutalter.app.ShortcutAlterApp
import android.widget.RemoteViews
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.shortcutalter.app.R
import com.shortcutalter.app.player.MediaKeyReceiver
import com.shortcutalter.app.player.NowPlaying
import com.shortcutalter.app.player.PlayerActivity
import com.shortcutalter.app.player.PlayerState
import com.shortcutalter.app.trigger.NotificationTriggerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * Feeds the island with what is live on the phone: calls, notifications, timers, music and
 * charging. It lives inside [NotificationTriggerService], which Android itself keeps bound
 * once the user grants notification access, so the island needs no foreground service (and
 * no permanent notification) of its own. Everything read stays in memory and is dropped
 * when the notification goes.
 */
object IslandController {
    private val main = Handler(Looper.getMainLooper())
    private var service: NotificationListenerService? = null
    private var scope: CoroutineScope? = null
    private var overlay: IslandOverlay? = null
    private var config = IslandConfig()

    private val notes = LinkedHashMap<String, IslandItem.Note>()
    private val timers = LinkedHashMap<String, IslandItem.Timer>()
    private val calls = LinkedHashMap<String, IslandItem.Call>()
    private var media: IslandItem.Media? = null
    private var charging: IslandItem.Charging? = null

    /** Calls whose own pop-up was put aside, and whether the phone was seen in a call since. */
    private val snoozed = HashMap<String, Boolean>()

    /** Test builds: the service that lets the island sit above the status bar, while it's on. */
    private var topLayer: IslandTopLayerService? = null

    /** True while Android has the notification service connected. */
    val connected: Boolean get() = service != null

    // ---- Lifecycle, called by NotificationTriggerService -----------------------------------

    fun start(listener: NotificationListenerService) {
        stop()
        service = listener
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { IslandStore.get(listener).config.collect(::onConfig) }
            s.launch { PlayerState.state.distinctUntilChangedBy { Triple(it.active, it.playing, it.current) }.collect { refreshMedia() } }
        }
        NowPlaying.onChange = ::refreshMedia
        ContextCompat.registerReceiver(listener, power, IntentFilter(Intent.ACTION_POWER_CONNECTED), ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(
            listener, lock,
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) },
            ContextCompat.RECEIVER_EXPORTED,
        )
        listener.registerComponentCallbacks(turns)
    }

    fun stop() {
        val s = service ?: return
        NowPlaying.onChange = null
        scope?.cancel()
        scope = null
        runCatching { s.unregisterReceiver(power) }
        runCatching { s.unregisterReceiver(lock) }
        s.unregisterComponentCallbacks(turns)
        main.removeCallbacksAndMessages(null)
        hide()
        service = null
    }

    /** The top layer was switched on or off: rebuild the window where it now belongs. */
    fun setTopLayer(service: IslandTopLayerService?) {
        if (service === topLayer) return
        topLayer = service
        overlay?.detach()
        overlay = null
        onConfig(config)
    }

    /** What the island is doing right now, for the settings page. */
    enum class Status { DISCONNECTED, NO_WINDOW, EMPTY, HIDDEN, SHOWN }

    fun status(): Status {
        val o = overlay
        return when {
            service == null -> Status.DISCONNECTED
            o == null -> Status.NO_WINDOW
            o.shown() -> Status.SHOWN
            o.empty -> Status.EMPTY
            else -> Status.HIDDEN
        }
    }

    /** Asks Android to reconnect the service, e.g. right after an app update. */
    fun ensureConnected(context: Context) {
        if (service == null && NotificationTriggerService.isEnabled(context)) {
            runCatching { NotificationListenerService.requestRebind(ComponentName(context, NotificationTriggerService::class.java)) }
        }
    }

    private fun onConfig(new: IslandConfig) {
        val old = config
        config = new
        val s = service ?: return
        if (!new.enabled) {
            hide()
            return
        }
        val existing = overlay
        if (existing == null) {
            val top = topLayer
            if (top == null && !Settings.canDrawOverlays(s)) return
            var made = IslandOverlay(top ?: s, new, actions, topLayer = top != null).also { it.attach() }
            // A phone that refuses the top layer still gets the ordinary one.
            if (!made.attached && top != null) made = IslandOverlay(s, new, actions).also { it.attach() }
            if (!made.attached) return // tried again on the next change or visit to the settings
            overlay = made
            voice?.let(made::setVoice)
            checkLock()
            loadCurrent()
        } else {
            existing.setConfig(new)
            if (old.hiddenApps != new.hiddenApps || old.callCard != new.callCard) loadCurrent() else publish()
        }
    }

    // ---- The assistant in the island -------------------------------------------------------

    private var voice: IslandVoice? = null
    private var stopVoice: (() -> Unit)? = null

    /**
     * Shows the assistant's state in the island. False when the island can't (off, hidden,
     * locked): the assistant then shows its own screen. [onStop] closes the assistant.
     */
    fun showVoice(new: IslandVoice, onStop: () -> Unit): Boolean {
        val o = overlay ?: return false
        if (voice == null && !(config.voiceInIsland && o.canTalk())) return false
        voice = new
        stopVoice = onStop
        o.setVoice(new)
        return true
    }

    fun endVoice() {
        if (voice == null) return
        voice = null
        stopVoice = null
        overlay?.setVoice(null)
    }

    /** A widget on the island's page was changed in its customizer. */
    fun refreshWidgets() { overlay?.refreshWidgets() }

    /** The overlay permission was just granted: the config didn't change, so look again. */
    fun recheck() = main.post { onConfig(config) }

    private fun hide() {
        overlay?.detach()
        overlay = null
        endVoice()
        notes.clear()
        timers.clear()
        calls.clear()
        snoozed.clear()
        media = null
        charging = null
    }

    private fun loadCurrent() {
        notes.clear()
        timers.clear()
        calls.clear()
        val s = service ?: return
        runCatching { s.activeNotifications }.getOrNull().orEmpty().sortedBy { it.postTime }.forEach { read(it, fresh = false) }
        refreshMedia()
        publish()
    }

    // ---- What is live ------------------------------------------------------------------------

    fun onPosted(sbn: StatusBarNotification) {
        main.post {
            if (overlay == null) return@post
            val before = calls.size + notes.size
            val use = read(sbn, fresh = true)
            publish()
            when (use) {
                IslandLogic.NoteUse.CALL -> onCall(sbn)
                IslandLogic.NoteUse.NOTE -> {
                    overlay?.glow(hold = false)
                    if (config.autoExpand && overlay?.open == false) peek()
                    main.postDelayed({ settleNote(sbn.key) }, FRESH_MS)
                }
                else -> if (calls.size + notes.size != before) overlay?.stopGlow()
            }
        }
    }

    fun onRemoved(sbn: StatusBarNotification, reason: Int) {
        main.post {
            // A pop-up we put aside ourselves is not the end of the call.
            if (reason == NotificationListenerService.REASON_SNOOZED && sbn.key in snoozed) return@post
            forget(sbn.key)
        }
    }

    private fun forget(key: String) {
        notes.remove(key)
        timers.remove(key)
        snoozed.remove(key)
        if (calls.remove(key) != null) overlay?.stopGlow()
        publish()
    }

    private fun settleNote(key: String) {
        val note = notes[key] ?: return
        notes[key] = note.copy(fresh = false)
        publish()
    }

    /** Opens the card for a moment, then closes it once the user isn't touching it or typing. */
    private fun peek() {
        overlay?.expand()
        main.removeCallbacks(unpeek)
        main.postDelayed(unpeek, PEEK_MS)
    }

    private val unpeek = object : Runnable {
        override fun run() {
            val o = overlay ?: return
            if (o.busy(PEEK_MS)) main.postDelayed(this, PEEK_MS) else o.collapse()
        }
    }

    private fun read(sbn: StatusBarNotification, fresh: Boolean): IslandLogic.NoteUse {
        val s = service ?: return IslandLogic.NoteUse.IGNORE
        val n = sbn.notification
        val x = n.extras
        val title = x.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = (x.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: x.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty().trim()
        val use = IslandLogic.classify(
            IslandLogic.NoteFacts(
                hiddenApp = sbn.packageName in config.hiddenApps,
                groupSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                ongoing = sbn.isOngoing,
                media = x.containsKey(Notification.EXTRA_MEDIA_SESSION) || n.category == Notification.CATEGORY_TRANSPORT,
                chronometer = x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER),
                call = n.category == Notification.CATEGORY_CALL && (sbn.isOngoing || !n.actions.isNullOrEmpty()),
                blank = title.isEmpty() && text.isEmpty(),
                silent = importance(s, sbn.key) < android.app.NotificationManager.IMPORTANCE_DEFAULT,
            ),
            callCard = config.callCard,
        )
        val app = IslandView.appLabel(s, sbn.packageName)
        val icon = IslandView.appIcon(s, sbn.packageName) ?: smallIcon(s, n)
        // An updated notification can change kind (a ringing call becomes a missed one).
        if (use != IslandLogic.NoteUse.NOTE) notes.remove(sbn.key)
        if (use != IslandLogic.NoteUse.TIMER) timers.remove(sbn.key)
        if (use != IslandLogic.NoteUse.CALL && calls.remove(sbn.key) != null) overlay?.stopGlow()
        when (use) {
            IslandLogic.NoteUse.IGNORE -> Unit
            IslandLogic.NoteUse.NOTE -> {
                notes.remove(sbn.key) // so an update moves to the front
                notes[sbn.key] = IslandItem.Note(sbn.key, app, title, text, icon, sbn.postTime, n.contentIntent, actionsOf(n), fresh)
                while (notes.size > MAX_NOTES) notes.remove(notes.keys.first())
            }
            IslandLogic.NoteUse.TIMER ->
                timers[sbn.key] = IslandItem.Timer(
                    sbn.key, app, title.ifEmpty { app }, icon, n.`when`,
                    x.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN), n.contentIntent, actionsOf(n),
                )
            IslandLogic.NoteUse.CALL -> calls[sbn.key] = callOf(sbn, title.ifEmpty { app }, app, icon)
        }
        return use
    }

    private fun importance(s: NotificationListenerService, key: String): Int {
        val ranking = NotificationListenerService.Ranking()
        val found = runCatching { s.currentRanking.getRanking(key, ranking) }.getOrDefault(false)
        return if (found) ranking.importance else android.app.NotificationManager.IMPORTANCE_DEFAULT
    }

    private fun smallIcon(context: Context, n: Notification): Bitmap? =
        runCatching { n.smallIcon?.loadDrawable(context)?.toBitmap(96, 96) }.getOrNull()

    private fun actionsOf(n: Notification): List<IslandItem.Action> =
        n.actions.orEmpty().filter { !it.title.isNullOrBlank() }.map { a ->
            IslandItem.Action(a.title.toString(), a.actionIntent, a.remoteInputs?.toList().orEmpty())
        }

    // ---- Calls ---------------------------------------------------------------------------

    private fun callOf(sbn: StatusBarNotification, name: String, app: String, icon: Bitmap?): IslandItem.Call {
        val n = sbn.notification
        val buttons = n.actions.orEmpty()
        val picked = IslandLogic.callButtons(buttons.map { it.title?.toString().orEmpty() })
        // Android 12's call style names its buttons; older call notifications only label them.
        var answer = extra(n, "android.answerIntent") ?: picked.answer?.let { buttons[it].actionIntent }
        var decline = extra(n, "android.declineIntent") ?: extra(n, "android.hangUpIntent") ?: picked.decline?.let { buttons[it].actionIntent }
        if (sbn.packageName in config.swapCallApps && answer != null && decline != null) answer = decline.also { decline = answer }
        val before = calls[sbn.key]
        val connectedNow = before?.ringing == true && answer == null
        val started = when {
            connectedNow -> System.currentTimeMillis()
            before != null -> before.startedAt
            n.`when` > 0 -> n.`when`
            else -> sbn.postTime
        }
        return IslandItem.Call(sbn.key, app, name, icon, answer, decline, n.contentIntent, started)
    }

    @Suppress("DEPRECATION")
    private fun extra(n: Notification, key: String): PendingIntent? = runCatching { n.extras.getParcelable<PendingIntent>(key) }.getOrNull()

    private fun onCall(sbn: StatusBarNotification) {
        val call = calls[sbn.key] ?: return
        if (!call.ringing) {
            overlay?.stopGlow()
            return
        }
        overlay?.glow(hold = true)
        overlay?.expand()
        if (config.hideSystemCall) {
            val first = sbn.key !in snoozed
            if (first) snoozed[sbn.key] = false
            runCatching { service?.snoozeNotification(sbn.key, SNOOZE_MS) }
            if (first) watchCall(sbn.key, System.currentTimeMillis())
        }
    }

    /** While a call's own notification is put aside nobody tells us it ended, so watch the
     * phone's audio mode, and give up if the call app doesn't post again. */
    private fun watchCall(key: String, since: Long) {
        main.postDelayed({
            val seen = snoozed[key] ?: return@postDelayed
            val s = service ?: return@postDelayed
            val busy = s.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
            val posted = runCatching { s.getActiveNotifications(arrayOf(key)).isNotEmpty() }.getOrDefault(false)
            when {
                busy -> { snoozed[key] = true; watchCall(key, System.currentTimeMillis()) }
                seen || (!posted && System.currentTimeMillis() - since > SNOOZE_MS + 3000) -> forget(key)
                else -> watchCall(key, since)
            }
        }, 1000)
    }

    // ---- Music and charging --------------------------------------------------------------

    private fun refreshMedia() {
        val s = service ?: return
        if (overlay == null) return
        val info = NowPlaying.current(s)
        val hidden = !info.own && NowPlaying.controller(s)?.packageName in config.hiddenApps
        media = if (info.title.isNullOrBlank() || hidden) {
            null
        } else {
            val content = if (info.own) {
                PendingIntent.getActivity(s, 0, Intent(s, PlayerActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            } else {
                NowPlaying.controller(s)?.sessionActivity
            }
            IslandItem.Media(info, System.currentTimeMillis(), content)
        }
        main.removeCallbacks(dropPaused)
        if (media?.info?.playing == false) main.postDelayed(dropPaused, PAUSED_MS)
        publish()
        overlay?.refreshWidgets()
    }

    /** Paused music leaves after a while instead of sitting there all day. */
    private val dropPaused = Runnable {
        if (media?.info?.playing == false) {
            media = null
            publish()
        }
    }

    private val power = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (overlay == null) return
            val percent = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            charging = IslandItem.Charging(percent.coerceIn(0, 100))
            publish()
            overlay?.glow(hold = false)
            main.postDelayed({ charging = null; publish() }, CHARGING_MS)
        }
    }

    private var locked = false

    private val lock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Android announces the unlock before KeyguardManager knows about it: believe the
            // announcement, or the island would stay hidden until the next lock.
            if (intent.action == Intent.ACTION_USER_PRESENT) setLocked(false) else checkLock()
            // The keyguard can come up a moment after the screen goes off.
            if (intent.action == Intent.ACTION_SCREEN_OFF) main.postDelayed(recheckLock, 1000)
        }
    }

    private val recheckLock = Runnable { checkLock() }

    private fun checkLock() {
        val s = service ?: return
        val on = s.getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
        setLocked(on)
        // Some phones skip the unlock announcement: look again while the lock screen is lit.
        if (locked && s.getSystemService(android.os.PowerManager::class.java).isInteractive) main.postDelayed(recheckLock, 1000)
    }

    private fun setLocked(on: Boolean) {
        main.removeCallbacks(recheckLock)
        // The lock screen covers the ordinary layer by itself; only the top layer needs this.
        locked = on && overlay?.topLayer == true
        overlay?.setLocked(locked)
        publish()
    }

    private val turns = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) { overlay?.onConfigurationChanged() }
        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
    }

    private fun publish() {
        val all = (calls.values + timers.values + notes.values.reversed() + listOfNotNull(media, charging))
            .map { if (locked) lockScreenVersion(it) else it }
        overlay?.setItems(all.sortedBy { IslandLogic.rank(it.kind) }) // stable: newest note first
    }

    /** Anyone can see the lock screen: say which app, not what it says, and offer no replies. */
    private fun lockScreenVersion(item: IslandItem): IslandItem {
        val s = service ?: return item
        return when (item) {
            is IslandItem.Note -> item.copy(title = item.app, text = s.getString(R.string.island_locked_text), actions = emptyList())
            is IslandItem.Timer -> item.copy(actions = emptyList())
            else -> item
        }
    }

    /** A sample notification from the settings page, so the island can be tried at once. */
    fun showSample(context: Context): Boolean {
        val o = overlay ?: return false
        notes[SAMPLE] = IslandItem.Note(
            SAMPLE, context.getString(R.string.app_name), context.getString(R.string.island_sample_title),
            context.getString(R.string.island_sample_text), IslandView.appIcon(context, context.packageName),
            System.currentTimeMillis(), null, emptyList(), fresh = true,
        )
        publish()
        o.glow(hold = false)
        peek()
        main.postDelayed({ forget(SAMPLE) }, FRESH_MS)
        return true
    }

    // ---- Buttons -------------------------------------------------------------------------

    private val actions = object : IslandOverlay.Actions {
        override fun open(item: IslandItem) {
            when (item) {
                is IslandItem.Note -> send(item.content)
                is IslandItem.Call -> send(item.content)
                is IslandItem.Timer -> send(item.content)
                is IslandItem.Media -> send(item.content)
                is IslandItem.Charging -> service?.let { IslandControl.open(it, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }
            }
        }

        override fun dismiss(item: IslandItem) {
            runCatching { service?.cancelNotification(item.id) }
            forget(item.id)
        }

        override fun action(item: IslandItem, action: IslandItem.Action, reply: String?) {
            if (reply == null) return send(action.intent)
            val s = service ?: return
            val results = Bundle().apply { action.replyInputs.filter { it.allowFreeFormInput }.forEach { putCharSequence(it.resultKey, reply) } }
            val fill = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            RemoteInput.addResultsToIntent(action.replyInputs.toTypedArray(), fill, results)
            runCatching { action.intent?.send(s, 0, fill) }
        }

        override fun answer(item: IslandItem.Call) = send(item.answer)

        override fun decline(item: IslandItem.Call) {
            send(item.decline)
            forget(item.id)
        }

        override fun media(key: String) {
            service?.let { runCatching { MediaKeyReceiver.intent(it, key).send() } }
        }

        override fun control(control: IslandControl): Boolean = service?.let { control.run(it) } ?: true

        override fun app(packageName: String) {
            val s = service ?: return
            s.packageManager.getLaunchIntentForPackage(packageName)?.let { IslandControl.open(s, it) }
        }

        /** Opens the dialer with the number ready: one more tap calls, so a stray touch never does. */
        override fun contact(contact: IslandContact) {
            service?.let { IslandControl.open(it, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", contact.number, null))) }
        }

        override fun talk() { service?.let { IslandControl.open(it, Intent(it, VoiceRunActivity::class.java)) } }
        override fun type() { service?.let { IslandControl.open(it, Intent(it, TypeRunActivity::class.java)) } }
        override fun stopTalking() { stopVoice?.invoke() }

        override fun shortcuts(): List<Shortcut> {
            val repository = (service?.applicationContext as? ShortcutAlterApp)?.container?.repository ?: return emptyList()
            return config.menuShortcuts.mapNotNull(repository::get)
        }

        override fun run(shortcut: Shortcut) {
            service?.let { IslandControl.open(it, Intent(it, RunShortcutActivity::class.java).putExtra(RunShortcutActivity.EXTRA_SHORTCUT_ID, shortcut.id)) }
        }

        override fun widget(widget: IslandWidget, show: (RemoteViews) -> Unit) {
            val s = service ?: return
            scope?.launch { renderWidget(s, widget)?.let(show) }
        }
    }

    /** One of Wamid's widgets, drawn as the home screen gets it. */
    suspend fun renderWidget(context: Context, widget: IslandWidget): RemoteViews? = withContext(widgetDrawing) {
        val kind = GlassWidgetKind.entries.firstOrNull { it.name == widget.kind } ?: return@withContext null
        runCatching { GlassWidgetRenderer.render(context.applicationContext, kind, widget.id, GlassWidgetStore(context).get(widget.id), embedded = true) }
            .onFailure { android.util.Log.w("WamidIsland", "widget $kind failed", it) }.getOrNull()
    }

    // One at a time: the renderer's bitmap and font caches aren't built for parallel use.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val widgetDrawing = Dispatchers.Default.limitedParallelism(1)

    private fun send(intent: PendingIntent?) {
        if (intent == null) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // Android 14+ asks the sender to say it lets the target open a screen.
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                intent.send(options.toBundle())
            } else {
                intent.send()
            }
        }
    }

    private const val SAMPLE = "wamid-sample"
    private const val MAX_NOTES = 5
    private const val FRESH_MS = 8_000L
    private const val PEEK_MS = 5_000L
    private const val CHARGING_MS = 5_000L
    private const val PAUSED_MS = 60_000L
    private const val SNOOZE_MS = 10_000L
}
