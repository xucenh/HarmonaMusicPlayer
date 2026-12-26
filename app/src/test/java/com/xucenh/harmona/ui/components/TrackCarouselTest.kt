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

    @Test
    fun forwardShiftPromotesNextAndKeepsLookahead() {
        assertEquals(
            ShiftedWindow(
                previous = listOf(1, 0),
                current = 2,
                next = listOf(3),
            ),
            shiftWindowForward(
                previous = listOf(0),
                current = 1,
                next = listOf(2, 3),
            ),
        )
    }

    @Test
    fun forwardShiftCanChainWithoutWaitingForPlayer() {
        val first = shiftWindowForward(listOf(0), 1, listOf(2, 3))!!
        val second = shiftWindowForward(first.previous, first.current, first.next)!!

        assertEquals(3, second.current)
        assertEquals(listOf(2, 1, 0), second.previous)
        assertEquals(emptyList<Int>(), second.next)
    }

    @Test
    fun forwardShiftWithoutNextReturnsNull() {
        assertEquals(
            null,
            shiftWindowForward(previous = listOf(0), current = 1, next = emptyList()),
        )
    }

    @Test
    fun backwardShiftPromotesPreviousAndKeepsLookahead() {
        assertEquals(
            ShiftedWindow(
                previous = listOf(2),
                current = 1,
                next = listOf(0, 3),
            ),
            shiftWindowBackward(
                previous = listOf(1, 2),
                current = 0,
                next = listOf(3),
            ),
        )
    }

    @Test
    fun backwardShiftWithoutPreviousReturnsNull() {
        assertEquals(
            null,
            shiftWindowBackward(previous = emptyList(), current = 1, next = listOf(2)),
        )
    }
}
