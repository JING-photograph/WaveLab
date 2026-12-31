package com.freqgen.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

internal val waveNames = listOf("正弦波", "白噪声", "方波", "三角波", "锯齿波", "粉红噪声", "扫频")
internal val routeNames = listOf("双路联动", "仅左声道", "仅右声道", "左右反相", "相位差", "独立输出")

@Composable
fun ParameterChoice(
    title: String,
    value: String,
    options: List<String>,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(enabled = enabled, role = Role.Button) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                Modifier.weight(1f),
                fontWeight = FontWeight.Medium,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
            )
            Text(
                if (expanded) "$value ▴" else "$value ▾",
                fontFamily = FontFamily.Monospace,
                color = if (enabled) colors.primary else colors.onSurfaceVariant,
            )
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                options.forEachIndexed { index, name ->
                    val selected = name == value
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected, role = Role.RadioButton, onClick = {
                                expanded = false
                                onSelect(index)
                            }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, Modifier.weight(1f))
                        RadioButton(selected, onClick = null)
                    }
                    if (index != options.lastIndex) HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun Choice(label: String, options: List<String>, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text("$label ▾") }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { i, name ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    expanded = false
                    onSelect(i)
                })
            }
        }
    }
}

@Composable
fun FrequencySection(
    frequency: String,
    position: Float,
    presets: List<String>,
    onSlide: (Float) -> Unit,
    onPreset: (Int) -> Unit,
    onOpenDialog: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(frequency, Modifier.clickable(role = Role.Button, onClickLabel = "输入频率", onClick = onOpenDialog)
            .heightIn(min = 48.dp).wrapContentHeight(),
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.headlineLarge)
        Slider(position, onSlide, colors = generatorSliderColors())
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val rows = if (maxWidth < 286.dp || LocalDensity.current.fontScale > 1.2f) 2 else 1
            val columns = (presets.size + rows - 1) / rows
            if (columns > 0) {
                Column {
                    presets.withIndex().chunked(columns).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for ((index, label) in group) {
                                OutlinedButton(
                                    { onPreset(index) }, Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 2.dp),
                                ) { Text(label, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParameterSlider(
    title: String, value: Double, range: ClosedFloatingPointRange<Float>, label: String,
    change: (Double) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Text(label, fontFamily = FontFamily.Monospace)
    }
    Slider(value.toFloat(), { change(it.toDouble()) }, valueRange = range,
        colors = generatorSliderColors())
}

@Composable
fun generatorControlFill() = with(MaterialTheme.colorScheme) {
    if (surface.luminance() < 0.5f) surfaceContainerHigh else surfaceContainer
}

@Composable
private fun generatorSliderColors() = SliderDefaults.colors(
    inactiveTrackColor = generatorControlFill(),
    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
)
