@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.ui

import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity

internal val GeneratorCardShape = RoundedCornerShape(32.dp)

@Composable
fun GeneratorHome(
    layout: AppLayout,
    status: String,
    active: Boolean,
    canToggle: Boolean,
    routeLabel: String,
    routes: List<String>,
    onRoute: (Int) -> Unit,
    onSettings: () -> Unit,
    onToggle: () -> Unit,
    waveformLabel: String,
    waveforms: List<String>,
    onWaveform: (Int) -> Unit,
    signal: @Composable ColumnScope.(Dp) -> Unit,
    parameters: @Composable ColumnScope.() -> Unit,
    advanced: @Composable ColumnScope.() -> Unit,
) {
    var choosingWaveform by remember { mutableStateOf(false) }
    var choosingRoute by remember { mutableStateOf(false) }
    var showingAdvanced by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val density = LocalDensity.current
            var buttonHeight by remember { mutableStateOf(50.dp) }
            val buttonBottom = 10.dp
            val contentBottom = buttonHeight + buttonBottom + 14.dp
            val twoPane = maxWidth >= 600.dp || (maxWidth >= 520.dp && maxWidth > maxHeight * 1.5f)
            val largeText = LocalDensity.current.fontScale > 1.2f
            val contentHeight = (maxHeight - contentBottom).coerceAtLeast(0.dp)
            val compact = contentHeight < 610.dp || largeText
            val gap = if (compact) 6.dp else 8.dp
            val minimumWaveHeight = when {
                twoPane -> (contentHeight * 0.28f).coerceIn(56.dp, 210.dp)
                largeText -> 54.dp
                else -> 48.dp
            }
            Column(
                Modifier.fillMaxSize().padding(horizontal = if (maxWidth < 360.dp) 12.dp else layout.horizontalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.widthIn(max = if (twoPane) 1100.dp else layout.singleColumnMaxWidth).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("信号发生器", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold)
                    RoundPageButton("设置", onSettings) { SettingsGearGlyph() }
                }
                Spacer(Modifier.height(10.dp))
                val configuration: @Composable () -> Unit = {
                    Surface(modifier = Modifier.softCardShadow(), shape = GeneratorCardShape,
                        color = MaterialTheme.colorScheme.surface, border = darkCardBorder()) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                            ConfigRow("声道", routeLabel) { choosingRoute = true }
                            HorizontalDivider()
                            ConfigRow("更多参数", "") { showingAdvanced = true }
                        }
                    }
                }
                val signalCard: @Composable (Dp) -> Unit = { waveHeight ->
                    GeneratorCard(verticalPadding = 16.dp, spacing = 8.dp) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(
                                onClick = { choosingWaveform = true },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = generatorControlFill(),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                SineGlyph()
                                Spacer(Modifier.width(8.dp))
                                Text("$waveformLabel  ›", fontWeight = FontWeight.Medium)
                            }
                            Spacer(Modifier.width(8.dp).weight(1f))
                            StatusLabel(status, active)
                        }
                        signal(waveHeight)
                    }
                }
                if (twoPane) {
                    Row(Modifier.weight(1f).widthIn(max = 1100.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(layout.columnGap)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = contentBottom),
                            verticalArrangement = Arrangement.spacedBy(gap)) {
                            signalCard(minimumWaveHeight)
                            configuration()
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = contentBottom)) {
                            GeneratorCard(content = parameters)
                        }
                    }
                } else {
                    BoxWithConstraints(Modifier.weight(1f).widthIn(max = layout.singleColumnMaxWidth).fillMaxWidth()) {
                        val availableHeight = maxHeight
                        var fixedHeightPx by remember { mutableIntStateOf(0) }
                        val fixedHeight = with(density) { fixedHeightPx.toDp() }
                        val waveHeight = if (fixedHeightPx == 0) minimumWaveHeight else
                            (availableHeight - fixedHeight).coerceAtLeast(minimumWaveHeight)
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                                .onSizeChanged { size ->
                                    val wavePx = with(density) { waveHeight.roundToPx() }
                                    fixedHeightPx = (size.height - wavePx).coerceAtLeast(0)
                                }.padding(bottom = contentBottom),
                            verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            signalCard(waveHeight)
                            GeneratorCard(content = parameters)
                            configuration()
                        }
                    }
                }
            }
            OutputButton(
                active, canToggle, onToggle,
                Modifier.align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = buttonBottom)
                    .widthIn(max = layout.controlMaxWidth)
                    .onSizeChanged { buttonHeight = with(density) { it.height.toDp() } },
            )
        }
    }
    if (choosingWaveform || choosingRoute || showingAdvanced) {
        val choices = when {
            choosingWaveform -> waveforms
            choosingRoute -> routes
            else -> emptyList()
        }
        val selectedValue = if (choosingWaveform) waveformLabel else routeLabel
        val title = when {
            choosingWaveform -> "波形选择"
            choosingRoute -> "声道模式"
            else -> "更多参数"
        }
        val dismiss = {
            choosingWaveform = false
            choosingRoute = false
            showingAdvanced = false
        }
        ModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    FilledTonalIconButton(
                        onClick = dismiss,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = generatorControlFill(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "关闭" },
                    ) {
                        val color = LocalContentColor.current
                        Canvas(Modifier.size(18.dp)) {
                            val margin = 3.dp.toPx()
                            val stroke = 2.dp.toPx()
                            drawLine(color, Offset(margin, margin), Offset(size.width - margin, size.height - margin),
                                stroke, StrokeCap.Round)
                            drawLine(color, Offset(size.width - margin, margin), Offset(margin, size.height - margin),
                                stroke, StrokeCap.Round)
                        }
                    }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .then(if (choices.isNotEmpty()) Modifier.selectableGroup() else Modifier)) {
                    if (choices.isNotEmpty()) {
                        choices.forEachIndexed { index, name ->
                            val selected = name == selectedValue
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                    .selectable(selected, role = Role.RadioButton, onClick = {
                                        if (choosingWaveform) onWaveform(index) else onRoute(index)
                                        dismiss()
                                    }),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(name, Modifier.weight(1f))
                                RadioButton(selected, onClick = null)
                            }
                            if (index != choices.lastIndex) HorizontalDivider()
                        }
                    } else {
                        advanced()
                    }
                }
                Spacer(Modifier.height(if (choices.isEmpty()) 16.dp else 8.dp))
                OutputButton(active, canToggle, onToggle)
            }
        }
    }
}

@Composable
private fun GeneratorCard(
    verticalPadding: Dp = 8.dp,
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = Modifier.softCardShadow(), shape = GeneratorCardShape,
                        color = MaterialTheme.colorScheme.surface, border = darkCardBorder()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
private fun StatusLabel(status: String, active: Boolean) {
    Text(status, style = MaterialTheme.typography.labelMedium,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ConfigRow(label: String, value: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            if (value.isNotEmpty()) Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(" ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OutputButton(active: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = enabled,
        colors = if (active) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            else ButtonDefaults.buttonColors()) {
        Text(if (active) "停止输出" else "▶  开始输出", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun RoundPageButton(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

@Composable
fun Modifier.softCardShadow(): Modifier {
    if (MaterialTheme.colorScheme.surface.luminance() <= 0.5f) return this
    return dropShadow(
        shape = GeneratorCardShape,
        shadow = Shadow(radius = 12.dp, offset = DpOffset(0.dp, 5.dp), color = Color(0x160F172A)),
    )
}

@Composable
fun darkCardBorder(): BorderStroke? {
    val colors = MaterialTheme.colorScheme
    return if (colors.surface.luminance() < 0.5f) BorderStroke(1.dp, colors.outlineVariant) else null
}
