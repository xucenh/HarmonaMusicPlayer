package com.xucenh.harmona.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PillTabRowTest {
    @Test
    fun centeredScrollTargetPlacesTabInViewportCenter() {
        assertEquals(
            40,
            pillTabScrollTarget(
                tabLeft = 280f,
                tabRight = 400f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 500,
                centerActiveTab = true,
            ),
        )
    }

    @Test
    fun centeredScrollTargetClampsAtStartWithoutSideGap() {
        assertEquals(
            0,
            pillTabScrollTarget(
                tabLeft = 0f,
                tabRight = 100f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 500,
                centerActiveTab = true,
            ),
        )
    }

    @Test
    fun centeredScrollTargetClampsAtEndWithoutSideGap() {
        assertEquals(
            100,
            pillTabScrollTarget(
                tabLeft = 700f,
                tabRight = 800f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 100,
                centerActiveTab = true,
            ),
        )
    }

    @Test
    fun rtlStartScrollKeepsTheRightmostTabVisible() {
        assertEquals(
            0,
            pillTabScrollTarget(
                tabLeft = 700f,
                tabRight = 800f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 400,
                centerActiveTab = false,
                contentWidth = 1000f,
                isRtl = true,
            ),
        )
    }

    @Test
    fun rtlCentersTabUsingMirroredCoordinates() {
        assertEquals(
            250,
            pillTabScrollTarget(
                tabLeft = 400f,
                tabRight = 500f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 400,
                centerActiveTab = true,
                contentWidth = 1000f,
                isRtl = true,
            ),
        )
    }

    @Test
    fun rtlScrollsToLaterTabOnTheLeft() {
        assertEquals(
            400,
            pillTabScrollTarget(
                tabLeft = 100f,
                tabRight = 200f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 400,
                centerActiveTab = false,
                contentWidth = 1000f,
                isRtl = true,
            ),
        )
    }

    @Test
    fun defaultMode_scrollsOnlyWhenTabIsOutsideViewport() {
        assertEquals(
            0,
            pillTabScrollTarget(
                tabLeft = 100f,
                tabRight = 200f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 1000,
                centerActiveTab = false,
            ),
        )
        assertEquals(
            650,
            pillTabScrollTarget(
                tabLeft = 650f,
                tabRight = 750f,
                viewportSize = 600,
                scrollValue = 0,
                maxScroll = 1000,
                centerActiveTab = false,
            ),
        )
    }
}
