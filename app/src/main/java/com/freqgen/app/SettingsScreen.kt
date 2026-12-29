@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.Locale

@Composable
fun SettingsScreen(
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    rememberParams: Boolean,
    onRememberParamsChange: (Boolean) -> Unit,
    backgroundPlay: Boolean,
    onBackgroundPlayChange: (Boolean) -> Unit,
    theme: Int,
    onThemeChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    var showLicenses by rememberSaveable { mutableStateOf(false) }
    if (showLicenses) {
        BackHandler { showLicenses = false }
        LicensesScreen(onBack = { showLicenses = false })
        return
    }

    fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    val checking = UpdateManager.checking
    val result = UpdateManager.result
    val downloading = UpdateManager.downloading
    val downloadPercent = UpdateManager.percent
    val downloaded = UpdateManager.downloaded
    val installHint = UpdateManager.installHint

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
                    SwitchRow(
                        title = "记住上次参数",
                        subtitle = "下次启动恢复频率、电平和波形",
                        checked = rememberParams,
                        onChange = onRememberParamsChange,
                        icon = { HistoryGlyph() },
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
                            onClick = { UpdateManager.startCheck() },
                            enabled = !checking && !downloading,
                        ) {
                            Text(if (checking) "检查中…" else "检查更新")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val statusText = when (val r = result) {
                        null -> if (UpdateChecker.GITHUB_REPO.isBlank()) {
                            "未配置更新源（UpdateChecker.kt）"
                        } else {
                            "点按“检查更新”获取最新版本"
                        }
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
                                UpdateManager.install(context, file)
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
                            Button(onClick = { UpdateManager.startDownload(context, available.info) }) {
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
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { openUrl("https://github.com/wang-066/freqgen") },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text(
                            text = "GitHub 仓库 · wang-066/freqgen",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("关于")
            Surface(
                color = cs.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLicenses = true }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "开源许可",
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "查看",
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    val notesInfo = result as? UpdateResult.Available
    if (UpdateManager.showNotes && notesInfo != null) {
        val info = notesInfo.info
        AlertDialog(
            onDismissRequest = { UpdateManager.dismissNotes() },
            title = { Text("发现新版本 ${info.latestVersion}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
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
                    UpdateManager.startDownload(context, info)
                }) { Text("下载并安装") }
            },
            dismissButton = {
                TextButton(onClick = { UpdateManager.dismissNotes() }) { Text("稍后") }
            },
        )
    }
}

@Composable
private fun LicensesScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val licenseText = remember {
        context.resources.openRawResource(R.raw.apache_license)
            .bufferedReader()
            .use { it.readText() }
    }
    val licenseBlocks = remember(licenseText) {
        licenseText.replace("\r\n", "\n")
            .split(Regex("\\n\\s*\\n"))
            .map { block ->
                block.lines().joinToString(" ") { it.trim() }
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
            .filter { it.isNotEmpty() }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                    text = "开源许可",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "开源组件均以 Apache License 2.0 授权",
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                color = cs.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LicenseItem(
                        name = "Jetpack Compose",
                        detail = "ui · foundation · runtime · material3",
                    )
                    LicenseItem(
                        name = "AndroidX",
                        detail = "activity · core · lifecycle 等",
                    )
                    LicenseItem(
                        name = "Kotlin",
                        detail = "标准库与 kotlinx.coroutines",
                    )
                    Text(
                        text = "传递依赖同样适用 Apache 2.0",
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("Apache License 2.0")
            Surface(
                color = cs.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val sectionPattern = remember { Regex("^(\\d+\\.\\s[^.]+\\.)\\s*(.*)$") }
                    licenseBlocks.forEachIndexed { index, block ->
                        val isDocTitle = index == 0
                        val isTermsTitle = block.startsWith("TERMS AND CONDITIONS")
                        val isAppendix = block.startsWith("END OF TERMS") ||
                            block.startsWith("APPENDIX")
                        val section = sectionPattern.matchEntire(block)
                        if (section != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = section.groupValues[1],
                                    modifier = Modifier.fillMaxWidth(),
                                    color = cs.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Start,
                                )
                                if (section.groupValues[2].isNotEmpty()) {
                                    Text(
                                        text = section.groupValues[2],
                                        modifier = Modifier.fillMaxWidth(),
                                        color = cs.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        textAlign = TextAlign.Start,
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = block,
                                modifier = Modifier.fillMaxWidth(),
                                color = cs.onSurfaceVariant,
                                fontSize = if (isDocTitle) 15.sp else 12.sp,
                                lineHeight = if (isDocTitle) 20.sp else 18.sp,
                                fontWeight = if (isDocTitle || isTermsTitle || isAppendix) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                                textAlign = if (isDocTitle || isTermsTitle) {
                                    TextAlign.Center
                                } else {
                                    TextAlign.Start
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LicenseItem(name: String, detail: String) {
    val cs = MaterialTheme.colorScheme
    Column {
        Text(
            text = name,
            color = cs.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = detail,
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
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
