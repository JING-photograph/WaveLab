package com.freqgen.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A full page with a shared background and title. Content can place its own floating actions. */
@Composable
fun WavePage(
    title: String,
    layout: AppLayout,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    headerMaxWidth: BoxWithConstraintsScope.() -> Dp = { layout.pageMaxWidth },
    content: @Composable BoxWithConstraintsScope.(headerHeight: Dp) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        WavePageFrame(
            title, layout, Modifier.fillMaxSize().padding(padding),
            navigation, actions, headerMaxWidth, content,
        )
    }
}

@Composable
internal fun WavePageFrame(
    title: String,
    layout: AppLayout,
    modifier: Modifier = Modifier,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    headerMaxWidth: BoxWithConstraintsScope.() -> Dp = { layout.pageMaxWidth },
    content: @Composable BoxWithConstraintsScope.(headerHeight: Dp) -> Unit,
) {
    var headerHeight by remember { mutableStateOf(72.dp) }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        WaveBackdrop(MaterialTheme.colorScheme.surfaceContainerLow) {
            content(headerHeight)
            GradientHeader(
                title = title,
                layout = layout,
                onHeightChanged = { headerHeight = it },
                maxWidth = headerMaxWidth(),
                navigation = navigation,
                actions = actions,
            )
        }
    }
}

@Composable
internal fun WaveScrollingContent(
    layout: AppLayout,
    headerHeight: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    spacing: Dp = 0.dp,
    contentWidth: Dp = layout.singleColumnMaxWidth,
    horizontalPadding: Dp = layout.horizontalPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.widthIn(max = contentWidth)
            .then(modifier)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding)
            .padding(top = headerHeight, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}
