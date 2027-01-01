package com.freqgen.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.github.alimsrepo.flowtab.BottomNavigation
import io.github.alimsrepo.flowtab.domain.model.NavColor
import io.github.alimsrepo.flowtab.domain.model.NavConfig
import io.github.alimsrepo.flowtab.domain.model.NavIndicator
import io.github.alimsrepo.flowtab.domain.model.NavItem

enum class WaveDestination(val label: String) {
    Generator("发生器"),
    Analyzer("分析仪"),
    Settings("设置"),
}

private val navigationItems = WaveDestination.entries.map { destination ->
    NavItem(destination.name, destination.label, navigationIcon(destination))
}

@Composable
fun WaveFloatingNavigation(
    selected: WaveDestination,
    onSelect: (WaveDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BottomNavigation(
        items = navigationItems,
        selectedId = selected.name,
        onItemSelected = { onSelect(WaveDestination.valueOf(it.id)) },
        modifier = modifier.waveSurfaceShadow(
            shape = CircleShape,
            containerColor = colors.surface,
            radius = 12.dp,
            verticalOffset = 4.dp,
        ),
        contentPadding = PaddingValues(0.dp),
        config = NavConfig(
            height = 54.dp,
            cornerRadius = 27.dp,
            maxWidth = 480.dp,
            iconsSize = 29.dp,
            showLabels = false,
            showBorder = false,
            enableBlur = false,
            blurIntensity = 1f,
            navColor = NavColor(
                backgroundColor = colors.surface,
                selectedIconColor = colors.primary,
                unSelectedIconColor = colors.onSurfaceVariant,
                selectedRippleColor = colors.surfaceContainerHighest.copy(alpha = 0.24f),
            ),
            navIndicator = NavIndicator.Ripple(indicatorPadding = 5.dp),
        ),
    )
}

private fun navigationIcon(destination: WaveDestination): ImageVector =
    ImageVector.Builder(destination.name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        ) {
            when (destination) {
                WaveDestination.Generator -> {
                    moveTo(2f, 12f)
                    curveTo(6f, 3f, 8f, 3f, 12f, 12f)
                    curveTo(16f, 21f, 18f, 21f, 22f, 12f)
                }
                WaveDestination.Analyzer -> {
                    moveTo(4f, 19f)
                    lineTo(4f, 12f)
                    moveTo(9f, 19f)
                    lineTo(9f, 5f)
                    moveTo(15f, 19f)
                    lineTo(15f, 9f)
                    moveTo(20f, 19f)
                    lineTo(20f, 14f)
                }
                WaveDestination.Settings -> {
                    moveTo(3f, 6f)
                    lineTo(8f, 6f)
                    moveTo(12f, 6f)
                    lineTo(21f, 6f)
                    moveTo(8f, 3.5f)
                    lineTo(8f, 8.5f)
                    moveTo(3f, 12f)
                    lineTo(14f, 12f)
                    moveTo(18f, 12f)
                    lineTo(21f, 12f)
                    moveTo(14f, 9.5f)
                    lineTo(14f, 14.5f)
                    moveTo(3f, 18f)
                    lineTo(7f, 18f)
                    moveTo(11f, 18f)
                    lineTo(21f, 18f)
                    moveTo(7f, 15.5f)
                    lineTo(7f, 20.5f)
                }
            }
        }
    }.build()
