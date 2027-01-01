@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GeneratorHome(
    layout: AppLayout,

    active: Boolean,
    canToggle: Boolean,
    routeLabel: String,
    routes: List<String>,
    onRoute: (Int) -> Unit,
    onToggle: () -> Unit,
    waveformLabel: String,
    waveforms: List<String>,
    onWaveform: (Int) -> Unit,
    signal: @Composable ColumnScope.(Dp) -> Unit,
    parameters: @Composable ColumnScope.() -> Unit,
    onOpenPresets: () -> Unit,
    advanced: @Composable ColumnScope.() -> Unit,
) {
    var choosingWaveform by remember { mutableStateOf(false) }
    var showingAdvanced by remember { mutableStateOf(false) }
    WavePage(
        title = "信号发生器",
        layout = layout,
        actions = {
            WaveIconButton("波形选择，当前为$waveformLabel", { choosingWaveform = true }) {
                SineGlyph(Modifier.size(24.dp))
            }
        },
    ) { headerHeight ->
        val density = LocalDensity.current
        var buttonHeight by remember { mutableStateOf(50.dp) }
        val buttonBottom = layout.sectionSpacing
        val twoPane = layout.twoPane
        val largeText = LocalDensity.current.fontScale > 1.2f
        val actionArea = buttonHeight + buttonBottom
        val compact = maxHeight - actionArea < 618.dp || largeText
        val gap = layout.sectionSpacing
        val contentBottom = actionArea + gap
        val contentHeight = (maxHeight - contentBottom).coerceAtLeast(0.dp)
        val minimumWaveHeight = when {
            twoPane -> (contentHeight * 0.28f).coerceIn(56.dp, 210.dp)
            largeText -> 54.dp
            else -> 48.dp
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = layout.pageHorizontalPadding(maxWidth)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(headerHeight))
            val configuration: @Composable () -> Unit = {
                WaveCardSurface {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                        WaveNavigationRow("更多参数") { showingAdvanced = true }
                    }
                }
            }
            val signalCard: @Composable (Dp) -> Unit = { waveHeight ->
                WaveCard(verticalPadding = 16.dp, spacing = 8.dp) {

                    signal(waveHeight)
                }
            }
            if (twoPane) {
                Row(Modifier.weight(1f).widthIn(max = layout.pageMaxWidth).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(layout.columnGap)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = contentBottom),
                        verticalArrangement = Arrangement.spacedBy(gap)) {
                        signalCard(minimumWaveHeight)
                        configuration()
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = contentBottom)) {
                        WaveCard(content = parameters)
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
                        WaveCard(content = parameters)
                        configuration()
                    }
                }
            }
        }
        WavePrimaryAction(
            label = if (active) "停止输出" else "▶  开始输出",
            layout = layout,
            onClick = onToggle,
            modifier = Modifier.align(Alignment.BottomCenter),
            active = active,
            enabled = canToggle,
            onButtonModifier = Modifier.onSizeChanged { buttonHeight = with(density) { it.height.toDp() } },
        )
    }
    if (choosingWaveform) {
        ChoiceSheet(
            title = "波形选择",
            options = waveforms,
            selectedIndex = waveforms.indexOf(waveformLabel),
            onSelect = { index ->
                onWaveform(index)
                choosingWaveform = false
            },
            onDismiss = { choosingWaveform = false },
        )
    }
    if (showingAdvanced) {
        WaveSheet(title = "更多参数", onDismiss = { showingAdvanced = false }, layout = layout) {
            WaveCard {
                WaveNavigationRow("信号预设") {
                    showingAdvanced = false
                    onOpenPresets()
                }
            }
            OptionCard(
                title = "声道模式",
                options = routes,
                selectedIndex = routes.indexOf(routeLabel),
                onSelect = onRoute,
            )
            advanced()
        }
    }
}
