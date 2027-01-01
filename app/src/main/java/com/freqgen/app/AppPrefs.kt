package com.freqgen.app

import android.content.Context
import android.content.SharedPreferences

/** SharedPreferences keys for user settings. */
object AppPrefs {
    const val NAME = "settings"
    const val KEY_KEEP_AWAKE = "keep_screen_on"
    const val KEY_BACKGROUND = "background_play"
    const val KEY_THEME = "theme_mode" // 0 = system, 1 = light, 2 = dark
    const val KEY_REMEMBER_PARAMS = "remember_params"
    const val KEY_WAVEFORM_WINDOW = "waveform_window_ms"
    const val KEY_SPECTRUM_LOG = "spectrum_log"
    const val KEY_FREQ = "last_freq_hz"
    const val KEY_LEVEL_DB = "last_level_db"
    const val KEY_WAVE = "last_waveform"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
}
