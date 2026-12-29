package com.xucenh.harmona.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryPreferencesRepositoryTest {
    private val dao = FakeLibraryPreferencesDao()
    private val repository = LibraryPreferencesRepository(dao)

    @Test
    fun playbackSnapshot_roundTripsShuffleOrder() = runBlocking {
        val snapshot = PlaybackSnapshot(
            queueIds = listOf(10L, 20L, 30L),
            currentSongId = 20L,
            currentIndex = 1,
            positionMs = 1234L,
            shuffleEnabled = true,
            repeatMode = 1,
            shuffleOrder = listOf(2, 0, 1),
        )

        repository.savePlaybackSnapshot(snapshot)

        assertEquals(snapshot, repository.loadPlaybackSnapshot())
    }

    @Test
    fun playbackSnapshot_withoutShuffleOrderLoadsWithEmptyOrder() = runBlocking {
        dao.upsertPlaybackSnapshot(
            PlaybackSnapshotEntity(
                queueIds = "10,20",
                currentSongId = 10L,
                currentIndex = 0,
                positionMs = 0L,
                shuffleEnabled = false,
                repeatMode = 0,
                shuffleOrder = "",
            ),
        )

        assertEquals(emptyList<Int>(), repository.loadPlaybackSnapshot()?.shuffleOrder)
    }

    @Test
    fun clearingPlaybackSnapshot_removesStoredSnapshot() = runBlocking {
        repository.savePlaybackSnapshot(
            PlaybackSnapshot(
                queueIds = listOf(10L),
                currentSongId = 10L,
                currentIndex = 0,
                positionMs = 0L,
                shuffleEnabled = false,
                repeatMode = 0,
                shuffleOrder = listOf(0),
            ),
        )

        repository.clearPlaybackSnapshot()

        assertNull(repository.loadPlaybackSnapshot())
    }

    @Test
    fun sortPrefs_roundTripFoldersTab() = runBlocking {
        val sort = LibrarySort(SortField.NewlyAdded, ascending = false)
        repository.saveSort(LibraryTab.Folders, sort)
        assertEquals(mapOf(LibraryTab.Folders to sort), repository.loadSorts())
    }

    @Test
    fun clearingSorts_removesStoredSorts() = runBlocking {
        repository.saveSort(LibraryTab.Folders, LibrarySort(SortField.NewlyAdded, ascending = false))
        repository.clearSorts()
        assertEquals(emptyMap<LibraryTab, LibrarySort>(), repository.loadSorts())
    }
}

private class FakeLibraryPreferencesDao : LibraryPreferencesDao {
    private var snapshot: PlaybackSnapshotEntity? = null
    private val sorts = mutableMapOf<String, LibrarySortEntity>()

    override suspend fun getSortPrefs(): List<LibrarySortEntity> = sorts.values.toList()

    override suspend fun upsertSortPref(entity: LibrarySortEntity) {
        sorts[entity.tab] = entity
    }

    override suspend fun clearSortPrefs() {
        sorts.clear()
    }

    override suspend fun getPlaybackSnapshot(): PlaybackSnapshotEntity? = snapshot

    override suspend fun upsertPlaybackSnapshot(entity: PlaybackSnapshotEntity) {
        snapshot = entity
    }

    override suspend fun clearPlaybackSnapshot() {
        snapshot = null
    }
}
