package com.xucenh.harmona.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.net.toUri
import com.xucenh.harmona.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MusicLibrary {
    private val albumArtBaseUri: Uri = "content://media/external/audio/albumart".toUri()

    suspend fun load(context: Context): List<Song> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.AudioColumns.GENRE,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val songs = mutableListOf<Song>()
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val genreColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.GENRE)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val albumId = cursor.getLong(albumIdColumn)
                songs += Song(
                    id = id,
                    title = cursor.getString(titleColumn).orUnknown(context.getString(R.string.unknown_title)),
                    artist = cursor.getString(artistColumn).orUnknown(context.getString(R.string.unknown_artist)),
                    album = cursor.getString(albumColumn).orUnknown(context.getString(R.string.unknown_album)),
                    genre = cursor.getString(genreColumn).orUnknown(context.getString(R.string.unknown_genre)),
                    albumId = albumId,
                    durationMs = cursor.getLong(durationColumn).coerceAtLeast(0L),
                    dateAddedSeconds = cursor.getLong(dateAddedColumn),
                    contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                    artworkUri = albumId.takeIf { it > 0 }?.let {
                        ContentUris.withAppendedId(albumArtBaseUri, it)
                    },
                )
            }
        }
        songs
    }

    private fun String?.orUnknown(fallback: String): String =
        if (isNullOrBlank() || this == MediaStore.UNKNOWN_STRING) fallback else this
}
