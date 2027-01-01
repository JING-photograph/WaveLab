@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

private val LocalWaveBackdrop = compositionLocalOf { Color.Unspecified }

@Composable
internal fun WaveBackdrop(color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalWaveBackdrop provides color, content = content)
}

@Composable
fun WaveCardSurface(
    modifier: Modifier = Modifier,
    surface: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.waveSurfaceShadow(
            shape = AppShapes.card,
            containerColor = surface,
        ),
        shape = AppShapes.card,
        color = surface,
    ) {
        WaveBackdrop(surface, content)
    }
}

@Composable
fun WaveCard(
    verticalPadding: Dp = 8.dp,
    spacing: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val activation = if (onClick == null) null else remember { MutableInteractionSource() }
    val pressed = activation?.collectIsPressedAsState()?.value == true
    val modifier = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = activation,
        indication = null,
        onClick = onClick,
    )
    val surface = if (pressed) lerp(colors.surface, colors.onSurface, 0.08f) else colors.surface
    WaveCardSurface(modifier, surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
fun Modifier.wavePlotSurface(): Modifier =
    clip(AppShapes.panel).background(MaterialTheme.colorScheme.surfaceContainer)

@Composable
fun WaveIconButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tonal: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val containerColor = if (tonal) generatorControlFill() else MaterialTheme.colorScheme.surface
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).waveSurfaceShadow(CircleShape, containerColor).semantics { contentDescription = label },
        shape = CircleShape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

private fun waveShadowColor(container: Color, backdrop: Color): Color {
    val brightness = backdrop.luminance()
    // On very dark surfaces, a bright tint can otherwise turn the shadow into a glow.
    val deepBackdropWeight = ((0.02f - brightness) / 0.02f).coerceIn(0f, 1f)
    val tint = lerp(backdrop, container, 0.32f * (1f - deepBackdropWeight))
    val lightBackdropWeight = (brightness / 0.65f).coerceIn(0f, 1f)
    val darkening = 0.08f + (0.04f + (1f - brightness) * 0.28f) * lightBackdropWeight + 0.45f * deepBackdropWeight
    val opacity = 0.12f + (0.05f + (1f - brightness) * 0.24f) * lightBackdropWeight + 0.22f * deepBackdropWeight
    return lerp(tint, Color.Black, darkening).copy(alpha = opacity)
}

@Composable
internal fun Modifier.waveSurfaceShadow(
    shape: Shape,
    containerColor: Color,
    backdrop: Color = LocalWaveBackdrop.current.takeOrElse { MaterialTheme.colorScheme.surface },
    radius: Dp = 8.dp,
    verticalOffset: Dp = 3.dp,
): Modifier = dropShadow(
    shape = shape,
    shadow = Shadow(
        radius = radius,
        offset = DpOffset(0.dp, verticalOffset),
        color = waveShadowColor(containerColor, backdrop),
    ),
)
