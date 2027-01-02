package com.freqgen.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** All commands and network callbacks run on the main thread. */
object UpdateManager {
    private lateinit var preferences: UpdatePreferences
    private var policy by mutableStateOf(UpdatePolicy())
    private var cached by mutableStateOf<UpdateInfo?>(null)
    private var manual by mutableStateOf(false)
    val manualChecking get() = checking && manual
    val automatic get() = policy.enabled
    val badge get() = cached?.let { policy.showBadge(it.latestVersion) } == true
    var pending by mutableStateOf<UpdateInfo?>(null)
        private set
    var prompt by mutableStateOf<UpdateInfo?>(null)
        private set
    var manualPrompt by mutableStateOf(false)
        private set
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

    fun initialize(context: Context) {
        preferences = UpdatePreferences(context)
        policy = preferences.policy()
        cached = preferences.cached()
        result = cached?.let { UpdateResult.Available(it) }
    }

    private fun persist(next: UpdatePolicy) {
        policy = next
        preferences.save(next, cached)
    }

    fun setAutomatic(enabled: Boolean) {
        persist(policy.copy(enabled = enabled))
        if (!enabled && !manualPrompt) pending = null
    }

    fun checkAutomatically() {
        if (!automatic || checking || downloading || downloaded != null || prompt != null || pending != null) return
        val now = System.currentTimeMillis()
        if (policy.checkDue(now)) checkRelease()
        else if (!policy.failed) cached?.let { offer(it) }
    }

    fun startCheck() {
        if (downloading) return
        manual = true
        pending = null
        // A manual request during a silent check takes over its result.
        if (!checking) checkRelease()
    }

    private fun checkRelease() {
        checking = true
        UpdateChecker.check { response ->
            checking = false
            val requested = manual
            manual = false
            if (!requested && !automatic) return@check
            val now = System.currentTimeMillis()
            val failed = response is UpdateResult.Failed || response == UpdateResult.NoSource
            if (!failed) {
                val next = (response as? UpdateResult.Available)?.info
                if (next?.latestVersion != cached?.latestVersion) {
                    downloaded = null
                    installHint = null
                }
                cached = next
            }
            persist(policy.copy(checkedAt = now, failed = failed))
            if (requested || response is UpdateResult.Available) result = response
            else if (!failed) result = null
            if (response is UpdateResult.Available && downloaded == null) {
                offer(response.info, requested)
            }
        }
    }

    private fun offer(info: UpdateInfo, requested: Boolean = false) {
        if (!requested && (!policy.reminderDue(info.latestVersion) || info.apkAssetId == null)) return
        manualPrompt = requested
        pending = info
    }

    fun present() {
        val info = pending ?: return
        pending = null
        prompt = info
        // Record display, not detection. A process restart must not show the same sheet again.
        persist(policy.copy(reminded = info.latestVersion))
    }

    fun dismissNotes(ignore: Boolean = false) {
        val info = prompt ?: return
        prompt = null
        if (ignore) persist(policy.copy(ignored = info.latestVersion))
    }

    fun startDownload(context: Context, info: UpdateInfo) {
        if (downloading || checking) return
        prompt = null
        pending = null
        persist(policy.copy(reminded = info.latestVersion))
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
