package com.shortcutalter.app.widget.glass

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

/**
 * The scanner widget's flashlight button. Turning the torch on needs no permission
 * (CameraManager.setTorchMode); the on/off state is remembered so the button shows it.
 */
class TorchToggleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val on = !isOn(context)
        if (setTorch(context, on)) {
            prefs(context).edit().putBoolean(KEY, on).apply()
        }
        GlassWidgets.refreshKind(context, GlassWidgetKind.SCANNER)
        GlassWidgets.refreshKind(context, GlassWidgetKind.TOGGLES)
        GlassWidgets.refreshKind(context, GlassWidgetKind.SWITCH)
    }

    companion object {
        private const val KEY = "torch_on"
        private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("glass_torch", Context.MODE_PRIVATE)

        fun isOn(context: Context) = prefs(context).getBoolean(KEY, false)

        fun setTorch(context: Context, on: Boolean): Boolean = runCatching {
            val manager = context.getSystemService(CameraManager::class.java)
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            manager.setTorchMode(id, on)
            true
        }.getOrDefault(false)
    }
}
