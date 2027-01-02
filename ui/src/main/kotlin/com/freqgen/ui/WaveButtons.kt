package com.freqgen.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight

@Composable
fun WavePrimaryAction(
    label: String,
    layout: AppLayout,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    onButtonModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    WaveButton(
        onClick = onClick,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = layout.sectionSpacing)
            .widthIn(max = layout.controlMaxWidth).fillMaxWidth().heightIn(min = 50.dp)
            .then(onButtonModifier),
        enabled = enabled,
        colors = if (active) ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
            else ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun WaveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AppShapes.button,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = if (enabled) modifier.waveSurfaceShadow(shape, colors.containerColor) else modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        content = content,
    )
}

@Composable
fun WaveSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    WaveButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (colors.surface.luminance() > 0.5f) Color.White else generatorControlFill(),
            contentColor = colors.onSurface,
        ),
        content = content,
    )
}

@Composable
fun WaveTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.button,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = generatorControlFill(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
    FilledTonalButton(
        onClick = onClick,
        modifier = if (enabled) modifier.waveSurfaceShadow(shape, colors.containerColor) else modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = null,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun WaveTextButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(onClick = onClick, enabled = enabled, contentPadding = contentPadding, content = content)
}

@Composable
fun WavePresetButtons(labels: List<String>, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val rows = if (maxWidth < 286.dp || LocalDensity.current.fontScale > 1.2f) 2 else 1
        val columns = (labels.size + rows - 1) / rows
        if (columns > 0) {
            Column {
                labels.withIndex().chunked(columns).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for ((index, label) in group) {
                            WaveTonalButton(
                                { onSelect(index) }, Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) { Text(label, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}
