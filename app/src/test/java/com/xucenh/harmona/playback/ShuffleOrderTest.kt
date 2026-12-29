package com.xucenh.harmona.playback

import androidx.media3.common.C
import androidx.media3.common.Timeline
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShuffleOrderTest {
    @Test
    fun shuffledWindowOrder_readsTimelineShuffleTraversalOrder() {
        val timeline = ShuffleTimeline(listOf(2, 0, 1))

        assertEquals(listOf(2, 0, 1), timeline.shuffledWindowOrder())
    }

    @Test
    fun shuffledWindowOrder_emptyTimelineReturnsEmptyOrder() {
        val timeline = ShuffleTimeline(emptyList())

        assertEquals(emptyList<Int>(), timeline.shuffledWindowOrder())
    }

    @Test
    fun shuffledWindowOrder_invalidTimelineOrderReturnsEmpty() {
        val duplicateTimeline = ShuffleTimeline(listOf(0, 0, 1))
        val shortTimeline = ShuffleTimeline(listOf(0, 1), windowCount = 3)

        assertEquals(emptyList<Int>(), duplicateTimeline.shuffledWindowOrder())
        assertEquals(emptyList<Int>(), shortTimeline.shuffledWindowOrder())
    }

    @Test
    fun freshShuffleOrder_emptyQueueReturnsEmptyOrder() {
        assertEquals(emptyList<Int>(), freshShuffleOrder(size = 0, seed = 1L))
    }

    @Test
    fun freshShuffleOrder_returnsValidPermutationForQueueSize() {
        for (size in listOf(1, 2, 3, 7, 50)) {
            val order = freshShuffleOrder(size, seed = 42L)
            assertEquals(size, order.size)
            assertEquals((0 until size).toList(), order.sorted())
        }
    }

    @Test
    fun freshShuffleOrder_sameSeedProducesSameOrder() {
        assertEquals(
            freshShuffleOrder(20, seed = 7L),
            freshShuffleOrder(20, seed = 7L),
        )
    }

    @Test
    fun freshShuffleOrder_differentSeedsProduceDifferentOrders() {
        assertNotEquals(
            freshShuffleOrder(20, seed = 1L),
            freshShuffleOrder(20, seed = 2L),
        )
    }


    @Test
    fun remappedCurrentIndex_usesSavedMediaIndexForDuplicateSongIds() {
        assertEquals(
            0,
            remappedCurrentIndex(
                savedIndex = 1,
                currentSongId = 5L,
                queueIds = listOf(5L, 5L, 7L),
                oldToNew = intArrayOf(-1, 0, 1),
            ),
        )
    }

    @Test
    fun remappedCurrentIndex_fallsBackToFirstRetainedMatchingSong() {
        assertEquals(
            0,
            remappedCurrentIndex(
                savedIndex = 0,
                currentSongId = 5L,
                queueIds = listOf(5L, 5L),
                oldToNew = intArrayOf(-1, 0),
            ),
        )
    }

    @Test
    fun remappedCurrentIndex_returnsNullWhenCurrentSongIsGone() {
        assertNull(
            remappedCurrentIndex(
                savedIndex = 0,
                currentSongId = 5L,
                queueIds = listOf(5L, 6L),
                oldToNew = intArrayOf(-1, 0),
            ),
        )
    }

    @Test
    fun pickShuffleStartIndex_emptyQueueReturnsNull() {
        assertNull(pickShuffleStartIndex(emptyList(), currentSongId = null, random = Random(0)))
    }

    @Test
    fun pickShuffleStartIndex_excludesCurrentSongWhenOtherSongsExist() {
        val queue = listOf(10L, 20L, 30L)
        repeat(50) { seed ->
            val index = requireNotNull(
                pickShuffleStartIndex(queue, currentSongId = 20L, random = Random(seed)),
            )
            assertTrue(index in queue.indices)
            assertNotEquals(1, index)
        }
    }

    @Test
    fun pickShuffleStartIndex_singleSongAlwaysReturnsZero() {
        repeat(20) { seed ->
            assertEquals(
                0,
                pickShuffleStartIndex(listOf(10L), currentSongId = 10L, random = Random(seed)),
            )
        }
    }

    @Test
    fun pickShuffleStartIndex_allSongsMatchCurrentStillReturnsValidIndex() {
        val queue = listOf(10L, 10L, 10L)
        repeat(20) { seed ->
            val index = requireNotNull(
                pickShuffleStartIndex(queue, currentSongId = 10L, random = Random(seed)),
            )
            assertTrue(index in queue.indices)
        }
    }

    @Test
    fun pickShuffleStartIndex_usesFullQueueWhenCurrentSongIsAbsent() {
        val queue = listOf(10L, 20L, 30L)
        val seen = HashSet<Int>()
        repeat(100) { seed ->
            val index = requireNotNull(
                pickShuffleStartIndex(queue, currentSongId = 99L, random = Random(seed)),
            )
            assertTrue(index in queue.indices)
            seen += index
        }
        assertEquals(setOf(0, 1, 2), seen)
    }

    @Test
    fun queueFingerprint_distinguishesQueueContentAndOrder() {
        assertEquals(
            queueFingerprint(listOf(1L, 2L, 3L)),
            queueFingerprint(listOf(1L, 2L, 3L)),
        )
        assertNotEquals(
            queueFingerprint(listOf(1L, 2L, 3L)),
            queueFingerprint(listOf(1L, 3L, 2L)),
        )
        assertNotEquals(
            queueFingerprint(listOf(1L, 2L, 3L)),
            queueFingerprint(listOf(1L, 2L, 4L)),
        )
    }
}

private class ShuffleTimeline(
    private val shuffled: List<Int>,
    private val windowCount: Int = shuffled.size,
) : Timeline() {
    override fun getWindowCount(): Int = windowCount

    override fun getWindow(
        windowIndex: Int,
        window: Timeline.Window,
        defaultPositionUs: Long,
    ): Timeline.Window = window

    override fun getPeriodCount(): Int = windowCount

    override fun getPeriod(
        periodIndex: Int,
        period: Timeline.Period,
        setIds: Boolean,
    ): Timeline.Period = period

    override fun getIndexOfPeriod(uid: Any): Int = -1

    override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex

    override fun getFirstWindowIndex(shuffleModeEnabled: Boolean): Int =
        if (shuffleModeEnabled) shuffled.firstOrNull() ?: C.INDEX_UNSET else 0

    override fun getLastWindowIndex(shuffleModeEnabled: Boolean): Int = when {
        !shuffleModeEnabled -> windowCount - 1
        shuffled.isEmpty() -> C.INDEX_UNSET
        else -> shuffled.last()
    }

    override fun getNextWindowIndex(
        windowIndex: Int,
        repeatMode: Int,
        shuffleModeEnabled: Boolean,
    ): Int {
        if (!shuffleModeEnabled) {
            return super.getNextWindowIndex(windowIndex, repeatMode, shuffleModeEnabled)
        }
        val position = shuffled.indexOf(windowIndex)
        return if (position >= 0 && position + 1 < shuffled.size) {
            shuffled[position + 1]
        } else {
            C.INDEX_UNSET
        }
    }

    override fun getPreviousWindowIndex(
        windowIndex: Int,
        repeatMode: Int,
        shuffleModeEnabled: Boolean,
    ): Int {
        if (!shuffleModeEnabled) {
            return super.getPreviousWindowIndex(windowIndex, repeatMode, shuffleModeEnabled)
        }
        val position = shuffled.indexOf(windowIndex)
        return if (position > 0) shuffled[position - 1] else C.INDEX_UNSET
    }
}
