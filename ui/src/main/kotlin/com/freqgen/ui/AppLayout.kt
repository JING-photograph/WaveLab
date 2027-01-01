package com.freqgen.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * App-wide responsive layout decision, computed once at the top of the
 * composition tree so screens only consume the result and never re-implement
 * their own breakpoints.
 */
data class AppLayout(
    /** Landscape-style two-pane layout (large width and wider than tall). */
    val twoPane: Boolean,
    /** Max content width of the centred single-column layout. */
    val singleColumnMaxWidth: Dp,
    /** Horizontal padding used by screens. */
    val horizontalPadding: Dp,
    /** Gap between the two panes of the wide layout. */
    val columnGap: Dp,
    /** Max width of the bottom primary action bar. */
    val controlMaxWidth: Dp,
    val sectionSpacing: Dp,
) {
    val pageMaxWidth: Dp get() = if (twoPane) 1100.dp else singleColumnMaxWidth

    fun pageHorizontalPadding(width: Dp): Dp = if (width < 360.dp) 12.dp else horizontalPadding
}

private val TWO_PANE_MIN_WIDTH = 600.dp
private val SINGLE_COLUMN_MAX = 560.dp

@Composable
fun rememberAppLayout(): AppLayout {
    val configuration = LocalConfiguration.current
    val width = configuration.screenWidthDp.dp
    val height = configuration.screenHeightDp.dp
    return remember(width, height) {
        val twoPane = width >= TWO_PANE_MIN_WIDTH || (width >= 520.dp && width > height * 1.5f)
        AppLayout(
            twoPane = twoPane,
            singleColumnMaxWidth = SINGLE_COLUMN_MAX,
            horizontalPadding = if (twoPane) 24.dp else 20.dp,
            columnGap = 24.dp,
            controlMaxWidth = 480.dp,
            sectionSpacing = if (height < 700.dp) 6.dp else 8.dp,
        )
    }
}
