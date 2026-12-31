package com.freqgen.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WaveSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minItemHeight: Dp = 0.dp,
    iconContent: (@Composable (index: Int, containerColor: Color) -> Unit)? = null,
) {
    val colors = ToggleButtonDefaults.colors()
    val contentPadding = if (iconContent == null) {
        ToggleButtonDefaults.contentPaddingFor(ToggleButtonDefaults.size, hasStartIcon = false)
    } else {
        PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    }

    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, label ->
            val checked = selectedIndex == index
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(index) },
                modifier = Modifier.weight(1f).heightIn(min = minItemHeight),
                shapes = when {
                    options.size == 1 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = colors,
                contentPadding = contentPadding,
            ) {
                if (iconContent == null) {
                    Text(label)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val containerColor = if (checked) colors.checkedContainerColor else colors.containerColor
                        iconContent(index, containerColor)
                        Spacer(Modifier.height(2.dp))
                        Text(label)
                    }
                }
            }
        }
    }
}
