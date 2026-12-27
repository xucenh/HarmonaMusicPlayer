package com.xucenh.harmona.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LikedSongsRepositoryTest {
    private val repository = LikedSongsRepository(FakeLikedSongsDao())

    @Test
    fun togglingUnlikedSongLikesIt() = runBlocking {
        assertTrue(repository.toggle(7L))
        assertEquals(setOf(7L), repository.likedSongIds.first())
    }

    @Test
    fun togglingLikedSongUnlikesIt() = runBlocking {
        repository.toggle(7L)
        assertFalse(repository.toggle(7L))
        assertEquals(emptySet<Long>(), repository.likedSongIds.first())
    }

    @Test
    fun likedSongsAccumulateIndependently() = runBlocking {
        repository.toggle(7L)
        repository.toggle(9L)
        assertEquals(setOf(7L, 9L), repository.likedSongIds.first())
    }

    @Test
    fun removingDeletedSongClearsItsLike() = runBlocking {
        repository.toggle(7L)
        repository.toggle(9L)
        repository.remove(7L)
        assertEquals(setOf(9L), repository.likedSongIds.first())
    }
}

private class FakeLikedSongsDao : LikedSongsDao {
    private val likedIds = MutableStateFlow<Set<Long>>(emptySet())

    override fun observeLikedSongIds(): Flow<List<Long>> = likedIds.map { it.toList() }

    override suspend fun isLiked(songId: Long): Boolean = songId in likedIds.value

    override suspend fun like(likedSong: LikedSongEntity) {
        likedIds.value += likedSong.songId
    }

    override suspend fun unlike(songId: Long) {
        likedIds.value -= songId
    }
}
