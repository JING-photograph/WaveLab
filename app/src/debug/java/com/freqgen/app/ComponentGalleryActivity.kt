package com.freqgen.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.freqgen.ui.*

class ComponentGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var dark by remember { mutableStateOf(false) }
            var level by remember { mutableDoubleStateOf(-24.0) }
            var showDialog by remember { mutableStateOf(false) }
            var showSheet by remember { mutableStateOf(false) }
            FreqGenTheme(dark) {
                val layout = rememberAppLayout()
                SettingsPage("控件预览", layout, ::finish) {
                    WaveSectionTitle("主题和输入")
                    WaveCard(spacing = 8.dp) {
                        WaveSwitchRow("深色主题", dark, { dark = it }) { MoonGlyph(generatorControlFill()) }
                        ParameterSlider("电平", level, -90f..0f, "${level.toInt()} dBFS") { level = it }
                    }
                    Spacer(Modifier.height(16.dp))
                    WaveSectionTitle("按钮")
                    WaveCard(spacing = 8.dp) {
                        WaveButton({ showDialog = true }, Modifier.fillMaxWidth()) { Text("打开对话框") }
                        WaveTonalButton({ showSheet = true }, Modifier.fillMaxWidth()) { Text("打开底部面板") }
                        WaveButton({}, enabled = false) { Text("禁用按钮") }
                    }
                }
                if (showDialog) {
                    WaveDialog(
                        onDismissRequest = { showDialog = false },
                        title = { Text("对话框") },
                        text = { Text("用于校验标题、正文与操作按钮的间距。") },
                        confirmButton = { WaveTextButton({ showDialog = false }) { Text("确定") } },
                        dismissButton = { WaveTextButton({ showDialog = false }) { Text("取消") } },
                    )
                }
                if (showSheet) {
                    ChoiceSheet("选择主题", listOf("浅色", "深色"), if (dark) 1 else 0,
                        onDismiss = { showSheet = false },
                        onSelect = { dark = it == 1; showSheet = false })
                }
            }
        }
    }
}
