package com.freqgen.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Shared single-choice bottom sheet used by every option picker in the app. */
@Composable
fun ChoiceSheet(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    WaveSheet(title, onDismiss, spacing = 0.dp) {
        WaveCard(verticalPadding = 4.dp) {
            WaveChoiceList(options, selectedIndex, rowHeight = 52.dp, onSelect = onSelect)
        }
    }
}
