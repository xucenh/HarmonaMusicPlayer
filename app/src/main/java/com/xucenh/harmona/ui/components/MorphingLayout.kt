package com.xucenh.harmona.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

internal fun lerpRect(start: Rect, stop: Rect, fraction: Float): Rect = Rect(
    left = start.left + (stop.left - start.left) * fraction,
    top = start.top + (stop.top - start.top) * fraction,
    right = start.right + (stop.right - start.right) * fraction,
    bottom = start.bottom + (stop.bottom - start.bottom) * fraction,
)

/**
 * Measures the child at the animated [rect] and places it there, while the wrapper itself keeps
 * the root bounds so placements are in root coordinates. Reads the rect only during measure/
 * placement, so per-frame animation does not recompose.
 */
internal fun Modifier.animatedBounds(
    rootWidth: Int,
    rootHeight: Int,
    rect: () -> Rect,
): Modifier = layout { measurable, _ ->
    val bounds = rect()
    val width = bounds.width.roundToInt().coerceAtLeast(1)
    val height = bounds.height.roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(rootWidth, rootHeight) {
        placeable.place(bounds.left.roundToInt(), bounds.top.roundToInt())
    }
}
