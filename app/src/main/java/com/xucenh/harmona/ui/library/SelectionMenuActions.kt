package com.xucenh.harmona.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.Song

internal sealed interface SelectionDelete {
    data class Songs(val songs: List<Song>) : SelectionDelete
    data class Playlists(val playlists: List<Playlist>) : SelectionDelete
}

internal data class SelectionMenuData(
    val kind: SelectionKind,
    val itemCount: Int,
    val songs: List<Song>,
    val delete: SelectionDelete?,
    val deleteEnabled: Boolean,
)

internal fun buildSongSelectionMenuData(songs: List<Song>): SelectionMenuData {
    val selected = songs.distinctByKey { it.id }
    val availability = selectionDeleteAvailability(
        kind = SelectionKind.Songs,
        itemCount = selected.size,
        editablePlaylistCount = 0,
    )
    return SelectionMenuData(
        kind = SelectionKind.Songs,
        itemCount = selected.size,
        songs = selected,
        delete = SelectionDelete.Songs(selected),
        deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
    )
}

internal fun buildAlbumSelectionMenuData(albums: List<AlbumCollection>): SelectionMenuData {
    val resolvedSongs = albums.flatMap { it.songs }.distinctByKey { it.id }
    val availability = selectionDeleteAvailability(
        kind = SelectionKind.Albums,
        itemCount = albums.size,
        editablePlaylistCount = 0,
    )
    return SelectionMenuData(
        kind = SelectionKind.Albums,
        itemCount = albums.size,
        songs = resolvedSongs,
        delete = if (availability == SelectionDeleteAvailability.Enabled) {
            albums.singleOrNull()?.let { album ->
                SelectionDelete.Songs(album.songs.distinctByKey { it.id })
            }
        } else {
            null
        },
        deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
    )
}

internal fun buildPlaylistSelectionMenuData(
    selected: List<Playlist>,
    allSongs: List<Song>,
): SelectionMenuData {
    val songsById = allSongs.associateBy { it.id }
    val resolvedSongs = playlistItemsForSelection(selected, songsById)
        .distinctByKey { it.id }
    val editable = selected.filterNot { it.isDevice }
    val availability = selectionDeleteAvailability(
        kind = SelectionKind.Playlists,
        itemCount = selected.size,
        editablePlaylistCount = editable.size,
    )
    return SelectionMenuData(
        kind = SelectionKind.Playlists,
        itemCount = selected.size,
        songs = resolvedSongs,
        delete = SelectionDelete.Playlists(editable),
        deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
    )
}

internal fun buildSelectionMenuData(
    view: LibraryView,
    keys: List<String>,
    tracks: List<Song>,
    favorites: List<Song>,
    albums: List<AlbumCollection>,
    artists: List<ArtistCollection>,
    genres: List<GenreCollection>,
    playlists: List<Playlist>,
    allSongs: List<Song>,
): SelectionMenuData = when (view) {
    LibraryView.Tracks,
    LibraryView.Favorite,
    -> {
        val source = if (view == LibraryView.Tracks) tracks else favorites
        val byKey = source.associateBy { songSelectionKey(it.id) }
        buildSongSelectionMenuData(resolveSelectedSongs(keys, byKey))
    }

    LibraryView.Albums -> {
        val byKey = albums.associateBy(::albumSelectionKey)
        buildAlbumSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    LibraryView.Artists -> {
        val byKey = artists.associateBy(::artistSelectionKey)
        val selected = keys.mapNotNull(byKey::get)
        val resolvedSongs = selected.flatMap { it.songs }.distinctByKey { it.id }
        val availability = selectionDeleteAvailability(
            kind = SelectionKind.Artists,
            itemCount = selected.size,
            editablePlaylistCount = 0,
        )
        SelectionMenuData(
            kind = SelectionKind.Artists,
            itemCount = selected.size,
            songs = resolvedSongs,
            delete = if (availability == SelectionDeleteAvailability.Enabled) {
                selected.singleOrNull()?.let { collection ->
                    SelectionDelete.Songs(collection.songs.distinctByKey { it.id })
                }
            } else {
                null
            },
            deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
        )
    }

    LibraryView.Genre -> {
        val byKey = genres.associateBy(::genreSelectionKey)
        val selected = keys.mapNotNull(byKey::get)
        val resolvedSongs = selected.flatMap { it.songs }.distinctByKey { it.id }
        SelectionMenuData(
            kind = SelectionKind.Genres,
            itemCount = selected.size,
            songs = resolvedSongs,
            delete = null,
            deleteEnabled = false,
        )
    }

    LibraryView.Playlists -> {
        val byKey = playlists.associateBy(::playlistSelectionKey)
        buildPlaylistSelectionMenuData(keys.mapNotNull(byKey::get), allSongs)
    }
}

@Composable
internal fun selectionMenuTitle(kind: SelectionKind, count: Int): String = when (kind) {
    SelectionKind.Songs -> pluralStringResource(R.plurals.selection_songs_selected, count, count)
    SelectionKind.Albums -> pluralStringResource(R.plurals.selection_albums_selected, count, count)
    SelectionKind.Artists -> pluralStringResource(R.plurals.selection_artists_selected, count, count)
    SelectionKind.Genres -> pluralStringResource(R.plurals.selection_genres_selected, count, count)
    SelectionKind.Playlists -> pluralStringResource(R.plurals.selection_playlists_selected, count, count)
}

@Composable
internal fun SelectionActionMenuSheet(
    data: SelectionMenuData,
    title: String,
    onDismissRequest: () -> Unit,
    onDone: () -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onShareSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onDeletePlaylists: (List<Playlist>) -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    val songs = data.songs
    SelectionMenuSheet(
        title = title,
        onDismissRequest = onDismissRequest,
        onPlay = {
            onDone()
            onSongClick(songs, 0)
        },
        onShuffle = {
            onDone()
            onShufflePlay(songs)
        },
        onAddToQueue = {
            onDone()
            onAddToQueue(songs)
        },
        onPlayNext = {
            onDone()
            onPlayNext(songs)
        },
        onAddToPlaylist = {
            onDone()
            onAddToPlaylist(songs)
        },
        onShare = {
            onDone()
            onShareSongs(songs)
        },
        onDelete = data.delete?.let { delete ->
            {
                onDone()
                when (delete) {
                    is SelectionDelete.Songs -> onDeleteSongs(delete.songs)
                    is SelectionDelete.Playlists -> onDeletePlaylists(delete.playlists)
                }
            }
        },
        onRemoveFromPlaylist = onRemoveFromPlaylist?.let { remove ->
            {
                onDone()
                remove()
            }
        },
        deleteEnabled = data.deleteEnabled,
        songActionsEnabled = songs.isNotEmpty(),
    )
}
