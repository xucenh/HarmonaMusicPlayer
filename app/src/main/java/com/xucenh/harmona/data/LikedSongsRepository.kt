package com.xucenh.harmona.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LikedSongsRepository(private val dao: LikedSongsDao) {
    private val toggleMutex = Mutex()

    val likedSongIds: Flow<Set<Long>> = dao.observeLikedSongIds().map { it.toSet() }

    suspend fun toggle(songId: Long): Boolean = toggleMutex.withLock {
        if (dao.isLiked(songId)) {
            dao.unlike(songId)
            false
        } else {
            dao.like(LikedSongEntity(songId = songId, likedAt = System.currentTimeMillis()))
            true
        }
    }

    suspend fun remove(songId: Long) = toggleMutex.withLock {
        dao.unlike(songId)
    }
}
