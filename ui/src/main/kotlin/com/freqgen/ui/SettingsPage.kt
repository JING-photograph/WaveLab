package com.freqgen.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsPage(
    title: String,
    layout: AppLayout,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    WavePage(
        title = title,
        layout = layout,
        navigation = { WaveIconButton("返回", onBack) { BackArrowGlyph() } },
    ) { headerHeight ->
        WaveScrollingContent(
            layout, headerHeight, bottomPadding = 24.dp,
            modifier = Modifier.fillMaxHeight(),
            content = content,
        )
    }
}
