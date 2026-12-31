package com.freqgen.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.freqgen.audio.AudioEngine
import com.freqgen.ui.WaveButton
import com.freqgen.ui.WaveCard
import com.freqgen.ui.WaveNumberField
import com.freqgen.ui.WavePresetButtons
import com.freqgen.ui.WaveSheet
import java.util.Locale

@Composable
internal fun FreqInputDialog(
    current: Double,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var input by remember { mutableStateOf(String.format(Locale.US, "%.1f", current)) }
    val steps = listOf(-100.0, -10.0, 10.0, 100.0)
    val valid = input.toDoubleOrNull()?.let { it in AudioEngine.MIN_FREQ..AudioEngine.MAX_FREQ } == true

    WaveSheet(title = "设置频率", onDismiss = onDismiss) {
        WaveCard(verticalPadding = 12.dp, spacing = 8.dp) {
            WaveNumberField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                supportingText = "范围 1 ~ 20000 Hz",
            )
            WavePresetButtons(steps.map(::stepLabel)) { index ->
                val base = input.toDoubleOrNull() ?: current
                val frequency = (base + steps[index]).coerceIn(AudioEngine.MIN_FREQ, AudioEngine.MAX_FREQ)
                input = String.format(Locale.US, "%.1f", frequency)
            }
        }
        WaveButton(
            onClick = { onConfirm(input) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = valid,
        ) {
            Text("确定")
        }
    }
}
