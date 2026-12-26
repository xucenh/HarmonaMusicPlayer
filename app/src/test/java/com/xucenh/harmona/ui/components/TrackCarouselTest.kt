package com.xucenh.harmona.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackCarouselTest {
    private val width = 400f
    private val velocityThreshold = 500f

    @Test
    fun leftDragPastQuarterWidthTargetsNext() {
        assertEquals(
            CarouselTarget.Next,
            carouselTarget(
                offset = -101f,
                velocity = 0f,
                widthPx = width,
                hasPrevious = true,
                hasNext = true,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun rightDragPastQuarterWidthTargetsPrevious() {
        assertEquals(
            CarouselTarget.Previous,
            carouselTarget(
                offset = 101f,
                velocity = 0f,
                widthPx = width,
                hasPrevious = true,
                hasNext = true,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun shortSlowDragRestsAtCurrentTrack() {
        assertEquals(
            CarouselTarget.Rest,
            carouselTarget(
                offset = -30f,
                velocity = 50f,
                widthPx = width,
                hasPrevious = true,
                hasNext = true,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun fastLeftFlickTargetsNextEvenWithSmallDrag() {
        assertEquals(
            CarouselTarget.Next,
            carouselTarget(
                offset = -10f,
                velocity = -501f,
                widthPx = width,
                hasPrevious = true,
                hasNext = true,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun dragPastEndRestsWithoutNextTrack() {
        assertEquals(
            CarouselTarget.Rest,
            carouselTarget(
                offset = -101f,
                velocity = -501f,
                widthPx = width,
                hasPrevious = true,
                hasNext = false,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun dragPastStartRestsWithoutPreviousTrack() {
        assertEquals(
            CarouselTarget.Rest,
            carouselTarget(
                offset = 101f,
                velocity = 501f,
                widthPx = width,
                hasPrevious = false,
                hasNext = true,
                velocityThreshold = velocityThreshold,
            ),
        )
    }

    @Test
    fun zeroWidthDoesNotTargetAnyTrack() {
        assertEquals(
            CarouselTarget.Rest,
            carouselTarget(
                offset = -101f,
                velocity = -501f,
                widthPx = 0f,
                hasPrevious = true,
                hasNext = true,
                velocityThreshold = velocityThreshold,
            ),
        )
    }
}
