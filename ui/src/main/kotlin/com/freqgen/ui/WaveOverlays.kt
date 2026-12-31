package com.freqgen.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaveSheet(
    title: String,
    onDismiss: () -> Unit,
    layout: AppLayout = rememberAppLayout(),
    spacing: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        WavePageFrame(
            title = title,
            layout = layout,
            navigation = { WaveIconButton("关闭", onDismiss) { CloseGlyph() } },
        ) { headerHeight ->
            WaveScrollingContent(layout, headerHeight, bottomPadding = 20.dp, spacing = spacing, content = content)
        }
    }
}

@Composable
fun WaveDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        shape = AppShapes.panel,
    )
}
