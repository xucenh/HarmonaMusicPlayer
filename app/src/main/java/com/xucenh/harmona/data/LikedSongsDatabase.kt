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

@Database(entities = [LikedSongEntity::class], version = 1, exportSchema = false)
abstract class LikedSongsDatabase : RoomDatabase() {
    abstract fun likedSongsDao(): LikedSongsDao

    companion object {
        private const val DATABASE_NAME = "harmona-likes.db"

        @Volatile
        private var instance: LikedSongsDatabase? = null

        fun getInstance(context: Context): LikedSongsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LikedSongsDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
