package com.freqgen.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val waveNames = listOf("正弦波", "白噪声", "方波", "三角波", "锯齿波", "粉红噪声", "扫频")
internal val routeNames = listOf("双路联动", "仅左声道", "仅右声道", "左右反相", "相位差", "独立输出")

/** A standalone white section with a title and always-visible single-choice options. */
@Composable
fun OptionCard(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    WaveCard(verticalPadding = 12.dp) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Column(Modifier.fillMaxWidth().padding(top = 4.dp).selectableGroup()) {
            WaveChoiceList(options, selectedIndex, enabled, rowHeight = 48.dp, onSelect = onSelect)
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
        Text(frequency, Modifier.clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClickLabel = "输入频率",
            onClick = onOpenDialog,
        )
            .heightIn(min = 48.dp).wrapContentHeight(),
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal,
            style = MaterialTheme.typography.headlineLarge)
        WaveSlider(position, onSlide)
        WavePresetButtons(presets, onPreset)
    }
}

@Composable
fun ParameterSlider(
    title: String, value: Double, range: ClosedFloatingPointRange<Float>, label: String,
    change: (Double) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Text(label, fontFamily = FontFamily.Monospace)
    }
    WaveSlider(value.toFloat(), { change(it.toDouble()) }, valueRange = range)
}

@Composable
fun generatorControlFill() = with(MaterialTheme.colorScheme) {
    if (surface.luminance() < 0.5f) surfaceContainerHigh else surfaceContainer
}

@Composable
fun WaveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = scheme.onSurface,
            activeTrackColor = scheme.outline,
            inactiveTrackColor = generatorControlFill(),
            disabledThumbColor = scheme.outline,
            disabledActiveTrackColor = scheme.outlineVariant,
            disabledInactiveTrackColor = generatorControlFill(),
        ),
    )
}
