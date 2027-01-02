package com.freqgen.app

import android.content.Context

/** Only release metadata is cached. APK verification remains in UpdateChecker. */
internal class UpdatePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun policy() = UpdatePolicy(
        enabled = prefs.getBoolean("enabled", true),
        checkedAt = prefs.getLong("checkedAt", 0),
        failed = prefs.getBoolean("failed", false),
        ignored = prefs.getString("ignored", null),
        reminded = prefs.getString("reminded", null),
    )

    fun cached(): UpdateInfo? {
        val version = prefs.getString("version", null) ?: return null
        if (compareVersions(version, BuildConfig.VERSION_NAME) <= 0) return null
        return UpdateInfo(
            latestVersion = version,
            htmlUrl = prefs.getString("url", null) ?: return null,
            body = prefs.getString("notes", "").orEmpty(),
            apkAssetId = prefs.getLong("id", 0).takeIf { it > 0 },
            apkName = prefs.getString("name", null),
            apkSize = prefs.getLong("size", 0),
            apkDownloadUrl = prefs.getString("download", null),
        )
    }

    fun save(policy: UpdatePolicy, info: UpdateInfo?) {
        prefs.edit()
            .putBoolean("enabled", policy.enabled)
            .putLong("checkedAt", policy.checkedAt)
            .putBoolean("failed", policy.failed)
            .putString("ignored", policy.ignored)
            .putString("reminded", policy.reminded)
            .putString("version", info?.latestVersion)
            .putString("url", info?.htmlUrl)
            .putString("notes", info?.body?.take(8192))
            .putLong("id", info?.apkAssetId ?: 0)
            .putString("name", info?.apkName)
            .putLong("size", info?.apkSize ?: 0)
            .putString("download", info?.apkDownloadUrl)
            .apply()
    }
}
