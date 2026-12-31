package com.xucenh.harmona.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSyncTest {
    private val track = RoomTrack(1L, "Song", "Artist", 180_000L)

    private fun snapshot(
        serverTime: Long = 100_000L,
        positionMs: Long = 1_000L,
        playing: Boolean = true,
        queue: List<RoomTrack> = emptyList(),
        track: RoomTrack? = this.track,
    ) = RoomStateSnapshot(
        type = "sync",
        serverTime = serverTime,
        playback = if (track == null && !playing) null else RoomPlayback(track, positionMs, playing),
        queue = queue.ifEmpty { track?.let { listOf(it) } ?: emptyList() },
        index = if (track == null) -1 else 0,
        members = listOf(RoomMember("1", "alice")),
        count = 1,
        self = "1",
        owner = "1",
        closed = false,
    )

    @Test
    fun skewUsesMinimumSample() {
        assertEquals(-15_000L, skewSampleMs(localNowMs = 100_000L, serverTimeMs = 115_000L))
        assertEquals(500L, updateSkewMs(currentSkewMs = null, sampleMs = 500L))
        assertEquals(-100L, updateSkewMs(currentSkewMs = -100L, sampleMs = 250L))
        assertEquals(-250L, updateSkewMs(currentSkewMs = -100L, sampleMs = -250L))
        assertEquals(99_900L, serverNowMs(localNowMs = 100_000L, skewMs = 100L))
    }

    @Test
    fun targetPositionAdvancesWhilePlayingAndFreezesWhenPaused() {
        val playing = snapshot(serverTime = 100_000L, positionMs = 1_000L, playing = true)
        assertEquals(1_500L, targetPositionMs(playing, localNowMs = 100_500L, skewMs = 0L))

        val paused = snapshot(serverTime = 100_000L, positionMs = 1_000L, playing = false)
        assertEquals(1_000L, targetPositionMs(paused, localNowMs = 100_500L, skewMs = 0L))
    }

    @Test
    fun targetPositionUsesSkewClampsToDurationAndNeverGoesNegative() {
        val playing = snapshot(serverTime = 100_000L, positionMs = 1_000L, playing = true)
        // Local clock ahead by 500 ms, server clock is actually 101_000 ms.
        assertEquals(
            2_000L,
            targetPositionMs(playing, localNowMs = 101_500L, skewMs = 500L),
        )
        // Client clock behind server: elapsed never negative.
        assertEquals(
            1_000L,
            targetPositionMs(playing, localNowMs = 99_000L, skewMs = 0L),
        )
        val nearEnd = snapshot(serverTime = 100_000L, positionMs = 179_900L, playing = true)
        assertEquals(180_000L, targetPositionMs(nearEnd, localNowMs = 100_500L, skewMs = 0L))

        val noPlayback = snapshot(track = null, playing = false)
        assertNull(noPlayback.playback)
        assertEquals(0L, targetPositionMs(noPlayback, localNowMs = 100_500L, skewMs = 0L))
    }

    @Test
    fun normalPipelineLatencyDoesNotExceedDriftThreshold() {
        assertEquals(1_000L, ROOM_DRIFT_THRESHOLD_MS)
        assertFalse(driftExceedsThreshold(1_000L, 1_400L))
        assertFalse(driftExceedsThreshold(1_000L, 1_700L))
        assertFalse(driftExceedsThreshold(1_000L, 600L))
        assertFalse(driftExceedsThreshold(1_000L, 2_000L))
        assertTrue(driftExceedsThreshold(1_000L, 2_001L))
        assertTrue(driftExceedsThreshold(2_001L, 1_000L))
    }

    @Test
    fun driftCorrectionIsSuppressedDuringSettleWindow() {
        assertEquals(2_000L, ROOM_DRIFT_SETTLE_MS)
        assertEquals(12_000L, driftSettleUntilMs(10_000L))
        // Just corrected or started a track: even large drift waits for settling.
        assertFalse(
            shouldCorrectDrift(
                currentPositionMs = 1_000L,
                targetPositionMs = 5_000L,
                nowMs = 11_000L,
                settleUntilMs = 12_000L,
            ),
        )
        // Once settled, a large drift is corrected.
        assertTrue(
            shouldCorrectDrift(
                currentPositionMs = 1_000L,
                targetPositionMs = 5_000L,
                nowMs = 12_000L,
                settleUntilMs = 12_000L,
            ),
        )
        // Once settled, ordinary pipeline latency still does not seek.
        assertFalse(
            shouldCorrectDrift(
                currentPositionMs = 1_000L,
                targetPositionMs = 1_600L,
                nowMs = 15_000L,
                settleUntilMs = 12_000L,
            ),
        )
    }

    @Test
    fun settledDriftAboveThresholdTriggersAndBelowDoesNot() {
        assertTrue(
            shouldCorrectDrift(
                currentPositionMs = 1_000L,
                targetPositionMs = 2_001L,
                nowMs = 10_000L,
                settleUntilMs = 0L,
            ),
        )
        assertFalse(
            shouldCorrectDrift(
                currentPositionMs = 1_000L,
                targetPositionMs = 1_700L,
                nowMs = 10_000L,
                settleUntilMs = 0L,
            ),
        )
    }

    @Test
    fun applySnapshotKeepsRunningMinimumSkew() {
        val first = applyRoomSnapshot(
            RoomSyncState(),
            snapshot(serverTime = 100_000L),
            localNowMs = 99_800L,
        )
        assertEquals(-200L, first.skewMs)
        val second = applyRoomSnapshot(
            first,
            snapshot(serverTime = 101_000L),
            localNowMs = 101_100L,
        )
        assertEquals(-200L, second.skewMs)
        val third = applyRoomSnapshot(
            second,
            snapshot(serverTime = 102_000L),
            localNowMs = 101_500L,
        )
        assertEquals(-500L, third.skewMs)
    }

    @Test
    fun applyPlanHandlesTrackChangesPlayFlipAndDrift() {
        val snap = snapshot(serverTime = 100_000L, positionMs = 1_000L, playing = true)

        val initial = planRoomApply(
            currentTrackId = null,
            currentPositionMs = 0L,
            previousPlaying = null,
            snapshot = snap,
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertTrue(initial.trackChanged)
        assertTrue(initial.seekRequired)
        assertTrue(initial.playing)
        assertEquals(1_500L, initial.targetPositionMs)

        val smallDrift = planRoomApply(
            currentTrackId = 1L,
            currentPositionMs = 1_300L,
            previousPlaying = true,
            snapshot = snap,
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertFalse(smallDrift.trackChanged)
        assertFalse(smallDrift.seekRequired)

        val pipelineLatencyDrift = planRoomApply(
            currentTrackId = 1L,
            currentPositionMs = 850L,
            previousPlaying = true,
            snapshot = snap,
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertFalse(pipelineLatencyDrift.seekRequired)

        val largeDrift = planRoomApply(
            currentTrackId = 1L,
            currentPositionMs = 400L,
            previousPlaying = true,
            snapshot = snap,
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertTrue(largeDrift.seekRequired)

        val paused = snapshot(serverTime = 100_000L, positionMs = 1_000L, playing = false)
        val playFlip = planRoomApply(
            currentTrackId = 1L,
            currentPositionMs = 1_100L,
            previousPlaying = true,
            snapshot = paused,
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertFalse(playFlip.playing)
        assertTrue(playFlip.seekRequired)
        assertEquals(1_000L, playFlip.targetPositionMs)

        val otherTrack = RoomTrack(2L, "Other", "Artist", 200_000L)
        val next = snapshot(
            serverTime = 100_000L,
            positionMs = 0L,
            playing = true,
            queue = listOf(track, otherTrack),
            track = otherTrack,
        )
        val trackChanged = planRoomApply(
            currentTrackId = 1L,
            currentPositionMs = 1_000L,
            previousPlaying = true,
            snapshot = next,
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertTrue(trackChanged.trackChanged)
        assertTrue(trackChanged.seekRequired)
        assertEquals(2L, trackChanged.track?.id)

        val empty = planRoomApply(
            currentTrackId = 1L,
            currentPositionMs = 1_000L,
            previousPlaying = true,
            snapshot = snapshot(track = null, playing = false),
            localNowMs = 100_500L,
            skewMs = 0L,
        )
        assertNull(empty.track)
        assertFalse(empty.seekRequired)
        assertFalse(empty.playing)
    }
}
