package com.freqgen.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.freqgen.ui.WaveButton
import com.freqgen.ui.WaveCard
import com.freqgen.ui.WaveSheet
import com.freqgen.ui.WaveSecondaryButton
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun UpdateHost(idle: Boolean, settingsVisible: Boolean, openSettings: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    val resumed = state == Lifecycle.State.RESUMED
    val focused = LocalWindowInfo.current.isWindowFocused
    val automatic = UpdateManager.automatic
    LaunchedEffect(resumed, automatic) {
        if (resumed && automatic) {
            delay(3000)
            UpdateManager.checkAutomatically()
        }
    }

    val pending = UpdateManager.pending
    val manual = UpdateManager.manualPrompt
    val canShow = resumed && focused && (if (manual) settingsVisible else idle)
    LaunchedEffect(pending, canShow) {
        if (pending != null && canShow) {
            if (!manual) delay(500)
            UpdateManager.present()
        }
    }
    val info = UpdateManager.prompt ?: return
    WaveSheet(title = "发现新版本 v${info.latestVersion}", onDismiss = { UpdateManager.dismissNotes() }) {
        WaveCard(verticalPadding = 12.dp, spacing = 8.dp) {
            val size = if (info.apkSize > 0) String.format(Locale.US, " · %.1f MB", info.apkSize / 1048576.0) else ""
            Text("当前版本 v${BuildConfig.VERSION_NAME}$size", style = MaterialTheme.typography.labelMedium)
            Text(info.body.ifBlank { "前往发布页查看更新内容。" })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WaveSecondaryButton(
                onClick = { UpdateManager.dismissNotes(ignore = true) },
                modifier = Modifier.weight(1f),
            ) { Text("忽略此版本") }
            WaveButton(
                onClick = {
                    openSettings()
                    UpdateManager.startDownload(context, info)
                },
                enabled = info.apkAssetId != null || info.apkDownloadUrl != null,
                modifier = Modifier.weight(1f),
            ) { Text("更新") }
        }
    }
}
