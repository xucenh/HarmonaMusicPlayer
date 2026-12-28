package com.xucenh.harmona.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.LibrarySearchResults
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.PlaylistSearchResult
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

internal fun buildArtistSelectionMenuData(artists: List<ArtistCollection>): SelectionMenuData {
    val resolvedSongs = artists.flatMap { it.songs }.distinctByKey { it.id }
    val availability = selectionDeleteAvailability(
        kind = SelectionKind.Artists,
        itemCount = artists.size,
        editablePlaylistCount = 0,
    )
    return SelectionMenuData(
        kind = SelectionKind.Artists,
        itemCount = artists.size,
        songs = resolvedSongs,
        delete = if (availability == SelectionDeleteAvailability.Enabled) {
            artists.singleOrNull()?.let { collection ->
                SelectionDelete.Songs(collection.songs.distinctByKey { it.id })
            }
        } else {
            null
        },
        deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
    )
}

internal fun buildGenreSelectionMenuData(genres: List<GenreCollection>): SelectionMenuData {
    val resolvedSongs = genres.flatMap { it.songs }.distinctByKey { it.id }
    return SelectionMenuData(
        kind = SelectionKind.Genres,
        itemCount = genres.size,
        songs = resolvedSongs,
        delete = null,
        deleteEnabled = false,
    )
}

internal fun buildFolderSelectionMenuData(folders: List<FolderCollection>): SelectionMenuData {
    val resolvedSongs = folders.flatMap { it.songs }.distinctByKey { it.id }
    return SelectionMenuData(
        kind = SelectionKind.Folders,
        itemCount = folders.size,
        songs = resolvedSongs,
        delete = null,
        deleteEnabled = false,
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
    folders: List<FolderCollection>,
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
        buildArtistSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    LibraryView.Genre -> {
        val byKey = genres.associateBy(::genreSelectionKey)
        buildGenreSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    LibraryView.Folders -> {
        val byKey = folders.associateBy(::folderSelectionKey)
        buildFolderSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    LibraryView.Playlists -> {
        val byKey = playlists.associateBy(::playlistSelectionKey)
        buildPlaylistSelectionMenuData(keys.mapNotNull(byKey::get), allSongs)
    }
}

private sealed interface SearchSelectionItem {
    val kind: SelectionKind
    val songs: List<Song>

    data class SongItem(val song: Song) : SearchSelectionItem {
        override val kind: SelectionKind get() = SelectionKind.Songs
        override val songs: List<Song> get() = listOf(song)
    }

    data class AlbumItem(val album: AlbumCollection) : SearchSelectionItem {
        override val kind: SelectionKind get() = SelectionKind.Albums
        override val songs: List<Song> get() = album.songs
    }

    data class ArtistItem(val artist: ArtistCollection) : SearchSelectionItem {
        override val kind: SelectionKind get() = SelectionKind.Artists
        override val songs: List<Song> get() = artist.songs
    }

    data class GenreItem(val genre: GenreCollection) : SearchSelectionItem {
        override val kind: SelectionKind get() = SelectionKind.Genres
        override val songs: List<Song> get() = genre.songs
    }

    data class PlaylistItem(val playlist: PlaylistSearchResult) : SearchSelectionItem {
        override val kind: SelectionKind get() = SelectionKind.Playlists
        override val songs: List<Song> get() = playlist.songs
    }
}

private fun buildSearchAllSelectionMenuData(
    keys: List<String>,
    results: LibrarySearchResults,
): SelectionMenuData {
    val songsByKey = results.songs.associateBy { songSelectionKey(it.id) }
    val albumsByKey = results.albums.associateBy(::albumSelectionKey)
    val artistsByKey = results.artists.associateBy(::artistSelectionKey)
    val genresByKey = results.genres.associateBy(::genreSelectionKey)
    val playlistsByKey = results.playlists.associateBy { playlistSelectionKey(it.playlist) }

    val selected = ArrayList<SearchSelectionItem>(keys.size)
    keys.forEach { key ->
        songsByKey[key]?.let { selected += SearchSelectionItem.SongItem(it) }
            ?: albumsByKey[key]?.let { selected += SearchSelectionItem.AlbumItem(it) }
            ?: artistsByKey[key]?.let { selected += SearchSelectionItem.ArtistItem(it) }
            ?: genresByKey[key]?.let { selected += SearchSelectionItem.GenreItem(it) }
            ?: playlistsByKey[key]?.let { selected += SearchSelectionItem.PlaylistItem(it) }
    }
    val resolvedSongs = selected.flatMap { it.songs }.distinctByKey { it.id }
    val kinds = selected.map { it.kind }
    val availability = searchAllSelectionDeleteAvailability(
        kinds = kinds,
        singlePlaylistEditable = (selected.singleOrNull() as? SearchSelectionItem.PlaylistItem)
            ?.playlist?.playlist?.isDevice == false,
    )
    val delete = when {
        selected.isNotEmpty() && selected.all { it.kind == SelectionKind.Songs } ->
            SelectionDelete.Songs(resolvedSongs)

        availability == SelectionDeleteAvailability.Disabled &&
            selected.singleOrNull()?.kind == SelectionKind.Playlists ->
            SelectionDelete.Playlists(emptyList())

        availability == SelectionDeleteAvailability.Enabled && selected.size == 1 -> {
            when (val only = selected.single()) {
                is SearchSelectionItem.SongItem -> SelectionDelete.Songs(listOf(only.song))
                is SearchSelectionItem.AlbumItem -> SelectionDelete.Songs(
                    only.album.songs.distinctByKey { it.id },
                )
                is SearchSelectionItem.ArtistItem -> SelectionDelete.Songs(
                    only.artist.songs.distinctByKey { it.id },
                )
                is SearchSelectionItem.PlaylistItem -> SelectionDelete.Playlists(
                    listOf(only.playlist.playlist),
                )
                is SearchSelectionItem.GenreItem -> null
            }
        }

        else -> null
    }
    return SelectionMenuData(
        kind = kinds.distinct().singleOrNull() ?: SelectionKind.Mixed,
        itemCount = selected.size,
        songs = resolvedSongs,
        delete = delete,
        deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
    )
}

internal fun buildSearchSelectionMenuData(
    view: SearchView,
    keys: List<String>,
    results: LibrarySearchResults,
    allSongs: List<Song>,
): SelectionMenuData = when (view) {
    SearchView.All -> buildSearchAllSelectionMenuData(keys, results)

    SearchView.Songs -> {
        val byKey = results.songs.associateBy { songSelectionKey(it.id) }
        buildSongSelectionMenuData(resolveSelectedSongs(keys, byKey))
    }

    SearchView.Albums -> {
        val byKey = results.albums.associateBy(::albumSelectionKey)
        buildAlbumSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    SearchView.Artists -> {
        val byKey = results.artists.associateBy(::artistSelectionKey)
        buildArtistSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    SearchView.Genre -> {
        val byKey = results.genres.associateBy(::genreSelectionKey)
        buildGenreSelectionMenuData(keys.mapNotNull(byKey::get))
    }

    SearchView.Playlists -> {
        val byKey = results.playlists.associateBy { playlistSelectionKey(it.playlist) }
        buildPlaylistSelectionMenuData(
            selected = keys.mapNotNull(byKey::get).map { it.playlist },
            allSongs = allSongs,
        )
    }
}

@Composable
internal fun selectionMenuTitle(kind: SelectionKind, count: Int): String = when (kind) {
    SelectionKind.Songs -> pluralStringResource(R.plurals.selection_songs_selected, count, count)
    SelectionKind.Albums -> pluralStringResource(R.plurals.selection_albums_selected, count, count)
    SelectionKind.Artists -> pluralStringResource(R.plurals.selection_artists_selected, count, count)
    SelectionKind.Genres -> pluralStringResource(R.plurals.selection_genres_selected, count, count)
    SelectionKind.Folders -> pluralStringResource(R.plurals.selection_folders_selected, count, count)
    SelectionKind.Playlists -> pluralStringResource(R.plurals.selection_playlists_selected, count, count)
    SelectionKind.Mixed -> pluralStringResource(R.plurals.selection_items_selected, count, count)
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
