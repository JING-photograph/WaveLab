package com.freqgen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Standard top bar used by every page and sheet: the page background fades out
 * below the title instead of a solid gray strip, so cards scrolling underneath
 * are never hard-clipped (and their shadows keep fading naturally).
 */
@Composable
fun GradientHeader(
    title: String,
    layout: AppLayout,
    onHeightChanged: (Dp) -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = layout.pageMaxWidth,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val backdrop = colors.surfaceContainerLow
    val density = LocalDensity.current
    val headerWidth = maxWidth
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to backdrop,
                    0.55f to backdrop,
                    1f to backdrop.copy(alpha = 0f),
                )
            )
            .onSizeChanged { onHeightChanged(with(density) { it.height.toDp() }) },
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            Modifier.widthIn(max = headerWidth).fillMaxWidth()
.padding(horizontal = layout.pageHorizontalPadding(this.maxWidth))
                .padding(top = 8.dp, bottom = 16.dp)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigation != null) {
                navigation()
                Spacer(Modifier.width(12.dp))
            }
            Text(
                title,
                Modifier.weight(1f),
                color = colors.onBackground,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
        }
    }
}
