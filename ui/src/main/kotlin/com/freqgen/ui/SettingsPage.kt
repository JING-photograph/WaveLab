package com.freqgen.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsPage(
    title: String,
    layout: AppLayout,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = MaterialTheme.colorScheme.surfaceContainerLow
    var headerHeight by remember { mutableStateOf(72.dp) }
    Scaffold(containerColor = backdrop, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = layout.singleColumnMaxWidth).fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.horizontalPadding)
                    .padding(top = headerHeight)
                    .padding(bottom = 24.dp),
                content = content,
            )
            GradientHeader(
                title = title,
                layout = layout,
                onHeightChanged = { headerHeight = it },
                navigation = { RoundPageButton("返回", onBack) { BackArrowGlyph() } },
            )
        }
    }
}
