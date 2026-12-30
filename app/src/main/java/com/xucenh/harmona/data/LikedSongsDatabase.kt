package com.xucenh.harmona.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "liked_songs")
data class LikedSongEntity(
    @PrimaryKey
    @ColumnInfo(name = "song_id")
    val songId: Long,
    @ColumnInfo(name = "liked_at")
    val likedAt: Long,
)

@Dao
interface LikedSongsDao {
    @Query("SELECT song_id FROM liked_songs")
    fun observeLikedSongIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE song_id = :songId)")
    suspend fun isLiked(songId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun like(likedSong: LikedSongEntity)

    @Query("DELETE FROM liked_songs WHERE song_id = :songId")
    suspend fun unlike(songId: Long)
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "playlist_songs", primaryKeys = ["playlist_id", "song_id"])
data class PlaylistSongEntity(
    @ColumnInfo(name = "playlist_id")
    val playlistId: Long,
    @ColumnInfo(name = "song_id")
    val songId: Long,
    @ColumnInfo(name = "position")
    val position: Int,
    @ColumnInfo(name = "added_at")
    val addedAt: Long,
)

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY playlist_id ASC, position ASC, added_at ASC")
    fun observePlaylistSongs(): Flow<List<PlaylistSongEntity>>

    @Query(
        "SELECT song_id FROM playlist_songs WHERE playlist_id = :playlistId " +
            "ORDER BY position ASC, added_at ASC",
    )
    suspend fun songIdsForPlaylist(playlistId: Long): List<Long>

    @Query(
        "SELECT * FROM playlist_songs WHERE playlist_id = :playlistId " +
            "ORDER BY position ASC, added_at ASC",
    )
    suspend fun playlistSongs(playlistId: Long): List<PlaylistSongEntity>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSongs(songs: List<PlaylistSongEntity>)

    @Update
    suspend fun updatePlaylistSongs(songs: List<PlaylistSongEntity>)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlist_id = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Query("DELETE FROM playlist_songs WHERE song_id = :songId")
    suspend fun removeSong(songId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlist_id = :playlistId AND song_id IN (:songIds)")
    suspend fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>)

    @Query("DELETE FROM playlist_songs WHERE playlist_id IN (:playlistIds)")
    suspend fun deletePlaylistSongs(playlistIds: List<Long>)

    @Query("DELETE FROM playlists WHERE id IN (:playlistIds)")
    suspend fun deletePlaylists(playlistIds: List<Long>)
}

@Database(
    entities = [
        LikedSongEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        LibrarySortEntity::class,
        PlaybackSnapshotEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class LikedSongsDatabase : RoomDatabase() {
    abstract fun likedSongsDao(): LikedSongsDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun libraryPreferencesDao(): LibraryPreferencesDao

    companion object {
        private const val DATABASE_NAME = "harmona-likes.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_songs` (" +
                        "`playlist_id` INTEGER NOT NULL, " +
                        "`song_id` INTEGER NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`added_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlist_id`, `song_id`))",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `library_sort_prefs` (" +
                        "`tab` TEXT NOT NULL, " +
                        "`sort_field` TEXT NOT NULL, " +
                        "`ascending` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`tab`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playback_snapshot` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`queue_ids` TEXT NOT NULL, " +
                        "`current_song_id` INTEGER NOT NULL, " +
                        "`current_index` INTEGER NOT NULL, " +
                        "`position_ms` INTEGER NOT NULL, " +
                        "`shuffle_enabled` INTEGER NOT NULL, " +
                        "`repeat_mode` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `playback_snapshot` " +
                        "ADD COLUMN `shuffle_order` TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playback_snapshot_new` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`queue_ids` TEXT NOT NULL, " +
                        "`current_song_id` INTEGER NOT NULL, " +
                        "`current_index` INTEGER NOT NULL, " +
                        "`position_ms` INTEGER NOT NULL, " +
                        "`shuffle_enabled` INTEGER NOT NULL, " +
                        "`repeat_mode` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "INSERT INTO `playback_snapshot_new` " +
                        "(`id`, `queue_ids`, `current_song_id`, `current_index`, " +
                        "`position_ms`, `shuffle_enabled`, `repeat_mode`) " +
                        "SELECT `id`, `queue_ids`, `current_song_id`, `current_index`, " +
                        "`position_ms`, `shuffle_enabled`, `repeat_mode` " +
                        "FROM `playback_snapshot`",
                )
                db.execSQL("DROP TABLE `playback_snapshot`")
                db.execSQL(
                    "ALTER TABLE `playback_snapshot_new` RENAME TO `playback_snapshot`",
                )
            }
        }

        @Volatile
        private var instance: LikedSongsDatabase? = null

        fun getInstance(context: Context): LikedSongsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LikedSongsDatabase::class.java,
                    DATABASE_NAME,
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
    }
}
