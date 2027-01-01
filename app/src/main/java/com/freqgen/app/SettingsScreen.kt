@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.freqgen.ui.WaveProgress
import com.freqgen.ui.WaveCard
import com.freqgen.ui.WaveDivider
import com.freqgen.ui.WaveNavigationRow
import com.freqgen.ui.AppLayout
import com.freqgen.ui.AutoThemeGlyph
import com.freqgen.ui.ChoiceSheet
import com.freqgen.ui.WaveSegmentedControl
import com.freqgen.ui.HistoryGlyph
import com.freqgen.ui.MoonGlyph
import com.freqgen.ui.PlayGlyph
import com.freqgen.ui.ScreenGlyph
import com.freqgen.ui.SettingsPage
import com.freqgen.ui.SunGlyph
import com.freqgen.ui.WaveButton
import com.freqgen.ui.WaveCardSurface
import com.freqgen.ui.WaveActionSheet
import com.freqgen.ui.WaveSectionTitle
import com.freqgen.ui.WaveSwitchRow
import com.freqgen.ui.WaveTextButton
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
    waveformWindowMs: Int,
    onWaveformWindowChange: (Int) -> Unit,
    spectrumLogarithmic: Boolean,
    onSpectrumLogChange: (Boolean) -> Unit,
    theme: Int,
    onThemeChange: (Int) -> Unit,
    onOpenLicenses: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var showWaveformWindow by remember { mutableStateOf(false) }
    var showSpectrumAxis by remember { mutableStateOf(false) }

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

    SettingsPage("设置", layout, onBack = null, actions = actions) {

        WaveSectionTitle("显示")
        WaveCardSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                WaveSwitchRow(
                    title = "播放时屏幕常亮",
                    checked = keepAwake,
                    onChange = onKeepAwakeChange,
                    icon = { ScreenGlyph() },
                )
                WaveDivider(6.dp)
                Text(
                    text = "主题",
                    color = cs.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                WaveSegmentedControl(
                    options = listOf("跟随系统", "浅色", "深色"),
                    selectedIndex = theme,
                    onSelect = onThemeChange,
                    modifier = Modifier.fillMaxWidth(),
                    minItemHeight = 58.dp,
                    iconContent = { index, containerColor ->
                        when (index) {
                            0 -> AutoThemeGlyph()
                            1 -> SunGlyph()
                            else -> MoonGlyph(cutout = containerColor)
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(layout.sectionSpacing))
        WaveSectionTitle("播放")
        WaveCardSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                WaveSwitchRow(
                    title = "后台播放",
                    checked = backgroundPlay,
                    onChange = onBackgroundPlayChange,
                    icon = { PlayGlyph() },
                )
                WaveDivider()
                WaveSwitchRow(
                    title = "记住上次参数",
                    checked = rememberParams,
                    onChange = onRememberParamsChange,
                    icon = { HistoryGlyph() },
                )
            }
        }

        Spacer(Modifier.height(layout.sectionSpacing))
        WaveSectionTitle("分析仪")
        WaveCard(verticalPadding = 8.dp) {
            WaveNavigationRow(
                label = "波形时长",
                value = waveformWindowLabel(waveformWindowMs),
                onClick = { showWaveformWindow = true },
            )
            WaveDivider()
            WaveNavigationRow(
                label = "频谱横轴",
                value = if (spectrumLogarithmic) "对数" else "线性",
                onClick = { showSpectrumAxis = true },
            )
        }

        Spacer(Modifier.height(layout.sectionSpacing))
        WaveSectionTitle("版本更新")
        WaveCardSurface(Modifier.fillMaxWidth()) {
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
                    WaveButton(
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
                        WaveProgress(downloadPercent / 100f, "正在下载 $downloadPercent%")
                    }

                    downloaded != null -> {
                        Spacer(Modifier.height(8.dp))
                        WaveButton(onClick = {
                            val file = downloaded ?: return@WaveButton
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
                        WaveButton(onClick = { UpdateManager.startDownload(context, available.info) }) {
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
                WaveTextButton(
                    onClick = { openUrl("https://github.com/${UpdateChecker.GITHUB_REPO}") },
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

        Spacer(Modifier.height(layout.sectionSpacing))
        WaveSectionTitle("关于")
        WaveCard(verticalPadding = 8.dp) {
            WaveNavigationRow(label = "开源许可", onClick = onOpenLicenses)
        }

    }

    if (showWaveformWindow) {
        ChoiceSheet(
            title = "波形时长",
            options = WAVEFORM_WINDOW_OPTIONS.map(::waveformWindowLabel),
            selectedIndex = WAVEFORM_WINDOW_OPTIONS.indexOf(waveformWindowMs),
            onSelect = { index ->
                onWaveformWindowChange(WAVEFORM_WINDOW_OPTIONS[index])
                showWaveformWindow = false
            },
            onDismiss = { showWaveformWindow = false },
        )
    }

    if (showSpectrumAxis) {
        ChoiceSheet(
            title = "频谱横轴",
            options = listOf("对数", "线性"),
            selectedIndex = if (spectrumLogarithmic) 0 else 1,
            onSelect = { index ->
                onSpectrumLogChange(index == 0)
                showSpectrumAxis = false
            },
            onDismiss = { showSpectrumAxis = false },
        )
    }

    val notesInfo = result as? UpdateResult.Available
    if (UpdateManager.showNotes && notesInfo != null) {
        val info = notesInfo.info
        WaveActionSheet(
            onDismissRequest = { UpdateManager.dismissNotes() },
            title = "发现新版本 ${info.latestVersion}",
            confirmLabel = "下载并安装",
            onConfirm = { UpdateManager.startDownload(context, info) },
            dismissLabel = "稍后",
        ) {
            val sizeText = if (info.apkSize > 0) {
                String.format(Locale.US, "安装包 %.1f MB", info.apkSize / 1048576.0)
            } else {
                "未找到 APK 附件"
            }
            Text(sizeText, color = cs.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text(info.body.ifBlank { "前往发布页查看更新内容。" })
        }
    }
}
