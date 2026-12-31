package com.freqgen.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.freqgen.dsp.*
import com.freqgen.ui.Choice
import kotlin.math.round

internal val waveNames = listOf("正弦波", "白噪声", "方波", "三角波", "锯齿波", "粉红噪声", "扫频")
internal val routeNames = listOf("双路联动", "仅左声道", "仅右声道", "左右反相", "相位差", "独立输出")

@Composable
internal fun SweepDialog(initial: Sweep, dismiss: () -> Unit, apply: (Sweep) -> Unit) {
    var start by remember { mutableStateOf(initial.start.toString()) }
    var end by remember { mutableStateOf(initial.end.toString()) }
    var duration by remember { mutableStateOf(initial.ms.toString()) }
    var repeats by remember { mutableStateOf(initial.repeats.toString()) }
    var gap by remember { mutableStateOf(initial.gapMs.toString()) }
    var logarithmic by remember { mutableStateOf(initial.logarithmic) }
    var direction by remember { mutableStateOf(initial.direction) }
    val valid = runCatching {
        Sweep(start.toDouble(), end.toDouble(), duration.toLong(), logarithmic, direction,
            repeats.toInt(), gap.toLong())
    }.getOrNull()
    AlertDialog(onDismissRequest = dismiss, title = { Text("扫频参数") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val directions = listOf("正向", "反向", "往返")
                Choice(directions[direction.ordinal], directions) { direction = Direction.entries[it] }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (logarithmic) "对数扫频" else "线性扫频", Modifier.weight(1f))
                    Switch(logarithmic, { logarithmic = it })
                }
                NumberBox("起点 Hz", start) { start = it }
                NumberBox("终点 Hz", end) { end = it }
                NumberBox("单程 ms", duration) { duration = it }
                NumberBox("次数 · 0 无限", repeats) { repeats = it }
                NumberBox("间隔 ms", gap) { gap = it }
                if (valid == null) Text("频率 1–20000 Hz，单程 1–3600000 ms，次数 0–10000，间隔 0–3600000 ms")
            }
        },
        confirmButton = {
            TextButton({ valid?.let(apply) }, enabled = valid != null) { Text("应用") }
        },
        dismissButton = { TextButton(dismiss) { Text("取消") } })
}

@Composable
private fun NumberBox(title: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, label = { Text(title) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
