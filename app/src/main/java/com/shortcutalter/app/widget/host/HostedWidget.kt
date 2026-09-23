package com.shortcutalter.app.widget.host

import kotlinx.serialization.Serializable

/** A third-party app widget this app is hosting via [WidgetHostController] — [appWidgetId]
 * is the id Android's widget service knows it by, [packageName] is only kept to show which
 * app it came from (see [HostedWidgetStore]/`ui.widgets.WidgetsScreen`). */
@Serializable
data class HostedWidget(
    val appWidgetId: Int,
    val packageName: String,
    val label: String,
)
