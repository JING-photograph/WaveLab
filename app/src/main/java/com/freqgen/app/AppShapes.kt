package com.freqgen.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Centralised corner radii so every surface uses the same soft, rounded look. */
object AppShapes {
    val panel: Shape = RoundedCornerShape(28.dp)
    val card: Shape = RoundedCornerShape(28.dp)
    val button: Shape = RoundedCornerShape(28.dp)
    val segmentedTrack: Shape = RoundedCornerShape(28.dp)
    val segmentedItem: Shape = RoundedCornerShape(24.dp)
    val input: Shape = RoundedCornerShape(24.dp)
    val stepButton: Shape = RoundedCornerShape(20.dp)
    val iconTile: Shape = RoundedCornerShape(16.dp)
    val row: Shape = RoundedCornerShape(16.dp)
    val freqLabel: Shape = RoundedCornerShape(20.dp)
}
