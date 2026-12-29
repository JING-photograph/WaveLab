package com.freqgen.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.provider.Settings

/**
 * Chooses the launcher icon alias.
 *
 * ColorOS (OPPO/OnePlus) exposes "亮暗色显示" through the system setting
 * key_ux_icon_config (Settings.System). Bits observed on ColorOS 16:
 *   bit 61 (0x2000000000000000) = dark mode icons enabled (暗色模式下调暗 / 始终暗色)
 *   bit 10 (0x400)              = 始终暗色
 * When bit 61 is 0 the launcher is set to 始终亮色 and the icon must stay light
 * regardless of the system dark mode.
 *
 * The AUTO alias uses night-qualified icon resources so the launcher switches
 * dark/light by itself as soon as the system theme changes (real-time and
 * without needing this process for system dark-mode toggles).
 */
object IconModeManager {
    private const val KEY_UX_ICON_CONFIG = "key_ux_icon_config"
    private const val FLAG_DARK_ENABLED = 0x2000000000000000L
    private const val FLAG_FORCE_DARK = 0x400L

    const val MODE_LIGHT = 0
    const val MODE_DARK = 1
    const val MODE_AUTO = 2

    private const val NAMESPACE = "com.freqgen.app"

    fun resolveIconMode(context: Context): Int {
        val raw = try {
            Settings.System.getString(context.contentResolver, KEY_UX_ICON_CONFIG)
        } catch (e: Exception) {
            null
        }
        if (raw.isNullOrBlank()) return MODE_AUTO
        val cfg = raw.toLongOrNull() ?: return MODE_AUTO
        val darkEnabled = (cfg and FLAG_DARK_ENABLED) != 0L
        val forceDark = (cfg and FLAG_FORCE_DARK) != 0L
        return when {
            !darkEnabled -> MODE_LIGHT
            forceDark -> MODE_DARK
            else -> MODE_AUTO
        }
    }

    @Synchronized
    fun sync(context: Context) {
        val appContext = context.applicationContext
        val mode = resolveIconMode(appContext)
        val pm = appContext.packageManager
        val packageName = appContext.packageName
        val aliases = listOf(
            MODE_LIGHT to ComponentName(packageName, "$NAMESPACE.MainActivityLight"),
            MODE_DARK to ComponentName(packageName, "$NAMESPACE.MainActivityDark"),
            MODE_AUTO to ComponentName(packageName, "$NAMESPACE.MainActivityAuto"),
        )
        val target = aliases.first { it.first == mode }.second
        try {
            // Enable the new alias first so the app never has zero launcher entries.
            if (pm.getComponentEnabledSetting(target) !=
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            ) {
                pm.setComponentEnabledSetting(
                    target,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            for ((m, component) in aliases) {
                if (m == mode) continue
                if (pm.getComponentEnabledSetting(component) !=
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                ) {
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("IconModeManager", "sync failed", e)
        }
    }
}
