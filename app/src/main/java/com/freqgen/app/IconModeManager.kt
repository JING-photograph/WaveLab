package com.freqgen.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.provider.Settings

/**
 * Chooses between the two launcher icon aliases.
 *
 * ColorOS (OPPO/OnePlus) exposes "亮暗色显示" through the system setting
 * key_ux_icon_config (Settings.System). Bits observed on ColorOS 16:
 *   bit 61 (0x2000000000000000) = dark mode icons enabled (调暗 / 始终暗色)
 *   bit 10 (0x400)              = 始终暗色
 * When bit 61 is 0 the launcher is set to 始终亮色 and the icon must stay light
 * regardless of the system dark mode. On other systems the key is absent and
 * we fall back to the system night mode.
 */
object IconModeManager {
    private const val KEY_UX_ICON_CONFIG = "key_ux_icon_config"
    private const val FLAG_DARK_ENABLED = 0x2000000000000000L
    private const val FLAG_FORCE_DARK = 0x400L
    private const val ALIAS_LIGHT = "com.freqgen.app.MainActivityLight"
    private const val ALIAS_DARK = "com.freqgen.app.MainActivityDark"

    fun shouldUseDarkIcon(context: Context): Boolean {
        val uiNight = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val raw = try {
            Settings.System.getString(context.contentResolver, KEY_UX_ICON_CONFIG)
        } catch (e: Exception) {
            null
        }
        if (raw.isNullOrBlank()) return uiNight
        val cfg = raw.toLongOrNull() ?: return uiNight
        val darkEnabled = (cfg and FLAG_DARK_ENABLED) != 0L
        val forceDark = (cfg and FLAG_FORCE_DARK) != 0L
        return when {
            !darkEnabled -> false
            forceDark -> true
            else -> uiNight
        }
    }

    @Synchronized
    fun sync(context: Context) {
        val appContext = context.applicationContext
        val dark = shouldUseDarkIcon(appContext)
        val pm = appContext.packageManager
        val target = ComponentName(appContext, if (dark) ALIAS_DARK else ALIAS_LIGHT)
        val other = ComponentName(appContext, if (dark) ALIAS_LIGHT else ALIAS_DARK)
        try {
            if (pm.getComponentEnabledSetting(target) !=
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            ) {
                pm.setComponentEnabledSetting(
                    target,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            if (pm.getComponentEnabledSetting(other) !=
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            ) {
                pm.setComponentEnabledSetting(
                    other,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        } catch (e: Exception) {
            // Should not happen for the app's own activities; ignore safely.
        }
    }
}
