package com.freqgen.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.freqgen.dsp.Direction
import com.freqgen.dsp.Sweep
import com.freqgen.ui.AppShapes
import com.freqgen.ui.CloseGlyph
import com.freqgen.ui.GeneratorCard
import com.freqgen.ui.GradientHeader
import com.freqgen.ui.OptionCard
import com.freqgen.ui.RoundPageButton
import com.freqgen.ui.rememberAppLayout

internal val waveNames = listOf("正弦波", "白噪声", "方波", "三角波", "锯齿波", "粉红噪声", "扫频")
internal val routeNames = listOf("双路联动", "仅左声道", "仅右声道", "左右反相", "相位差", "独立输出")

@OptIn(ExperimentalMaterial3Api::class)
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
    val layout = rememberAppLayout()
    var headerHeight by remember { mutableStateOf(72.dp) }

    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.horizontalPadding)
                    .padding(top = headerHeight)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OptionCard(
                    title = "方向",
                    options = listOf("正向", "反向", "往返"),
                    selectedIndex = direction.ordinal,
                ) { direction = Direction.entries[it] }
                OptionCard(
                    title = "扫频方式",
                    options = listOf("线性", "对数"),
                    selectedIndex = if (logarithmic) 1 else 0,
                ) { logarithmic = it == 1 }
                GeneratorCard(verticalPadding = 12.dp) {
                    Text(
                        "范围与时间",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    SweepField("起点 Hz", start) { start = it }
                    SweepField("终点 Hz", end) { end = it }
                    SweepField("单程 ms", duration) { duration = it }
                    SweepField("次数（0 无限）", repeats) { repeats = it }
                    SweepField("间隔 ms", gap) { gap = it }
                }
                if (valid == null) {
                    Text(
                        "频率 1-20000 Hz，单程 1-3600000 ms，次数 0-10000，间隔 0-3600000 ms",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(
                    onClick = { valid?.let(apply) },
                    enabled = valid != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = AppShapes.button,
                ) {
                    Text(
                        "应用",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            GradientHeader(
                title = "扫频参数",
                layout = layout,
                onHeightChanged = { headerHeight = it },
                navigation = { RoundPageButton("关闭", dismiss) { CloseGlyph() } },
            )
        }
    }
}

@Composable
private fun SweepField(title: String, value: String, change: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        BasicTextField(
            value = value,
            onValueChange = change,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(120.dp),
            decorationBox = { innerTextField ->
                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        innerTextField()
                    }
                    Box(
                        Modifier.fillMaxWidth().height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            },
        )
    }
}
