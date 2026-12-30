package com.xucenh.harmona.rooms

import kotlin.math.abs

const val ROOM_DRIFT_THRESHOLD_MS = 400L

data class RoomSyncState(
    val snapshot: RoomStateSnapshot? = null,
    val skewMs: Long? = null,
)

data class RoomApplyPlan(
    val track: RoomTrack?,
    val playing: Boolean,
    val targetPositionMs: Long,
    val trackChanged: Boolean,
    val seekRequired: Boolean,
)

fun skewSampleMs(localNowMs: Long, serverTimeMs: Long): Long = localNowMs - serverTimeMs

fun updateSkewMs(currentSkewMs: Long?, sampleMs: Long): Long =
    if (currentSkewMs == null) sampleMs else minOf(currentSkewMs, sampleMs)

fun serverNowMs(localNowMs: Long, skewMs: Long?): Long =
    if (skewMs == null) localNowMs else localNowMs - skewMs

fun targetPositionMs(
    snapshot: RoomStateSnapshot,
    localNowMs: Long,
    skewMs: Long?,
): Long {
    val playback = snapshot.playback ?: return 0L
    val durationMs = playback.track?.durationMs?.coerceAtLeast(0L) ?: 0L
    val elapsed = if (playback.playing) {
        (serverNowMs(localNowMs, skewMs) - snapshot.serverTime).coerceAtLeast(0L)
    } else {
        0L
    }
    val position = (playback.positionMs + elapsed).coerceAtLeast(0L)
    return if (durationMs > 0L) position.coerceAtMost(durationMs) else position
}

fun driftExceedsThreshold(
    currentPositionMs: Long,
    targetPositionMs: Long,
    thresholdMs: Long = ROOM_DRIFT_THRESHOLD_MS,
): Boolean = abs(targetPositionMs - currentPositionMs) > thresholdMs

fun applyRoomSnapshot(
    state: RoomSyncState,
    snapshot: RoomStateSnapshot,
    localNowMs: Long,
): RoomSyncState {
    val sample = skewSampleMs(localNowMs, snapshot.serverTime)
    return state.copy(
        snapshot = snapshot,
        skewMs = updateSkewMs(state.skewMs, sample),
    )
}

fun planRoomApply(
    currentTrackId: Long?,
    currentPositionMs: Long,
    previousPlaying: Boolean?,
    snapshot: RoomStateSnapshot,
    localNowMs: Long,
    skewMs: Long?,
    thresholdMs: Long = ROOM_DRIFT_THRESHOLD_MS,
): RoomApplyPlan {
    val playback = snapshot.playback
    val track = playback?.track
    val playing = playback?.playing == true
    val target = targetPositionMs(snapshot, localNowMs, skewMs)
    val trackChanged = track != null && track.id != currentTrackId
    val playbackChanged = previousPlaying != null && previousPlaying != playing
    val drift = driftExceedsThreshold(currentPositionMs, target, thresholdMs)
    return RoomApplyPlan(
        track = track,
        playing = playing,
        targetPositionMs = target,
        trackChanged = trackChanged,
        seekRequired = track != null && (trackChanged || playbackChanged || drift),
    )
}
