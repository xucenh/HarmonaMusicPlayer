package com.xucenh.harmona.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.xucenh.harmona.R
import com.xucenh.harmona.diagnostics.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION")
object MediaStorePlaylists {
    suspend fun load(context: Context, songs: List<Song>): List<Playlist> =
        withContext(Dispatchers.IO) {
            if (songs.isEmpty()) return@withContext emptyList()
            val librarySongIds = songs.mapTo(HashSet(songs.size)) { it.id }
            val resolver = context.contentResolver
            val unknownName = context.getString(R.string.unknown_playlist)
            val playlists = mutableListOf<Playlist>()
            try {
                resolver.query(
                    playlistsUri(),
                    arrayOf(
                        MediaStore.Audio.Playlists._ID,
                        MediaStore.Audio.Playlists.NAME,
                        MediaStore.Audio.Playlists.DATE_ADDED,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Playlists._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Playlists.NAME)
                    val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Playlists.DATE_ADDED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        if (id <= 0L) continue
                        val name = cursor.getString(nameColumn)
                            ?.takeIf { it.isNotBlank() }
                            ?: unknownName
                        playlists += Playlist(
                            id = id,
                            name = name,
                            dateAddedSeconds = cursor.getLong(dateColumn).coerceAtLeast(0L),
                            songIds = loadSongIds(resolver, id, librarySongIds),
                            isDevice = true,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Device playlists are optional; never fail the library load.
                AppLog.warn("Playlists", "Failed to load device playlists", e)
            }
            playlists
        }

    private fun playlistsUri(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Playlists.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI
        }

    private fun membersUri(playlistId: Long): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Playlists.Members.getContentUri(
                MediaStore.VOLUME_EXTERNAL,
                playlistId,
            )
        } else {
            MediaStore.Audio.Playlists.Members.getContentUri("external", playlistId)
        }

    private fun loadSongIds(
        resolver: ContentResolver,
        playlistId: Long,
        librarySongIds: Set<Long>,
    ): List<Long> {
        val songIds = LinkedHashSet<Long>()
        try {
            resolver.query(
                membersUri(playlistId),
                arrayOf(MediaStore.Audio.Playlists.Members.AUDIO_ID),
                null,
                null,
                MediaStore.Audio.Playlists.Members.DEFAULT_SORT_ORDER,
            )?.use { cursor ->
                val audioIdColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Playlists.Members.AUDIO_ID,
                )
                while (cursor.moveToNext()) {
                    val songId = cursor.getLong(audioIdColumn)
                    if (songId in librarySongIds) songIds += songId
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Skip playlists whose members the provider can't read.
            AppLog.warn("Playlists", "Failed to read members of device playlist id=$playlistId", e)
        }
        return songIds.toList()
    }
}
