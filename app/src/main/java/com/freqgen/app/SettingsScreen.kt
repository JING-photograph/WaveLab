@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import com.freqgen.ui.AppLayout
import com.freqgen.ui.RoundPageButton
import com.freqgen.ui.softCardShadow
import com.freqgen.ui.darkCardBorder
import com.freqgen.ui.FlClashSegmented
import com.freqgen.ui.AutoThemeGlyph
import com.freqgen.ui.SunGlyph
import com.freqgen.ui.MoonGlyph
import com.freqgen.ui.ScreenGlyph
import com.freqgen.ui.BackArrowGlyph
import com.freqgen.ui.HistoryGlyph
import com.freqgen.ui.PlayGlyph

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun SettingsScreen(
    layout: AppLayout,
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    rememberParams: Boolean,
    onRememberParamsChange: (Boolean) -> Unit,
    backgroundPlay: Boolean,
    onBackgroundPlayChange: (Boolean) -> Unit,
    theme: Int,
    onThemeChange: (Int) -> Unit,
    onOpenLicenses: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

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
        containerColor = cs.surfaceContainerLow,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = layout.singleColumnMaxWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundPageButton("返回", onBack) { BackArrowGlyph() }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onBackground,
                )
            }
            Spacer(Modifier.height(14.dp))

            SectionTitle("显示")
            Surface(
                color = cs.surface,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth().softCardShadow(),
                border = darkCardBorder(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SwitchRow(
                        title = "播放时屏幕常亮",
                        checked = keepAwake,
                        onChange = onKeepAwakeChange,
                        icon = { ScreenGlyph() },
                    )
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Text(
                        text = "主题",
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
                color = cs.surface,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth().softCardShadow(),
                border = darkCardBorder(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SwitchRow(
                        title = "后台播放",
                        checked = backgroundPlay,
                        onChange = onBackgroundPlayChange,
                        icon = { PlayGlyph() },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = "记住上次参数",
                        checked = rememberParams,
                        onChange = onRememberParamsChange,
                        icon = { HistoryGlyph() },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("版本更新")
            Surface(
                color = cs.surface,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth().softCardShadow(),
                border = darkCardBorder(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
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
                    val statusText = when (val r = result) {
                        null -> null
                        UpdateResult.NoSource -> "未配置更新源"
                        UpdateResult.UpToDate -> "已是最新版本"
                        is UpdateResult.Available -> "发现新版本 v${r.info.latestVersion}"
                        is UpdateResult.Failed -> "检查失败：${r.message}"
                    }
                    statusText?.let {
                        Text(it, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }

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
                        onClick = { openUrl("https://github.com/JING-photograph/freqgen") },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text(
                            text = "GitHub 仓库",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("关于")
            Surface(
                color = cs.surface,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth().softCardShadow(),
                border = darkCardBorder(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLicenses() }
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
                        text = "›",
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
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
