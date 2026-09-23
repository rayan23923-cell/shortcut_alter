package com.shortcutalter.app

import android.app.Application
import com.shortcutalter.app.di.AppContainer

class ShortcutAlterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
