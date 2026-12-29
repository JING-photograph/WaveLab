package com.freqgen.app

import android.app.Application
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

class FreqGenApplication : Application() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val iconConfigObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            IconModeManager.sync(applicationContext)
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppSettings(this).restoreInto(AudioEngine.get())
        try {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor("key_ux_icon_config"),
                false,
                iconConfigObserver,
            )
        } catch (e: Exception) {
            // Non-ColorOS systems simply won't emit this setting.
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        IconModeManager.sync(this)
    }
}
