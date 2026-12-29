package com.xucenh.harmona.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PlaybackSnapshot(
    val queueIds: List<Long>,
    val currentSongId: Long,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

class LibraryPreferencesRepository(private val dao: LibraryPreferencesDao) {
    private val snapshotSaveMutex = Mutex()

    suspend fun loadSorts(): Map<LibraryTab, LibrarySort> =
        dao.getSortPrefs().mapNotNull { entity ->
            val tab = LibraryTab.entries.firstOrNull { it.name == entity.tab } ?: return@mapNotNull null
            val field = SortField.entries.firstOrNull { it.name == entity.field } ?: return@mapNotNull null
            tab to LibrarySort(field = field, ascending = entity.ascending)
        }.toMap()

    suspend fun saveSort(tab: LibraryTab, sort: LibrarySort) {
        dao.upsertSortPref(
            LibrarySortEntity(
                tab = tab.name,
                field = sort.field.name,
                ascending = sort.ascending,
            ),
        )
    }

    suspend fun clearSorts() = dao.clearSortPrefs()

    suspend fun loadPlaybackSnapshot(): PlaybackSnapshot? {
        val entity = dao.getPlaybackSnapshot() ?: return null
        val queueIds = entity.queueIds
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
        if (queueIds.isEmpty()) return null
        return PlaybackSnapshot(
            queueIds = queueIds,
            currentSongId = entity.currentSongId,
            currentIndex = entity.currentIndex,
            positionMs = entity.positionMs,
            shuffleEnabled = entity.shuffleEnabled,
            repeatMode = entity.repeatMode,
        )
    }

    suspend fun savePlaybackSnapshot(snapshot: PlaybackSnapshot) = snapshotSaveMutex.withLock {
        dao.upsertPlaybackSnapshot(
            PlaybackSnapshotEntity(
                queueIds = snapshot.queueIds.joinToString(","),
                currentSongId = snapshot.currentSongId,
                currentIndex = snapshot.currentIndex,
                positionMs = snapshot.positionMs,
                shuffleEnabled = snapshot.shuffleEnabled,
                repeatMode = snapshot.repeatMode,
            ),
        )
    }

    suspend fun clearPlaybackSnapshot() = snapshotSaveMutex.withLock {
        dao.clearPlaybackSnapshot()
    }
}
