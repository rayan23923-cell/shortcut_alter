package com.shortcutalter.app.lockscreen

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Shader
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.themes.IconStyle
import com.shortcutalter.app.themes.ThemeApplier
import com.shortcutalter.app.themes.ThemeArt
import com.shortcutalter.app.ui.qr.QrScannerActivity
import com.shortcutalter.app.widget.RunShortcutActivity
import com.shortcutalter.app.widget.VoiceRunActivity
import com.shortcutalter.app.widget.glass.TorchToggleReceiver
import org.json.JSONArray

/** A built-in lock-screen icon. Shortcuts from the library are added as "shortcut:<id>". */
enum class LockIconAction(@StringRes val label: Int, @DrawableRes val glyph: Int) {
    FLASHLIGHT(R.string.lock_icon_flashlight, R.drawable.glyph_flashlight),
    CAMERA(R.string.lock_icon_camera, R.drawable.glyph_camera),
    ASSISTANT(R.string.lock_icon_assistant, R.drawable.glyph_mic),
    QR(R.string.lock_icon_qr, R.drawable.glyph_qr),
    ALARM(R.string.lock_icon_alarm, R.drawable.glyph_alarm),
    CALCULATOR(R.string.lock_icon_calculator, R.drawable.glyph_calculator),
}

/** Which icons sit on the lock screen, in order (built-ins by name, shortcuts as "shortcut:<id>"). */
class LockIconsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lock_icons", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var slots: List<String>
        get() {
            val raw = prefs.getString("slots", null) ?: return DEFAULT
            return runCatching { JSONArray(raw).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(DEFAULT)
        }
        set(value) = prefs.edit().putString("slots", JSONArray(value.take(MAX)).toString()).apply()

    companion object {
        const val MAX = 6
        const val SHORTCUT_PREFIX = "shortcut:"
        val DEFAULT = listOf(LockIconAction.FLASHLIGHT.name, LockIconAction.CAMERA.name, LockIconAction.ASSISTANT.name, LockIconAction.QR.name)
    }
}

/**
 * Android doesn't let apps add their own icons to the lock screen's corners (those belong
 * to the system: camera and flashlight on most phones). What every phone does show on the
 * lock screen is notifications, so this is a quiet, always-there notification whose content
 * is one row of themed icon buttons. Flashlight, camera (the secure camera that opens
 * without unlocking) and the voice assistant work straight from the lock screen; the rest
 * ask for an unlock first, which is Android's rule for opening apps from there.
 */
object LockIconsNotification {
    // Android hides silent (low-importance) notifications from the lock screen by default,
    // so this channel is default importance with no sound or vibration. A channel keeps the
    // importance it was created with, hence a new id; the old channel is deleted.
    private const val CHANNEL_ID = "lock_icons_v2"
    private const val OLD_CHANNEL_ID = "lock_icons"
    private const val NOTIFICATION_ID = 4831
    private val ids = intArrayOf(R.id.lock_icon_0, R.id.lock_icon_1, R.id.lock_icon_2, R.id.lock_icon_3, R.id.lock_icon_4, R.id.lock_icon_5)

    fun refresh(context: Context) {
        val store = LockIconsStore(context)
        if (store.enabled) post(context, store.slots) else cancel(context)
    }

    /** The system page for this notification's channel, where "show on lock screen" lives. */
    fun channelSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
        } else {
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName))
        }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** False when notifications are blocked (the caller asks for the permission). */
    fun post(context: Context, slots: List<String>): Boolean {
        val app = context.applicationContext
        val manager = NotificationManagerCompat.from(app)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, app.getString(R.string.lock_icons_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
            }
            val nm = app.getSystemService(NotificationManager::class.java)
            nm.deleteNotificationChannel(OLD_CHANNEL_ID)
            nm.createNotificationChannel(channel)
        }
        val style = ThemeApplier.activeIconStyle(app) ?: DEFAULT_STYLE
        val views = RemoteViews(app.packageName, R.layout.notif_lock_icons)
        ids.forEach { views.setViewVisibility(it, android.view.View.GONE) }
        slots.take(ids.size).forEachIndexed { index, slot ->
            val target = resolve(app, slot) ?: return@forEachIndexed
            val id = ids[index]
            views.setViewVisibility(id, android.view.View.VISIBLE)
            views.setImageViewBitmap(id, plate(app, target.glyph, style, 120))
            views.setContentDescription(id, target.label)
            views.setOnClickPendingIntent(id, target.intent(app, index))
        }
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return runCatching { manager.notify(NOTIFICATION_ID, notification) }.isSuccess
    }

    private class Target(val label: String, @DrawableRes val glyph: Int, val intent: (Context, Int) -> PendingIntent)

    private fun resolve(context: Context, slot: String): Target? {
        if (slot.startsWith(LockIconsStore.SHORTCUT_PREFIX)) {
            val id = slot.removePrefix(LockIconsStore.SHORTCUT_PREFIX)
            val shortcut = (context as? ShortcutAlterApp)?.container?.repository?.get(id) ?: return null
            return Target(shortcut.name, R.drawable.glyph_bolt) { c, i ->
                activity(c, i, Intent(c, RunShortcutActivity::class.java).putExtra(RunShortcutActivity.EXTRA_SHORTCUT_ID, id))
            }
        }
        val action = LockIconAction.entries.firstOrNull { it.name == slot } ?: return null
        val label = context.getString(action.label)
        return when (action) {
            LockIconAction.FLASHLIGHT -> Target(label, action.glyph) { c, i ->
                PendingIntent.getBroadcast(c, 900 + i, Intent(c, TorchToggleReceiver::class.java), FLAGS)
            }
            LockIconAction.CAMERA -> Target(label, action.glyph) { c, i ->
                activity(c, i, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE))
            }
            LockIconAction.ASSISTANT -> Target(label, action.glyph) { c, i ->
                activity(c, i, Intent(c, VoiceRunActivity::class.java).putExtra(VoiceRunActivity.EXTRA_OVER_LOCK, true))
            }
            LockIconAction.QR -> Target(label, action.glyph) { c, i -> activity(c, i, Intent(c, QrScannerActivity::class.java)) }
            LockIconAction.ALARM -> Target(label, action.glyph) { c, i -> activity(c, i, Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
            LockIconAction.CALCULATOR -> Target(label, action.glyph) { c, i ->
                activity(c, i, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
            }
        }
    }

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun activity(context: Context, index: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(context, 800 + index, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)

    val DEFAULT_STYLE = IconStyle(IconStyle.CIRCLE, 0xFF3A3A44.toInt(), 0xFF1C1C22.toInt(), 0xFFFFFFFF.toInt())

    /** The glyph on the active theme's plate, the same look as the themed home icons. */
    fun plate(context: Context, @DrawableRes glyph: Int, style: IconStyle, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val size = px.toFloat()
        val path = ThemeArt.shapePath(style.shape, size)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF000000.toInt()
            shader = LinearGradient(0f, 0f, 0f, size, style.top, style.bottom, Shader.TileMode.CLAMP)
        })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = size / 48f
            color = 0x40FFFFFF
        })
        ContextCompat.getDrawable(context, glyph)?.mutate()?.let { d ->
            val inset = (size * 0.27f).toInt()
            d.setBounds(inset, inset, px - inset, px - inset)
            d.colorFilter = PorterDuffColorFilter(style.glyph, PorterDuff.Mode.SRC_IN)
            d.draw(c)
        }
        return bmp
    }
}
