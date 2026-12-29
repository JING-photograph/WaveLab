package com.freqgen.app

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.max

data class UpdateInfo(
    val latestVersion: String,
    val htmlUrl: String,
    val body: String,
)

sealed interface UpdateResult {
    data object NoSource : UpdateResult
    data object UpToDate : UpdateResult
    data class Available(val info: UpdateInfo) : UpdateResult
    data class Failed(val message: String) : UpdateResult
}

/**
 * Checks the latest GitHub Release. Fill GITHUB_REPO ("owner/repo") after the
 * repository is pushed to GitHub; until then the settings page reports "未配置".
 */
object UpdateChecker {
    const val GITHUB_REPO = ""

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** Callback is delivered on the main thread. */
    fun check(callback: (UpdateResult) -> Unit) {
        if (GITHUB_REPO.isBlank()) {
            callback(UpdateResult.NoSource)
            return
        }
        executor.execute {
            val result = try {
                val conn = URL(
                    "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
                ).openConnection() as HttpURLConnection
                try {
                    conn.requestMethod = "GET"
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 10_000
                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                    conn.setRequestProperty(
                        "User-Agent",
                        "freqgen/${BuildConfig.VERSION_NAME}",
                    )
                    if (conn.responseCode != 200) {
                        UpdateResult.Failed("GitHub 返回 ${conn.responseCode}")
                    } else {
                        val text = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(text)
                        val tag = json.optString("tag_name").removePrefix("v")
                        val html = json.optString("html_url")
                        val body = json.optString("body")
                        if (tag.isBlank() || html.isBlank()) {
                            UpdateResult.Failed("Release 信息不完整")
                        } else if (compareVersions(tag, BuildConfig.VERSION_NAME) > 0) {
                            UpdateResult.Available(UpdateInfo(tag, html, body))
                        } else {
                            UpdateResult.UpToDate
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                UpdateResult.Failed(e.message ?: "网络错误")
            }
            main.post { callback(result) }
        }
    }

    /** Compares dotted numeric versions; non-numeric parts are ignored. */
    fun compareVersions(a: String, b: String): Int {
        val pa = Regex("\\d+").findAll(a).map { it.value.toIntOrNull() ?: 0 }.toList()
        val pb = Regex("\\d+").findAll(b).map { it.value.toIntOrNull() ?: 0 }.toList()
        val n = max(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
