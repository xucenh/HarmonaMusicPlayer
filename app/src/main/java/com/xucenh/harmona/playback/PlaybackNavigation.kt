package com.xucenh.harmona.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline

internal fun <T> collectAdjacentWindowItems(
    timeline: Timeline,
    currentWindowIndex: Int,
    currentId: Long,
    mediaItemCount: Int,
    repeatMode: Int,
    shuffleModeEnabled: Boolean,
    lookahead: Int,
    scanLimit: Int,
    mediaIdAt: (Int) -> Long?,
    lookup: (Long) -> T?,
): Pair<List<T>, List<T>> {
    if (timeline.isEmpty || mediaItemCount == 0 || currentWindowIndex !in 0 until mediaItemCount) {
        return emptyList<T>() to emptyList()
    }
    // Manual track changes ignore REPEAT_MODE_ONE, matching Media3's navigation repeat mode.
    val navigationRepeatMode = if (repeatMode == Player.REPEAT_MODE_ONE) {
        Player.REPEAT_MODE_OFF
    } else {
        repeatMode
    }
    fun collect(forward: Boolean): List<T> {
        val result = ArrayList<T>(lookahead)
        val seenIds = HashSet<Long>(lookahead)
        var windowIndex = currentWindowIndex
        val maxSteps = mediaItemCount.coerceAtMost(scanLimit)
        for (step in 0 until maxSteps) {
            if (result.size >= lookahead) break
            windowIndex = if (forward) {
                timeline.getNextWindowIndex(windowIndex, navigationRepeatMode, shuffleModeEnabled)
            } else {
                timeline.getPreviousWindowIndex(windowIndex, navigationRepeatMode, shuffleModeEnabled)
            }
            if (windowIndex == C.INDEX_UNSET || windowIndex !in 0 until mediaItemCount) break
            val mediaId = mediaIdAt(windowIndex) ?: break
            if (mediaId == currentId || !seenIds.add(mediaId)) break
            val item = lookup(mediaId) ?: break
            result += item
        }
        return result
    }
    return collect(forward = false) to collect(forward = true)
}
