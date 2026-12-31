package com.freqgen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun SettingsPage(
    title: String,
    layout: AppLayout,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val backdrop = colors.surfaceContainerLow
    val density = LocalDensity.current
    var headerHeight by remember { mutableStateOf(56.dp) }
    Scaffold(containerColor = backdrop, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = layout.singleColumnMaxWidth).fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.horizontalPadding)
                    .padding(top = headerHeight + 16.dp),
                content = content,
            )
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().background(backdrop)
                        .onSizeChanged { headerHeight = with(density) { it.height.toDp() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.widthIn(max = layout.singleColumnMaxWidth).fillMaxWidth()
                            .padding(horizontal = layout.horizontalPadding).padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RoundPageButton("返回", onBack) { BackArrowGlyph() }
                        Spacer(Modifier.width(12.dp))
                        Text(title, Modifier.weight(1f), color = colors.onBackground,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.fillMaxWidth().height(16.dp).background(
                    Brush.verticalGradient(listOf(backdrop, backdrop.copy(alpha = 0f)))
                ))
            }
        }
    }
}
