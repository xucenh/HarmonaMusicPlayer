package com.xucenh.harmona.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal enum class SwipeDirection { Left, Right }

internal fun swipeDirection(
    dragAmount: Float,
    velocity: Float,
    distanceThreshold: Float,
    velocityThreshold: Float,
): SwipeDirection? {
    if (abs(velocity) >= velocityThreshold) {
        return if (velocity < 0f) SwipeDirection.Left else SwipeDirection.Right
    }
    if (abs(dragAmount) >= distanceThreshold) {
        return if (dragAmount < 0f) SwipeDirection.Left else SwipeDirection.Right
    }
    return null
}

/**
 * Reports a horizontal swipe once the finger lifts. Vertical drags and short slow drags are ignored,
 * so this can sit on vertically scrolling or clickable content.
 */
@Composable
fun Modifier.horizontalSwipe(
    enabled: Boolean = true,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
): Modifier {
    val density = LocalDensity.current
    val distanceThreshold = remember(density) { with(density) { 56.dp.toPx() } }
    val velocityThreshold = remember(density) { with(density) { 450.dp.toPx() } }
    val dragAmount = remember { floatArrayOf(0f) }
    val currentOnSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val currentOnSwipeRight by rememberUpdatedState(onSwipeRight)
    val state = rememberDraggableState { delta -> dragAmount[0] += delta }

    return draggable(
        state = state,
        orientation = Orientation.Horizontal,
        enabled = enabled,
        onDragStarted = { dragAmount[0] = 0f },
        onDragStopped = { velocity ->
            when (
                swipeDirection(
                    dragAmount = dragAmount[0],
                    velocity = velocity,
                    distanceThreshold = distanceThreshold,
                    velocityThreshold = velocityThreshold,
                )
            ) {
                SwipeDirection.Left -> currentOnSwipeLeft()
                SwipeDirection.Right -> currentOnSwipeRight()
                null -> Unit
            }
            dragAmount[0] = 0f
        },
    )
}
