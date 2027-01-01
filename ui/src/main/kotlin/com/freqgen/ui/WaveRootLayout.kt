package com.freqgen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp

@Composable
fun WaveRootLayout(
    selected: WaveDestination?,
    onSelect: (WaveDestination) -> Unit,
    content: @Composable () -> Unit,
) {
    if (selected == null) {
        content()
        return
    }
    val backdrop = MaterialTheme.colorScheme.surfaceContainerLow
    Column(
        Modifier.fillMaxSize().background(backdrop)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    ) {
        val body = Modifier.weight(1f).fillMaxWidth()
        val settingsBody = if (selected == WaveDestination.Settings) {
            body.layout { measurable, constraints ->
                val overlap = 12.dp.roundToPx()
                val placeable = measurable.measure(
                    constraints.copy(minHeight = constraints.minHeight + overlap, maxHeight = constraints.maxHeight + overlap),
                )
                layout(placeable.width, placeable.height - overlap) { placeable.placeRelative(0, 0) }
            }
        } else body
        Box(settingsBody) {
            content()
            if (selected == WaveDestination.Settings) {
                Box(
Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp)
                        .background(Brush.verticalGradient(listOf(backdrop.copy(alpha = 0f), backdrop))),
                )
            }
        }
        Box(
            Modifier.fillMaxWidth()

                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            WaveBackdrop(backdrop) {
                WaveFloatingNavigation(selected, onSelect, Modifier.widthIn(max = 480.dp).fillMaxWidth())
            }
        }
    }
}
