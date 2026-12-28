package com.xucenh.harmona.data

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import com.xucenh.harmona.R
import com.xucenh.harmona.diagnostics.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface SongDeleteResult {
    data object Deleted : SongDeleteResult
    data class UserActionRequired(val intentSender: IntentSender) : SongDeleteResult
    data object Failed : SongDeleteResult
}

object MusicLibrary {
    private val albumArtBaseUri: Uri = "content://media/external/audio/albumart".toUri()

    suspend fun deleteSong(context: Context, song: Song): SongDeleteResult =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                deleteSongWithUserAction(context, song)
            } else {
                deleteSongDirect(context, song)
            }
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteSongWithUserAction(context: Context, song: Song): SongDeleteResult =
        try {
            val deleted = context.contentResolver.delete(song.contentUri, null, null)
            if (deleted > 0) {
                SongDeleteResult.Deleted
            } else {
                AppLog.warn("Library", "Delete returned no rows for song id=${song.id} title=${song.title}")
                SongDeleteResult.Failed
            }
        } catch (e: RecoverableSecurityException) {
            SongDeleteResult.UserActionRequired(e.userAction.actionIntent.intentSender)
        } catch (e: Exception) {
            AppLog.error("Library", "Failed to delete song id=${song.id} title=${song.title}", e)
            SongDeleteResult.Failed
        }

    private fun deleteSongDirect(context: Context, song: Song): SongDeleteResult =
        try {
            val deleted = context.contentResolver.delete(song.contentUri, null, null)
            if (deleted > 0) {
                SongDeleteResult.Deleted
            } else {
                AppLog.warn("Library", "Delete returned no rows for song id=${song.id} title=${song.title}")
                SongDeleteResult.Failed
            }
        } catch (e: Exception) {
            AppLog.error("Library", "Failed to delete song id=${song.id} title=${song.title}", e)
            SongDeleteResult.Failed
        }

    suspend fun load(context: Context): List<Song> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                // Android 11+ MediaProvider exposes `genre` on the audio table.
                loadSongs(context, includeGenreColumn = true, genreBySongId = null)
            } catch (e: IllegalArgumentException) {
                // Some OEM providers still reject the column; use the legacy path.
                AppLog.warn("Library", "MediaStore rejected the genre column; using legacy queries", e)
                loadLegacy(context)
            }
        } else {
            // Android 10 and older reject `genre` in the audio projection
            // ("Invalid column genre"), so use the separate genre tables.
            loadLegacy(context)
        }
    }

    private fun loadLegacy(context: Context): List<Song> {
        val genreBySongId = loadGenresBySongId(context.contentResolver)
        return loadSongs(context, includeGenreColumn = false, genreBySongId = genreBySongId)
    }

    @Suppress("DEPRECATION")
    private fun loadSongs(
        context: Context,
        includeGenreColumn: Boolean,
        genreBySongId: Map<Long, String>?,
    ): List<Song> {
        val resolver = context.contentResolver
        val unknownGenre = context.getString(R.string.unknown_genre)
        val useRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val legacyRoot = if (useRelativePath) {
            null
        } else {
            Environment.getExternalStorageDirectory().absolutePath
        }
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            if (includeGenreColumn) add(MediaStore.Audio.AudioColumns.GENRE)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (useRelativePath) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()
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
            val genreColumn = if (includeGenreColumn) {
                cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.GENRE)
            } else {
                -1
            }
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val folderPathColumn = cursor.getColumnIndex(
                if (useRelativePath) {
                    MediaStore.Audio.Media.RELATIVE_PATH
                } else {
                    MediaStore.Audio.Media.DATA
                },
            )

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val albumId = cursor.getLong(albumIdColumn)
                val genre = if (includeGenreColumn) {
                    cursor.getString(genreColumn).orUnknown(unknownGenre)
                } else {
                    genreBySongId?.get(id) ?: unknownGenre
                }
                songs += Song(
                    id = id,
                    title = cursor.getString(titleColumn).orUnknown(context.getString(R.string.unknown_title)),
                    artist = cursor.getString(artistColumn).orUnknown(context.getString(R.string.unknown_artist)),
                    album = cursor.getString(albumColumn).orUnknown(context.getString(R.string.unknown_album)),
                    genre = genre,
                    albumId = albumId,
                    durationMs = cursor.getLong(durationColumn).coerceAtLeast(0L),
                    dateAddedSeconds = cursor.getLong(dateAddedColumn),
                    contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                    artworkUri = albumId.takeIf { it > 0 }?.let {
                        ContentUris.withAppendedId(albumArtBaseUri, it)
                    },
                    folderPath = if (folderPathColumn >= 0) {
                        val rawPath = cursor.getString(folderPathColumn)
                        if (useRelativePath) {
                            normalizeFolderPath(rawPath)
                        } else {
                            folderPathFromLegacyData(rawPath, legacyRoot)
                        }
                    } else {
                        null
                    },
                )
            }
        }
        return songs
    }

    private fun loadGenresBySongId(resolver: ContentResolver): Map<Long, String> {
        val genreBySongId = HashMap<Long, String>()
        try {
            val genres = mutableListOf<Pair<Long, String>>()
            resolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                while (cursor.moveToNext()) {
                    val genreId = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn)
                    if (genreId <= 0L || name.isNullOrBlank() || name == MediaStore.UNKNOWN_STRING) continue
                    genres += genreId to name
                }
            }
            genres.sortBy { it.second.lowercase() }
            for ((genreId, name) in genres) {
                try {
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                    resolver.query(
                        membersUri,
                        arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                        null,
                        null,
                        null,
                    )?.use { members ->
                        val audioIdColumn = members.getColumnIndexOrThrow(
                            MediaStore.Audio.Genres.Members.AUDIO_ID,
                        )
                        while (members.moveToNext()) {
                            genreBySongId.putIfAbsent(members.getLong(audioIdColumn), name)
                        }
                    }
                } catch (e: Exception) {
                    // Keep loading the remaining genres if one entry is malformed.
                    AppLog.warn("Library", "Failed to load members for genre id=$genreId", e)
                }
            }
        } catch (e: Exception) {
            // Genres are optional metadata; never fail the whole library load.
            AppLog.warn("Library", "Failed to load genre metadata; continuing without genres", e)
        }
        return genreBySongId
    }

    private fun String?.orUnknown(fallback: String): String =
        if (isNullOrBlank() || this == MediaStore.UNKNOWN_STRING) fallback else this
}
