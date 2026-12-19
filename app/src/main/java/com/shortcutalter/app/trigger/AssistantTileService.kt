package com.shortcutalter.app.trigger

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.TileService

/** A Quick Settings tile ("Wamid listens") that opens the voice assistant from anywhere,
 * the lock screen included (it asks for an unlock only to run something that needs one). */
class AssistantTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = AssistantLauncher.intent(this, AssistantLauncher.Source.TILE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
