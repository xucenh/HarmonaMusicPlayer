package com.xucenh.harmona.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwipeNavigationTest {
    private val distanceThreshold = 100f
    private val velocityThreshold = 500f

    @Test
    fun slowShortDragDoesNotNavigate() {
        assertNull(
            swipeDirection(
                dragAmount = 20f,
                velocity = 50f,
                distanceThreshold = distanceThreshold,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun leftDragPastDistanceNavigatesLeft() {
        assertEquals(
            SwipeDirection.Left,
            swipeDirection(
                dragAmount = -101f,
                velocity = 0f,
                distanceThreshold = distanceThreshold,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun rightDragPastDistanceNavigatesRight() {
        assertEquals(
            SwipeDirection.Right,
            swipeDirection(
                dragAmount = 101f,
                velocity = 0f,
                distanceThreshold = distanceThreshold,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun fastLeftFlickNavigatesLeft() {
        assertEquals(
            SwipeDirection.Left,
            swipeDirection(
                dragAmount = -10f,
                velocity = -501f,
                distanceThreshold = distanceThreshold,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun fastRightFlickNavigatesRight() {
        assertEquals(
            SwipeDirection.Right,
            swipeDirection(
                dragAmount = 10f,
                velocity = 501f,
                distanceThreshold = distanceThreshold,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun flingVelocityWinsOverOppositeDragDistance() {
        assertEquals(
            SwipeDirection.Right,
            swipeDirection(
                dragAmount = -101f,
                velocity = 501f,
                distanceThreshold = distanceThreshold,
                velocityThreshold = velocityThreshold,
            ),
        )
    }
}
