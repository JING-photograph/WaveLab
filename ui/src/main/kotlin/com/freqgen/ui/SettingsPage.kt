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
    onBack: (() -> Unit)?,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    WavePage(
        title = title,
        layout = layout,
        navigation = onBack?.let { back -> { WaveIconButton("返回", back) { BackArrowGlyph() } } },
        actions = actions,
    ) { headerHeight ->
        WaveScrollingContent(
            layout, headerHeight, bottomPadding = if (onBack == null) 42.dp else 24.dp,
            modifier = Modifier.fillMaxHeight(),
            contentWidth = layout.pageMaxWidth,
            horizontalPadding = layout.pageHorizontalPadding(maxWidth),
            content = content,
        )
    }
}
