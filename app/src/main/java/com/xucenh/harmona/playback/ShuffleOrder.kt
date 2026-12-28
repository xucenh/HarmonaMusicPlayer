package com.xucenh.harmona.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import kotlin.random.Random

internal fun Timeline.shuffledWindowOrder(): List<Int> {
    if (isEmpty) return emptyList()
    val count = windowCount
    val order = ArrayList<Int>(count)
    val seen = BooleanArray(count)
    var windowIndex = getFirstWindowIndex(true)
    while (windowIndex != C.INDEX_UNSET && order.size < count) {
        if (windowIndex !in 0 until count || seen[windowIndex]) return emptyList()
        seen[windowIndex] = true
        order += windowIndex
        windowIndex = getNextWindowIndex(windowIndex, Player.REPEAT_MODE_OFF, true)
    }
    return if (order.size == count) order else emptyList()
}

/**
 * Picks the first track for shuffle playback without ever returning an invalid index.
 * When more than one song exists, the current track is avoided if possible; queues containing
 * only the current song (or duplicate ids) still pick one of their entries.
 */
internal fun pickShuffleStartIndex(
    songIds: List<Long>,
    currentSongId: Long?,
    random: Random = Random.Default,
): Int? {
    if (songIds.isEmpty()) return null
    val excludeCurrent = songIds.size > 1 && currentSongId != null
    var candidateCount = songIds.size
    if (excludeCurrent) {
        candidateCount = songIds.count { it != currentSongId }
    }
    if (candidateCount == 0) return random.nextInt(songIds.size)
    if (!excludeCurrent) return random.nextInt(songIds.size)

    var remaining = random.nextInt(candidateCount)
    for (index in songIds.indices) {
        if (songIds[index] == currentSongId) continue
        if (remaining == 0) return index
        remaining -= 1
    }
    return null
}

internal fun isValidShuffleOrder(order: List<Int>, size: Int): Boolean {
    if (size < 0 || order.size != size) return false
    val seen = BooleanArray(size)
    for (index in order) {
        if (index !in 0 until size || seen[index]) return false
        seen[index] = true
    }
    return true
}

internal fun remapShuffleOrder(
    order: List<Int>,
    oldToNew: IntArray,
    newSize: Int,
): List<Int>? {
    if (!isValidShuffleOrder(order, oldToNew.size) || newSize < 0) return null
    val mapped = ArrayList<Int>(newSize)
    for (oldIndex in order) {
        val newIndex = oldToNew[oldIndex]
        if (newIndex >= 0) mapped += newIndex
    }
    return if (isValidShuffleOrder(mapped, newSize)) mapped else null
}

internal fun remappedCurrentIndex(
    savedIndex: Int,
    currentSongId: Long,
    queueIds: List<Long>,
    oldToNew: IntArray,
): Int? {
    if (oldToNew.size != queueIds.size) return null
    if (savedIndex in queueIds.indices) {
        val mapped = oldToNew[savedIndex]
        if (mapped >= 0) return mapped
    }
    for (oldIndex in queueIds.indices) {
        if (queueIds[oldIndex] == currentSongId && oldToNew[oldIndex] >= 0) {
            return oldToNew[oldIndex]
        }
    }
    return null
}

internal fun queueFingerprint(queueIds: List<Long>): Long =
    queueFingerprint(queueIds.size) { index -> queueIds[index] }

internal fun queueFingerprint(count: Int, idAt: (Int) -> Long?): Long {
    var hash = 1125899906842597L
    for (index in 0 until count) {
        val id = idAt(index) ?: return Long.MIN_VALUE
        hash = hash * 31L + id
    }
    return hash
}
