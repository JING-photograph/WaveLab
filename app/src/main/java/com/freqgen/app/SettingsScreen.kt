@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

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
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
            ) { Text("← 返回") }
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
            )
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
                        subtitle = "应用在前台时保持屏幕点亮",
                        checked = keepAwake,
                        onChange = onKeepAwakeChange,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "明暗主题",
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    val labels = listOf("跟随系统", "浅色", "深色")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        labels.forEachIndexed { i, label ->
                            SegmentedButton(
                                selected = theme == i,
                                onClick = { onThemeChange(i) },
                                shape = SegmentedButtonDefaults.itemShape(index = i, count = labels.size),
                                icon = {},
                            ) {
                                Text(label, fontSize = 13.sp)
                            }
                        }
                    }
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
                        subtitle = "切到后台或锁屏后继续输出，通知栏可停止",
                        checked = backgroundPlay,
                        onChange = onBackgroundPlayChange,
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
                            onClick = {
                                checking = true
                                result = null
                                UpdateChecker.check { r ->
                                    checking = false
                                    result = r
                                    if (r is UpdateResult.Available) updateInfo = r.info
                                }
                            },
                            enabled = !checking,
                        ) {
                            Text(if (checking) "检查中…" else "检查更新")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val text = when (val r = result) {
                        null -> "关联 GitHub 仓库后可检查最新 Release"
                        UpdateResult.NoSource -> "未配置更新源：在 UpdateChecker.kt 填入 owner/repo"
                        UpdateResult.UpToDate -> "已是最新版本"
                        is UpdateResult.Available -> "发现新版本 v${r.info.latestVersion}"
                        is UpdateResult.Failed -> "检查失败：${r.message}"
                    }
                    Text(
                        text = text,
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text("发现新版本 ${info.latestVersion}") },
            text = { Text(info.body.ifBlank { "前往发布页查看更新内容。" }) },
            confirmButton = {
                TextButton(onClick = {
                    updateInfo = null
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }) { Text("打开发布页") }
            },
            dismissButton = {
                TextButton(onClick = { updateInfo = null }) { Text("稍后") }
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
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
