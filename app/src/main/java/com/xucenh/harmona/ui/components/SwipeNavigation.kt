package com.xucenh.harmona.ui.components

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
