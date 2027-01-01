package com.freqgen.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaveSheet(
    title: String,
    onDismiss: () -> Unit,
    layout: AppLayout = rememberAppLayout(),
    spacing: Dp = 8.dp,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val canDismiss by rememberUpdatedState(dismissEnabled)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || canDismiss },
        ),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        WavePageFrame(
            title = title,
            layout = layout,
            navigation = { WaveIconButton("关闭", onDismiss, enabled = dismissEnabled) { CloseGlyph() } },
        ) { headerHeight ->
            WaveScrollingContent(layout, headerHeight, bottomPadding = 20.dp, spacing = spacing, content = content)
        }
    }
}

@Composable
fun WaveActionSheet(
    onDismissRequest: () -> Unit,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String = "取消",
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    WaveSheet(title, onDismissRequest, dismissEnabled = dismissEnabled) {
        WaveCard(verticalPadding = 12.dp, spacing = 8.dp, content = content)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            WaveTextButton(onClick = onDismissRequest, enabled = dismissEnabled) { Text(dismissLabel) }
            WaveButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel) }
        }
    }
}
