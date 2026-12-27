package com.xucenh.harmona.playback

import androidx.media3.common.Player
import androidx.media3.common.Timeline
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackNavigationTest {
    @Test
    fun repeatOne_keepsRealPreviousAndNextNeighbors() {
        val (previous, next) = adjacentFor(
            currentWindowIndex = 1,
            currentId = 20L,
            repeatMode = Player.REPEAT_MODE_ONE,
        )

        assertEquals(listOf(10), previous)
        assertEquals(listOf(30), next)
    }

    @Test
    fun repeatOne_atQueueEdges_doesNotWrapIntoSelf() {
        val (previousAtEnd, nextAtEnd) = adjacentFor(
            currentWindowIndex = 2,
            currentId = 30L,
            repeatMode = Player.REPEAT_MODE_ONE,
        )
        val (previousAtStart, nextAtStart) = adjacentFor(
            currentWindowIndex = 0,
            currentId = 10L,
            repeatMode = Player.REPEAT_MODE_ONE,
        )

        assertEquals(listOf(20, 10), previousAtEnd)
        assertEquals(emptyList<Int>(), nextAtEnd)
        assertEquals(emptyList<Int>(), previousAtStart)
        assertEquals(listOf(20, 30), nextAtStart)
    }

    @Test
    fun repeatAll_stillWrapsAtQueueEdges() {
        val (_, nextAtEnd) = adjacentFor(
            currentWindowIndex = 2,
            currentId = 30L,
            repeatMode = Player.REPEAT_MODE_ALL,
        )

        assertEquals(listOf(10, 20), nextAtEnd)
    }

    private fun adjacentFor(
        currentWindowIndex: Int,
        currentId: Long,
        repeatMode: Int,
    ): Pair<List<Int>, List<Int>> = collectAdjacentWindowItems(
        timeline = WindowCountTimeline(3),
        currentWindowIndex = currentWindowIndex,
        currentId = currentId,
        mediaItemCount = 3,
        repeatMode = repeatMode,
        shuffleModeEnabled = false,
        lookahead = 2,
        scanLimit = 3,
        mediaIdAt = { index -> (index + 1) * 10L },
        lookup = { id -> id.toInt() },
    )
}

private class WindowCountTimeline(private val windows: Int) : Timeline() {
    override fun getWindowCount(): Int = windows

    override fun getWindow(
        windowIndex: Int,
        window: Timeline.Window,
        defaultPositionUs: Long,
    ): Timeline.Window = window

    override fun getPeriodCount(): Int = windows

    override fun getPeriod(
        periodIndex: Int,
        period: Timeline.Period,
        setIds: Boolean,
    ): Timeline.Period = period

    override fun getIndexOfPeriod(uid: Any): Int = -1

    override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex
}
