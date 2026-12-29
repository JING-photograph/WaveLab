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
