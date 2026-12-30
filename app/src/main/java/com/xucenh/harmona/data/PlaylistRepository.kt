package com.xucenh.harmona.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class PlaylistRepository(private val dao: PlaylistDao) {
    val playlists: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observePlaylistSongs(),
    ) { playlists, members ->
        val songsByPlaylist = members.groupBy({ it.playlistId }, { it.songId })
        playlists.map { entity ->
            Playlist(
                id = entity.id,
                name = entity.name,
                dateAddedSeconds = entity.createdAt / 1000,
                songIds = songsByPlaylist[entity.id].orEmpty(),
            )
        }
    }

    suspend fun create(name: String): Long =
        dao.insertPlaylist(
            PlaylistEntity(
                name = name.trim(),
                createdAt = System.currentTimeMillis(),
            ),
        )

    suspend fun addSongToPlaylists(songId: Long, playlistIds: List<Long>) {
        playlistIds.distinct().forEach { playlistId ->
            addSongs(playlistId, listOf(songId))
        }
    }

    suspend fun addSongs(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        val existing = dao.songIdsForPlaylist(playlistId).toSet()
        val newIds = songIds.distinct().filterNot { it in existing }
        if (newIds.isEmpty()) return
        val start = dao.nextPosition(playlistId)
        val now = System.currentTimeMillis()
        dao.insertPlaylistSongs(
            newIds.mapIndexed { index, songId ->
                PlaylistSongEntity(
                    playlistId = playlistId,
                    songId = songId,
                    position = start + index,
                    addedAt = now,
                )
            },
        )
    }

    suspend fun removeSong(songId: Long) {
        dao.removeSong(songId)
    }

    suspend fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>) {
        val ids = songIds.distinct()
        if (ids.isEmpty()) return
        dao.removeSongsFromPlaylist(playlistId, ids)
    }

    suspend fun moveSong(playlistId: Long, fromSongId: Long, toSongId: Long) {
        if (fromSongId == toSongId) return
        val rows = dao.playlistSongs(playlistId).toMutableList()
        val fromIndex = rows.indexOfFirst { it.songId == fromSongId }
        val toIndex = rows.indexOfFirst { it.songId == toSongId }
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return
        rows.add(toIndex, rows.removeAt(fromIndex))
        var changed = false
        val updated = rows.mapIndexed { index, row ->
            if (row.position != index) {
                changed = true
                row.copy(position = index)
            } else {
                row
            }
        }
        if (changed) dao.updatePlaylistSongs(updated)
    }

    suspend fun deletePlaylists(playlistIds: List<Long>) {
        val ids = playlistIds.distinct()
        if (ids.isEmpty()) return
        dao.deletePlaylistSongs(ids)
        dao.deletePlaylists(ids)
    }
}
