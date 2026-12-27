package com.xucenh.harmona.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistRepositoryTest {
    private val repository = PlaylistRepository(FakePlaylistDao())

    @Test
    fun addingSongToMultiplePlaylistsAppendsToEach() = runBlocking {
        val roadTrip = repository.create("Road Trip")
        val chill = repository.create("Chill")

        repository.addSongToPlaylists(42L, listOf(roadTrip, chill))

        val byName = repository.playlists.first().associateBy { it.name }
        assertEquals(listOf(42L), byName.getValue("Road Trip").songIds)
        assertEquals(listOf(42L), byName.getValue("Chill").songIds)
    }

    @Test
    fun addingSongToPlaylistsSkipsDuplicatesAndExistingMembership() = runBlocking {
        val favorites = repository.create("Favorites")

        repository.addSongs(favorites, listOf(7L))
        repository.addSongToPlaylists(7L, listOf(favorites, favorites))

        assertEquals(listOf(7L), repository.playlists.first().single().songIds)
    }

    @Test
    fun deletingPlaylistsRemovesPlaylistAndItsSongs() = runBlocking {
        val roadTrip = repository.create("Road Trip")
        val chill = repository.create("Chill")
        repository.addSongs(roadTrip, listOf(42L, 7L))
        repository.addSongs(chill, listOf(42L))

        repository.deletePlaylists(listOf(roadTrip))

        val remaining = repository.playlists.first()
        assertEquals(listOf("Chill"), remaining.map { it.name })
        assertEquals(listOf(42L), remaining.single().songIds)
    }

    @Test
    fun removingSongsFromPlaylistOnlyRemovesFromThatPlaylist() = runBlocking {
        val roadTrip = repository.create("Road Trip")
        val chill = repository.create("Chill")
        repository.addSongs(roadTrip, listOf(42L, 7L))
        repository.addSongs(chill, listOf(42L))

        repository.removeSongsFromPlaylist(roadTrip, listOf(42L, 7L, 99L, 42L))

        val byName = repository.playlists.first().associateBy { it.name }
        assertEquals(emptyList<Long>(), byName.getValue("Road Trip").songIds)
        assertEquals(listOf(42L), byName.getValue("Chill").songIds)
    }
}

private class FakePlaylistDao : PlaylistDao {
    private val playlists = MutableStateFlow<List<PlaylistEntity>>(emptyList())
    private val playlistSongs = MutableStateFlow<List<PlaylistSongEntity>>(emptyList())
    private var nextId = 1L

    override fun observePlaylists(): Flow<List<PlaylistEntity>> = playlists

    override fun observePlaylistSongs(): Flow<List<PlaylistSongEntity>> = playlistSongs

    override suspend fun songIdsForPlaylist(playlistId: Long): List<Long> =
        playlistSongs.value
            .filter { it.playlistId == playlistId }
            .sortedBy { it.position }
            .map { it.songId }

    override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
        val id = nextId++
        playlists.value = playlists.value + playlist.copy(id = id)
        return id
    }

    override suspend fun insertPlaylistSongs(songs: List<PlaylistSongEntity>) {
        val existing = playlistSongs.value.map { it.playlistId to it.songId }.toSet()
        playlistSongs.value = playlistSongs.value + songs.filterNot {
            (it.playlistId to it.songId) in existing
        }
    }

    override suspend fun nextPosition(playlistId: Long): Int =
        playlistSongs.value
            .filter { it.playlistId == playlistId }
            .maxOfOrNull { it.position }
            ?.plus(1) ?: 0

    override suspend fun removeSong(songId: Long) {
        playlistSongs.value = playlistSongs.value.filterNot { it.songId == songId }
    }

    override suspend fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>) {
        val ids = songIds.toSet()
        playlistSongs.value = playlistSongs.value.filterNot {
            it.playlistId == playlistId && it.songId in ids
        }
    }

    override suspend fun deletePlaylistSongs(playlistIds: List<Long>) {
        val ids = playlistIds.toSet()
        playlistSongs.value = playlistSongs.value.filterNot { it.playlistId in ids }
    }

    override suspend fun deletePlaylists(playlistIds: List<Long>) {
        val ids = playlistIds.toSet()
        playlists.value = playlists.value.filterNot { it.id in ids }
    }
}
