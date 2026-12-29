package com.xucenh.harmona.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "library_sort_prefs")
data class LibrarySortEntity(
    @PrimaryKey
    @ColumnInfo(name = "tab")
    val tab: String,
    @ColumnInfo(name = "sort_field")
    val field: String,
    @ColumnInfo(name = "ascending")
    val ascending: Boolean,
)

@Entity(tableName = "playback_snapshot")
data class PlaybackSnapshotEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "queue_ids")
    val queueIds: String,
    @ColumnInfo(name = "current_song_id")
    val currentSongId: Long,
    @ColumnInfo(name = "current_index")
    val currentIndex: Int,
    @ColumnInfo(name = "position_ms")
    val positionMs: Long,
    @ColumnInfo(name = "shuffle_enabled")
    val shuffleEnabled: Boolean,
    @ColumnInfo(name = "repeat_mode")
    val repeatMode: Int,
    @ColumnInfo(name = "shuffle_order", defaultValue = "''")
    val shuffleOrder: String = "",
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Dao
interface LibraryPreferencesDao {
    @Query("SELECT * FROM library_sort_prefs")
    suspend fun getSortPrefs(): List<LibrarySortEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSortPref(entity: LibrarySortEntity)

    @Query("DELETE FROM library_sort_prefs")
    suspend fun clearSortPrefs()

    @Query("SELECT * FROM playback_snapshot WHERE id = 1")
    suspend fun getPlaybackSnapshot(): PlaybackSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaybackSnapshot(entity: PlaybackSnapshotEntity)

    @Query("DELETE FROM playback_snapshot")
    suspend fun clearPlaybackSnapshot()
}
