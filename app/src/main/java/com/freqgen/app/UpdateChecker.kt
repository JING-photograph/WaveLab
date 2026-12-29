package com.freqgen.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.math.max

data class UpdateInfo(
    val latestVersion: String,
    val htmlUrl: String,
    val body: String,
    val apkAssetId: Long?,
    val apkName: String?,
    val apkSize: Long,
    val apkDownloadUrl: String?,
)

sealed interface UpdateResult {
    data object NoSource : UpdateResult
    data object UpToDate : UpdateResult
    data class Available(val info: UpdateInfo) : UpdateResult
    data class Failed(val message: String) : UpdateResult
}

/**
 * Checks the latest GitHub Release, downloads its APK attachment and hands it
 * to the system package installer after verifying package name, version and
 * signing certificate against the running app.
 *
 * GITHUB_REPO points at the project's GitHub repository; it must be public
 * and have a Release with an APK asset for the update check to succeed.
 */
object UpdateChecker {
    const val GITHUB_REPO = "wang-066/freqgen"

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
                    conn.setRequestProperty("User-Agent", "freqgen/${BuildConfig.VERSION_NAME}")
                    val code = conn.responseCode
                    if (code == 404) {
                        UpdateResult.Failed("仓库不存在或未公开（404）")
                    } else if (code != 200) {
                        UpdateResult.Failed("GitHub 返回 $code")
                    } else {
                        val text = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(text)
                        val tag = json.optString("tag_name").removePrefix("v")
                        val html = json.optString("html_url")
                        val body = json.optString("body")
                        val assets = json.optJSONArray("assets")
                        var apk: JSONObject? = null
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val a = assets.optJSONObject(i) ?: continue
                                if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                                    apk = a
                                    break
                                }
                            }
                        }
                        if (tag.isBlank() || html.isBlank()) {
                            UpdateResult.Failed("Release 信息不完整")
                        } else if (compareVersions(tag, BuildConfig.VERSION_NAME) > 0) {
                            UpdateResult.Available(
                                UpdateInfo(
                                    latestVersion = tag,
                                    htmlUrl = html,
                                    body = body,
                                    apkAssetId = apk?.optLong("id")?.takeIf { it > 0 },
                                    apkName = apk?.optString("name")?.takeIf { it.isNotBlank() },
                                    apkSize = apk?.optLong("size") ?: 0L,
                                    apkDownloadUrl = apk?.optString("browser_download_url")
                                        ?.takeIf { it.isNotBlank() },
                                )
                            )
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

    /**
     * Downloads the APK attachment to cacheDir/update/update.apk, verifying it
     * before reporting success. Callbacks are delivered on the main thread.
     */
    fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
        onResult: (File?, String?) -> Unit,
    ) {
        if (GITHUB_REPO.isBlank()) {
            onResult(null, "未配置更新源")
            return
        }
        val appContext = context.applicationContext
        executor.execute {
            val dir = File(appContext.cacheDir, "update").apply { mkdirs() }
            val part = File(dir, "update.apk.part")
            val out = File(dir, "update.apk")
            try {
                val url = if (info.apkAssetId != null) {
                    "https://api.github.com/repos/$GITHUB_REPO/releases/assets/${info.apkAssetId}"
                } else {
                    info.apkDownloadUrl ?: error("Release 中没有 APK 附件")
                }
                val conn = URL(url).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = 15_000
                    conn.readTimeout = 30_000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("Accept", "application/octet-stream")
                    conn.setRequestProperty("User-Agent", "freqgen/${BuildConfig.VERSION_NAME}")
                    val code = conn.responseCode
                    if (code != 200) error("下载返回 $code")
                    val total = if (info.apkSize > 0) info.apkSize else conn.contentLengthLong
                    conn.inputStream.use { input ->
                        FileOutputStream(part).use { fos ->
                            val buf = ByteArray(64 * 1024)
                            var readTotal = 0L
                            var lastPct = -1
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                fos.write(buf, 0, n)
                                readTotal += n
                                if (total > 0) {
                                    val pct = ((readTotal * 100L) / total).toInt().coerceIn(0, 100)
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        main.post { onProgress(pct) }
                                    }
                                }
                            }
                            fos.flush()
                        }
                    }
                } finally {
                    conn.disconnect()
                }

                val err = verifyApk(appContext, part)
                if (err != null) {
                    part.delete()
                    main.post { onResult(null, err) }
                    return@execute
                }
                if (out.exists()) out.delete()
                if (!part.renameTo(out)) {
                    part.copyTo(out, overwrite = true)
                    part.delete()
                }
                main.post { onProgress(100) }
                main.post { onResult(out, null) }
            } catch (e: Exception) {
                part.delete()
                main.post { onResult(null, e.message ?: "下载失败") }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(context: Context, file: File): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return "APK 解析失败"
        if (archive.packageName != context.packageName) return "包名不匹配"
        val own = try {
            pm.getPackageInfo(context.packageName, flags)
        } catch (e: Exception) {
            return "无法读取当前应用信息"
        }
        if (PackageInfoCompat.getLongVersionCode(archive) <=
            PackageInfoCompat.getLongVersionCode(own)
        ) {
            return "更新包版本不高于当前版本"
        }
        val a = signatureHashes(archive)
        val b = signatureHashes(own)
        if (a.isEmpty() || a != b) return "APK 签名校验失败"
        return null
    }

    @Suppress("DEPRECATION")
    private fun signatureHashes(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = info.signingInfo ?: return emptySet()
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        } else {
            info.signatures
        } ?: return emptySet()
        return sigs.map { sig ->
            MessageDigest.getInstance("SHA-256")
                .digest(sig.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    /**
     * Opens the system package installer for a verified APK. Returns false when
     * the user must first allow "install unknown apps" for this app.
     */
    fun install(context: Context, apk: File): Boolean {
        val pm = context.packageManager
        if (!pm.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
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

/** Process-wide update flow state so it survives navigation and rotation. */
object UpdateManager {
    var checking by mutableStateOf(false)
        private set
    var result by mutableStateOf<UpdateResult?>(null)
        private set
    var downloading by mutableStateOf(false)
        private set
    var percent by mutableIntStateOf(0)
        private set
    var downloaded by mutableStateOf<File?>(null)
        private set
    var installHint by mutableStateOf<String?>(null)
        private set
    var showNotes by mutableStateOf(false)
        private set

    fun startCheck() {
        if (checking || downloading) return
        checking = true
        result = null
        downloaded = null
        installHint = null
        showNotes = false
        UpdateChecker.check { r ->
            checking = false
            result = r
            showNotes = r is UpdateResult.Available
        }
    }

    fun dismissNotes() {
        showNotes = false
    }

    fun startDownload(context: Context, info: UpdateInfo) {
        if (downloading) return
        showNotes = false
        downloading = true
        percent = 0
        installHint = null
        downloaded = null
        UpdateChecker.download(
            context = context.applicationContext,
            info = info,
            onProgress = { percent = it },
            onResult = { file, error ->
                downloading = false
                if (file != null) {
                    downloaded = file
                } else {
                    result = UpdateResult.Failed(error ?: "下载失败")
                }
            },
        )
    }

    fun install(context: Context, apk: File) {
        val opened = UpdateChecker.install(context, apk)
        installHint = if (opened) {
            "已打开系统安装器，请确认安装"
        } else {
            "请允许“安装未知应用”后，再点一次安装"
        }
    }
}
