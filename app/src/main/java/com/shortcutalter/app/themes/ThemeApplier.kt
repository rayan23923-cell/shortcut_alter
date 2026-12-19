package com.shortcutalter.app.themes

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.ui.theme.AppFonts
import com.shortcutalter.app.widget.glass.GlassPalette
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.app.widget.glass.GlassWidgets
import org.json.JSONArray
import org.json.JSONObject

/** Which parts of a theme to apply (the apply sheet's switches). */
data class ThemeParts(
    val wallpaper: Boolean = true,
    val lockScreen: Boolean = true,
    val app: Boolean = true,
    val widgets: Boolean = true,
    val icons: Boolean = true,
    val fontScale: Boolean = false,
)

/**
 * Applies a [WamidTheme]. Before changing anything it snapshots what it will change (app
 * theme and font, icon style, system text size, each glass widget's finish and font) so
 * [undo] can put it back. The previous wallpaper can't be read back on modern Android, so
 * undo offers the device's default wallpaper instead ([resetWallpaper]).
 */
object ThemeApplier {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("wamid_themes", Context.MODE_PRIVATE)

    fun activeKey(context: Context): String? = prefs(context).getString("active", null)

    /** The icon style the app/search widgets draw with, or null for original icons. */
    fun activeIconStyle(context: Context): IconStyle? =
        WamidThemes.byKey(prefs(context).getString("icons", null))?.icon

    fun canWriteSystemSettings(context: Context) = Settings.System.canWrite(context)

    fun writeSettingsIntent(context: Context) =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun systemFontScale(context: Context): Float =
        Settings.System.getFloat(context.contentResolver, Settings.System.FONT_SCALE, 1f)

    /** False when the "modify system settings" access is missing or the device refuses. */
    fun setSystemFontScale(context: Context, scale: Float): Boolean {
        if (!canWriteSystemSettings(context)) return false
        return runCatching { Settings.System.putFloat(context.contentResolver, Settings.System.FONT_SCALE, scale.coerceIn(0.8f, 1.5f)) }.getOrDefault(false)
    }

    /** Blocking (wallpaper encoding): call off the main thread. Returns the parts that failed. */
    fun apply(context: Context, theme: WamidTheme, parts: ThemeParts): List<String> {
        val app = context.applicationContext
        val failed = mutableListOf<String>()
        snapshot(app)
        if (parts.wallpaper || parts.lockScreen) {
            val ok = runCatching {
                val (w, h) = screenSize(app)
                val bmp = ThemeArt.wallpaper(theme, w, h)
                var which = 0
                if (parts.wallpaper) which = which or WallpaperManager.FLAG_SYSTEM
                if (parts.lockScreen) which = which or WallpaperManager.FLAG_LOCK
                WallpaperManager.getInstance(app).setBitmap(bmp, null, true, which)
            }.isSuccess
            if (!ok) failed += "wallpaper"
        }
        if (parts.app) {
            (app as? ShortcutAlterApp)?.container?.themeStore?.setMode(theme.appMode)
            AppFonts.set(app, theme.appFont)
        }
        if (parts.icons) prefs(app).edit().putString("icons", theme.key).apply()
        if (parts.widgets) restyleWidgets(app, theme)
        if (parts.fontScale && !setSystemFontScale(app, theme.fontScale)) failed += "fontScale"
        prefs(app).edit().putString("active", theme.key).apply()
        GlassWidgets.refreshAll(app)
        ThemedIconWidget.refreshAll(app)
        com.shortcutalter.app.lockscreen.LockIconsNotification.refresh(app)
        return failed
    }

    private fun restyleWidgets(context: Context, theme: WamidTheme) {
        val finish = GlassPalette.finishes.firstOrNull { it.key == theme.widgetFinish } ?: return
        val store = GlassWidgetStore(context)
        val manager = AppWidgetManager.getInstance(context)
        GlassWidgetKind.entries.forEach { kind ->
            manager.getAppWidgetIds(ComponentName(context, GlassWidgets.providerClass(kind))).forEach { id ->
                val config = store.get(id)
                store.save(id, config.copy(style = finish.style, fontKey = theme.widgetFont))
            }
        }
    }

    private fun snapshot(context: Context) {
        val p = prefs(context)
        val container = (context as? ShortcutAlterApp)?.container
        val json = JSONObject()
        json.put("mode", container?.themeStore?.mode?.value?.name ?: AppThemeMode.AUTO.name)
        json.put("font", AppFonts.currentKey)
        json.put("icons", p.getString("icons", "") ?: "")
        json.put("active", p.getString("active", "") ?: "")
        json.put("scale", systemFontScale(context).toDouble())
        val widgets = JSONArray()
        val store = GlassWidgetStore(context)
        val manager = AppWidgetManager.getInstance(context)
        GlassWidgetKind.entries.forEach { kind ->
            manager.getAppWidgetIds(ComponentName(context, GlassWidgets.providerClass(kind))).forEach { id ->
                val s = store.get(id)
                widgets.put(JSONObject().apply {
                    put("id", id); put("tint", s.style.tint); put("opacity", s.style.opacity)
                    put("light", s.style.lightText); put("accent", s.style.accent); put("font", s.fontKey)
                })
            }
        }
        json.put("widgets", widgets)
        p.edit().putString("undo", json.toString()).apply()
    }

    fun canUndo(context: Context) = prefs(context).contains("undo")

    fun undo(context: Context) {
        val app = context.applicationContext
        val p = prefs(app)
        val json = p.getString("undo", null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return
        runCatching { AppThemeMode.valueOf(json.getString("mode")) }.getOrNull()?.let {
            (app as? ShortcutAlterApp)?.container?.themeStore?.setMode(it)
        }
        AppFonts.set(app, json.optString("font", AppFonts.DEFAULT))
        p.edit().putString("icons", json.optString("icons")).putString("active", json.optString("active")).remove("undo").apply()
        val scale = json.optDouble("scale", 1.0).toFloat()
        if (scale != systemFontScale(app)) setSystemFontScale(app, scale)
        val store = GlassWidgetStore(app)
        val widgets = json.optJSONArray("widgets") ?: JSONArray()
        for (i in 0 until widgets.length()) {
            val w = widgets.getJSONObject(i)
            val id = w.getInt("id")
            val c = store.get(id)
            store.save(id, c.copy(
                style = c.style.copy(tint = w.getInt("tint"), opacity = w.getInt("opacity"), lightText = w.getBoolean("light"), accent = w.getInt("accent")),
                fontKey = w.optString("font", ""),
            ))
        }
        GlassWidgets.refreshAll(app)
        ThemedIconWidget.refreshAll(app)
        com.shortcutalter.app.lockscreen.LockIconsNotification.refresh(app)
    }

    /** Back to the device's own default wallpaper (home and lock). */
    fun resetWallpaper(context: Context): Boolean = runCatching {
        WallpaperManager.getInstance(context).clear(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
    }.isSuccess

    /** Asks the launcher to place a home-screen icon for [pkg] drawn in [style]. */
    fun pinThemedIcon(context: Context, pkg: String, style: IconStyle): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val pm = context.packageManager
        val launch = pm.getLaunchIntentForPackage(pkg) ?: return false
        val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        val bmp = ThemeArt.themedIcon(context, pkg, style, 192) ?: return false
        val info = ShortcutInfoCompat.Builder(context, "themed_$pkg")
            .setShortLabel(label)
            .setIcon(IconCompat.createWithBitmap(bmp))
            .setIntent(launch.setAction(Intent.ACTION_MAIN))
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    @Suppress("DEPRECATION")
    private fun screenSize(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            m.widthPixels to m.heightPixels
        }
    }
}
