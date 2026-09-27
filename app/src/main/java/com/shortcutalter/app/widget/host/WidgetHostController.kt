package com.shortcutalter.app.widget.host

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context

/**
 * Wraps `AppWidgetHost`/`AppWidgetManager` — the mechanism ANY app can use to embed
 * another app's home-screen widget in its own UI, unlike `LauncherApps.getShortcuts()`
 * (restricted to the default launcher/`ROLE_HOME`). Binding a widget here costs one
 * user confirmation dialog per widget (the same `ACTION_APPWIDGET_BIND` prompt the home
 * screen itself shows) instead of a special permission — see [MainActivity]'s
 * `bindWidgetRequester`/`configureWidgetRequester`, which supply the two callbacks this
 * class needs an Activity for.
 *
 * [host] must have [AppWidgetHost.startListening]/[AppWidgetHost.stopListening] driven
 * by an Activity's `onStart`/`onStop` (see MainActivity) — Android's own requirement for
 * any widget host, not specific to this being a non-launcher app.
 */
class WidgetHostController(
    context: Context,
    private val bindIfNeeded: suspend (appWidgetId: Int, provider: ComponentName) -> Boolean,
    private val configureIfNeeded: suspend (appWidgetId: Int) -> Boolean,
) {
    private val appContext = context.applicationContext
    private val appWidgetManager = AppWidgetManager.getInstance(appContext)
    val host = AppWidgetHost(appContext, HOST_ID)

    fun installedProviders(): List<AppWidgetProviderInfo> = appWidgetManager.installedProviders

    fun providerInfo(appWidgetId: Int): AppWidgetProviderInfo? = appWidgetManager.getAppWidgetInfo(appWidgetId)

    /**
     * Allocates an id, binds it (asking the user via [bindIfNeeded] only if the direct,
     * no-prompt bind isn't already allowed), then runs the provider's own configure
     * Activity via [configureIfNeeded] if it declares one — tearing the id back down on
     * any failure or user cancel so it's never leaked. Returns null on failure/cancel.
     */
    suspend fun addWidget(provider: AppWidgetProviderInfo): Int? {
        val appWidgetId = host.allocateAppWidgetId()
        val directlyBound = appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider.provider)
        val bound = directlyBound || bindIfNeeded(appWidgetId, provider.provider)
        if (!bound) {
            host.deleteAppWidgetId(appWidgetId)
            return null
        }
        if (provider.configure != null && !configureIfNeeded(appWidgetId)) {
            host.deleteAppWidgetId(appWidgetId)
            return null
        }
        return appWidgetId
    }

    fun removeWidget(appWidgetId: Int) = host.deleteAppWidgetId(appWidgetId)

    private companion object {
        // Arbitrary but stable/unique-within-this-app id, per AppWidgetHost's contract.
        const val HOST_ID = 1_047_463
    }
}
