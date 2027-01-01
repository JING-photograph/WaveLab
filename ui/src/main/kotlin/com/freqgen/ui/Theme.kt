@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode

private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node() {}

    override fun hashCode(): Int = 0

    override fun equals(other: Any?): Boolean = other === this
}

val DarkColors = darkColorScheme(
    primary = Color(0xFF8BBCFF),
    onPrimary = Color(0xFF091E3A),
    primaryContainer = Color(0xFF28476E),
    onPrimaryContainer = Color(0xFFD6E7FF),
    secondary = Color(0xFF9CB9E1),
    onSecondary = Color(0xFF10233C),
    secondaryContainer = Color(0xFF354763),
    onSecondaryContainer = Color(0xFFD6E4F8),
    tertiary = Color(0xFF9BD0FF),
    onTertiary = Color(0xFF003353),
    background = Color(0xFF101620),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF222B3A),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF161F2D),
    onSurfaceVariant = Color(0xFFBAC6D7),
    outline = Color(0xFF62728A),
    outlineVariant = Color(0xFF3B485B),
    surfaceContainerLowest = Color(0xFF0A0D11),
    surfaceContainerLow = Color(0xFF101620),
    surfaceContainer = Color(0xFF161F2D),
    surfaceContainerHigh = Color(0xFF303C4F),
    surfaceContainerHighest = Color(0xFF394961),
    error = Color(0xFFFF5252),
    onError = Color(0xFF3A0000),
    errorContainer = Color(0xFF5C1717),
    onErrorContainer = Color(0xFFFFDAD6),
)

val LightColors = lightColorScheme(
    primary = Color(0xFF0065DB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E8FF),
    onPrimaryContainer = Color(0xFF001F26),
    secondary = Color(0xFF4A727C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE7F0),
    onSecondaryContainer = Color(0xFF051F26),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF14181D),
    surface = Color(0xFFFFFEFF),
    onSurface = Color(0xFF14181D),
    surfaceVariant = Color(0xFFE3E8EE),
    onSurfaceVariant = Color(0xFF48525C),
    outline = Color(0xFF7A8691),
    outlineVariant = Color(0xFFC5CDD6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0EFF3),
    surfaceContainer = Color(0xFFEAEFF3),
    surfaceContainerHigh = Color(0xFFE4EAEF),
    surfaceContainerHighest = Color(0xFFDDE4EA),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun FreqGenTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = if (dark) DarkColors else LightColors,
    ) {
        CompositionLocalProvider(
            LocalIndication provides NoIndication,
            LocalRippleConfiguration provides RippleConfiguration(color = Color.Transparent),
            content = content,
        )
    }
}
