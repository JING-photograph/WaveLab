package com.freqgen.app

import android.content.Context
import android.content.SharedPreferences

/** SharedPreferences keys for user settings. */
object AppPrefs {
    const val NAME = "settings"
    const val KEY_KEEP_AWAKE = "keep_screen_on"
    const val KEY_BACKGROUND = "background_play"
    const val KEY_THEME = "theme_mode" // 0 = system, 1 = light, 2 = dark

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
}
