package com.xucenh.harmona.ui.library

import androidx.compose.runtime.mutableStateListOf
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.Song
import java.util.Locale

internal class SelectionState {
    private val selectedKeys = mutableStateListOf<String>()

    val isActive: Boolean
        get() = selectedKeys.isNotEmpty()

    val count: Int
        get() = selectedKeys.size

    fun numberFor(key: String): Int? {
        val index = selectedKeys.indexOf(key)
        return if (index >= 0) index + 1 else null
    }

    fun toggle(key: String) {
        val index = selectedKeys.indexOf(key)
        if (index >= 0) {
            selectedKeys.removeAt(index)
        } else {
            selectedKeys.add(key)
        }
    }

    fun selectAll(keys: List<String>) {
        selectedKeys.clear()
        selectedKeys.addAll(keys)
    }

    fun retain(validKeys: Set<String>) {
        for (index in selectedKeys.lastIndex downTo 0) {
            if (selectedKeys[index] !in validKeys) selectedKeys.removeAt(index)
        }
    }

    fun clear() {
        selectedKeys.clear()
    }

    fun selectedKeys(): List<String> = selectedKeys.toList()
}

internal enum class SelectionKind {
    Songs,
    Albums,
    Artists,
    Genres,
    Playlists,
    Folders,
    Mixed,
}

internal enum class SelectionDeleteAvailability {
    Hidden,
    Enabled,
    Disabled,
}

internal fun selectionDeleteAvailability(
    kind: SelectionKind,
    itemCount: Int,
    editablePlaylistCount: Int,
): SelectionDeleteAvailability = when (kind) {
    SelectionKind.Songs -> SelectionDeleteAvailability.Enabled
    SelectionKind.Albums,
    SelectionKind.Artists,
    -> if (itemCount == 1) {
        SelectionDeleteAvailability.Enabled
    } else {
        SelectionDeleteAvailability.Hidden
    }

    SelectionKind.Genres,
    SelectionKind.Folders,
    SelectionKind.Mixed,
    -> SelectionDeleteAvailability.Hidden

    SelectionKind.Playlists -> if (editablePlaylistCount > 0) {
        SelectionDeleteAvailability.Enabled
    } else {
        SelectionDeleteAvailability.Disabled
    }
}

internal fun searchAllSelectionDeleteAvailability(
    kinds: List<SelectionKind>,
    singlePlaylistEditable: Boolean,
): SelectionDeleteAvailability = when {
    kinds.isEmpty() -> SelectionDeleteAvailability.Hidden
    kinds.all { it == SelectionKind.Songs } -> SelectionDeleteAvailability.Enabled
    kinds.size == 1 -> when (kinds.single()) {
        SelectionKind.Genres,
        SelectionKind.Folders,
        SelectionKind.Mixed,
        -> SelectionDeleteAvailability.Hidden

        SelectionKind.Playlists -> if (singlePlaylistEditable) {
            SelectionDeleteAvailability.Enabled
        } else {
            SelectionDeleteAvailability.Disabled
        }

        SelectionKind.Songs,
        SelectionKind.Albums,
        SelectionKind.Artists,
        -> SelectionDeleteAvailability.Enabled
    }

    else -> SelectionDeleteAvailability.Hidden
}

internal fun songSelectionKey(songId: Long): String = "song:$songId"

internal fun AlbumCollection.detailKey(): String =
    if (id > 0L) "id:$id" else "name:${name.lowercase(Locale.ROOT)}"

internal fun ArtistCollection.detailKey(): String = name.lowercase(Locale.ROOT)

internal fun GenreCollection.detailKey(): String = name.lowercase(Locale.ROOT)

internal fun albumSelectionKey(album: AlbumCollection): String = "album:${album.detailKey()}"

internal fun artistSelectionKey(artist: ArtistCollection): String = "artist:${artist.detailKey()}"

internal fun genreSelectionKey(genre: GenreCollection): String = "genre:${genre.detailKey()}"

internal fun FolderCollection.detailKey(): String = when (path) {
    null -> "unknown"
    "" -> "root"
    else -> "path:$path"
}

internal fun folderSelectionKey(folder: FolderCollection): String = "folder:${folder.detailKey()}"

internal fun playlistSelectionKey(playlist: Playlist): String = "playlist:${playlist.key}"

internal fun <T> List<T>.distinctByKey(key: (T) -> Any?): List<T> {
    val seen = HashSet<Any?>()
    return filter { seen.add(key(it)) }
}

internal fun <T> resolveSelectedItems(
    keys: List<String>,
    itemsByKey: Map<String, T>,
    id: (T) -> Any?,
): List<T> {
    val seen = HashSet<Any?>()
    val result = ArrayList<T>(keys.size)
    keys.forEach { key ->
        itemsByKey[key]?.let { item ->
            if (seen.add(id(item))) result.add(item)
        }
    }
    return result
}

internal fun resolveSelectedSongs(
    keys: List<String>,
    songsByKey: Map<String, Song>,
): List<Song> = resolveSelectedItems(keys, songsByKey) { it.id }

internal fun <T> playlistItemsForSelection(
    playlists: List<Playlist>,
    itemsById: Map<Long, T>,
): List<T> {
    val seen = HashSet<Long>()
    val result = ArrayList<T>()
    playlists.forEach { playlist ->
        playlist.songIds.forEach { songId ->
            if (seen.add(songId)) {
                itemsById[songId]?.let(result::add)
            }
        }
    }
    return result
}
