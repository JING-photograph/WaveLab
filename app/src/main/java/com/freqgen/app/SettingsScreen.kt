@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Locale

@Composable
fun SettingsScreen(
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    backgroundPlay: Boolean,
    onBackgroundPlayChange: (Boolean) -> Unit,
    theme: Int,
    onThemeChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateResult?>(null) }
    var dialogInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var downloadPercent by remember { mutableIntStateOf(0) }
    var downloaded by remember { mutableStateOf<File?>(null) }
    var installHint by remember { mutableStateOf<String?>(null) }

    fun startCheck() {
        checking = true
        result = null
        downloaded = null
        installHint = null
        dialogInfo = null
        UpdateChecker.check { r ->
            checking = false
            result = r
            if (r is UpdateResult.Available) dialogInfo = r.info
        }
    }

    fun startDownload(info: UpdateInfo) {
        downloading = true
        downloadPercent = 0
        installHint = null
        UpdateChecker.download(
            context = context,
            info = info,
            onProgress = { downloadPercent = it },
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

    Scaffold(
        containerColor = cs.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = cs.surfaceContainerHigh,
                    contentColor = cs.onSurface,
                ) {
                    Box(contentAlignment = Alignment.Center) { BackArrowGlyph() }
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                )
            }
            Spacer(Modifier.height(14.dp))

            SectionTitle("显示")
            Surface(
                color = cs.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SwitchRow(
                        title = "屏幕常亮",
                        subtitle = "播放时保持屏幕点亮",
                        checked = keepAwake,
                        onChange = onKeepAwakeChange,
                        icon = { ScreenGlyph() },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "明暗主题",
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlClashSegmented(
                        options = listOf("跟随系统", "浅色", "深色"),
                        selectedIndex = theme,
                        onSelect = onThemeChange,
                        modifier = Modifier.fillMaxWidth(),
                        itemHeight = 58.dp,
                        iconContent = { index, selected ->
                            when (index) {
                                0 -> AutoThemeGlyph()
                                1 -> SunGlyph()
                                else -> MoonGlyph(
                                    cutout = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("播放")
            Surface(
                color = cs.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SwitchRow(
                        title = "后台播放（熄屏）",
                        subtitle = "锁屏或切到后台继续输出",
                        checked = backgroundPlay,
                        onChange = onBackgroundPlayChange,
                        icon = { PlayGlyph() },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("版本更新")
            Surface(
                color = cs.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "频率发生器",
                                color = cs.onSurface,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "当前版本 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { startCheck() },
                            enabled = !checking && !downloading,
                        ) {
                            Text(if (checking) "检查中…" else "检查更新")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val statusText = when (val r = result) {
                        null -> "关联 GitHub 仓库后可检查更新"
                        UpdateResult.NoSource -> "未配置更新源（UpdateChecker.kt）"
                        UpdateResult.UpToDate -> "已是最新版本"
                        is UpdateResult.Available -> "发现新版本 v${r.info.latestVersion}"
                        is UpdateResult.Failed -> "检查失败：${r.message}"
                    }
                    Text(
                        text = statusText,
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )

                    val available = result as? UpdateResult.Available
                    when {
                        downloading -> {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { downloadPercent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "正在下载 $downloadPercent%",
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }

                        downloaded != null -> {
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                val file = downloaded ?: return@Button
                                val opened = UpdateChecker.install(context, file)
                                installHint = if (opened) {
                                    "已打开系统安装器，请确认安装"
                                } else {
                                    "请允许“安装未知应用”后，再点一次安装"
                                }
                            }) {
                                Text(
                                    text = if (available != null) {
                                        "安装 v${available.info.latestVersion}"
                                    } else {
                                        "安装更新"
                                    }
                                )
                            }
                        }

                        available != null -> {
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { startDownload(available.info) }) {
                                Text("下载更新")
                            }
                        }
                    }
                    installHint?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = it,
                            color = cs.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    dialogInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { dialogInfo = null },
            title = { Text("发现新版本 ${info.latestVersion}") },
            text = {
                Column {
                    val sizeText = if (info.apkSize > 0) {
                        String.format(Locale.US, "安装包 %.1f MB", info.apkSize / 1048576.0)
                    } else {
                        "未找到 APK 附件"
                    }
                    Text(
                        text = sizeText,
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(info.body.ifBlank { "前往发布页查看更新内容。" })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val i = dialogInfo
                    dialogInfo = null
                    if (i != null) startDownload(i)
                }) { Text("下载并安装") }
            },
            dismissButton = {
                TextButton(onClick = { dialogInfo = null }) { Text("稍后") }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(bottom = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    icon: @Composable (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (checked) cs.primary else cs.surfaceContainerHigh,
                contentColor = if (checked) cs.onPrimary else cs.onSurfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center) { icon() }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = cs.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = subtitle,
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
        )
    }
}
