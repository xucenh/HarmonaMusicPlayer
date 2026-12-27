package com.xucenh.harmona.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.sortFor
import com.xucenh.harmona.data.toAlbums
import com.xucenh.harmona.ui.components.PillTab
import com.xucenh.harmona.ui.components.PillTabRow

@Composable
internal fun AlbumDetail(
    album: AlbumCollection,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val sortState = rememberDetailSort()
    val sort = sortState.value
    val sortedSongs = remember(album.songs, sort) {
        album.songs.sortFor(sort)
    }
    val artistLabel = album.artists.singleOrNull() ?: stringResource(R.string.various_artists)
    CollectionDetailScaffold(
        title = album.name,
        subtitle = stringResource(
            R.string.collection_artist_and_songs,
            artistLabel,
            collectionSongCount(album.songCount),
        ),
        imageSong = album.songs.firstOrNull(),
        onPlay = { onSongClick(sortedSongs, 0) },
        onBack = onBack,
        actions = {
            DetailActionRow(
                onShuffle = { onShufflePlay(sortedSongs) },
                sort = sort,
                onSortSelected = { field -> sortState.value = sort.select(field) },
            )
        },
        activeListState = { listState },
        modifier = modifier,
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 128.dp),
            ) {
                itemsIndexed(
                    sortedSongs,
                    key = { _, song -> "album-song-${song.id}" },
                ) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentSongId(),
                        canLoadArtwork = { !listState.isScrollInProgress },
                        onClick = { onSongClick(sortedSongs, index) },
                        onMenuClick = { onSongMenuClick(sortedSongs, index) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                        showArtwork = false,
                    )
                }
            }
        },
    )
}

@Composable
internal fun GenreDetail(
    genre: GenreCollection,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val sortState = rememberDetailSort()
    val sort = sortState.value
    val sortedSongs = remember(genre.songs, sort) {
        genre.songs.sortFor(sort)
    }
    CollectionDetailScaffold(
        title = genre.name,
        subtitle = collectionSongCount(genre.songCount),
        imageSong = null,
        onPlay = { onSongClick(sortedSongs, 0) },
        onBack = onBack,
        actions = {
            DetailActionRow(
                onShuffle = { onShufflePlay(sortedSongs) },
                sort = sort,
                onSortSelected = { field -> sortState.value = sort.select(field) },
            )
        },
        activeListState = { listState },
        modifier = modifier,
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 128.dp),
            ) {
                itemsIndexed(
                    sortedSongs,
                    key = { _, song -> "genre-song-${song.id}" },
                ) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentSongId(),
                        canLoadArtwork = { !listState.isScrollInProgress },
                        onClick = { onSongClick(sortedSongs, index) },
                        onMenuClick = { onSongMenuClick(sortedSongs, index) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        },
    )
}

private enum class ArtistTab { Songs, Albums }

@Composable
internal fun ArtistDetail(
    artist: ArtistCollection,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onAlbumClick: (AlbumCollection) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState { ArtistTab.entries.size }
    val listStates = remember { ArtistTab.entries.map { LazyListState() } }
    val sortState = rememberDetailSort()
    val sort = sortState.value
    val sortedSongs = remember(artist.songs, sort) {
        artist.songs.sortFor(sort)
    }
    val albums = remember(artist.songs, sort) {
        artist.songs.toAlbums().sortedFor(
            sort = sort,
            name = { album ->
                if (sort.field == SortField.Artist) {
                    album.artists.joinToString(", ")
                } else {
                    album.name
                }
            },
            newest = { it.newestAddedSeconds },
        )
    }
    CollectionDetailScaffold(
        title = artist.name,
        subtitle = stringResource(
            R.string.library_artist_summary,
            collectionSongCount(artist.songCount),
            collectionAlbumCount(artist.albumCount),
        ),
        imageSong = artist.songs.firstOrNull(),
        onPlay = { onSongClick(sortedSongs, 0) },
        onBack = onBack,
        actions = {
            DetailActionRow(
                onShuffle = { onShufflePlay(sortedSongs) },
                sort = sort,
                onSortSelected = { field -> sortState.value = sort.select(field) },
            )
        },
        activeListState = { listStates[pagerState.currentPage] },
        modifier = modifier,
        tabs = { ArtistTabs(pagerState = pagerState) },
        resetCollapseKey = pagerState.currentPage,
        content = {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { ArtistTab.entries[it].name },
            ) { page ->
                val tab = ArtistTab.entries[page]
                val listState = listStates[page]
                val canLoadArtwork = {
                    !listState.isScrollInProgress && !pagerState.isScrollInProgress
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 128.dp),
                ) {
                    when (tab) {
                        ArtistTab.Songs -> itemsIndexed(
                            sortedSongs,
                            key = { _, song -> "artist-song-${song.id}" },
                        ) { index, song ->
                            SongRow(
                                song = song,
                                isCurrent = song.id == currentSongId(),
                                canLoadArtwork = canLoadArtwork,
                                onClick = { onSongClick(sortedSongs, index) },
                                onMenuClick = { onSongMenuClick(sortedSongs, index) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }

                        ArtistTab.Albums -> items(
                            albums,
                            key = { "artist-album-${it.id}-${it.name}" },
                        ) { albumItem ->
                            AlbumRow(
                                album = albumItem,
                                canLoadArtwork = canLoadArtwork,
                                onClick = { onAlbumClick(albumItem) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun ArtistTabs(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
) {
    PillTabRow(
        tabs = listOf(
            PillTab(
                icon = Icons.Rounded.MusicNote,
                label = stringResource(R.string.library_view_songs),
            ),
            PillTab(
                icon = Icons.Rounded.Album,
                label = stringResource(R.string.library_view_albums),
            ),
        ),
        pagerState = pagerState,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
internal fun PlaylistDetail(
    playlist: Playlist,
    songs: List<Song>,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onAddSongs: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val sortState = rememberDetailSort()
    val sort = sortState.value
    val playlistSongs = remember(songs, playlist.songIds) {
        val byId = songs.associateBy { it.id }
        playlist.songIds.mapNotNull(byId::get)
    }
    val sortedSongs = remember(playlistSongs, sort) {
        playlistSongs.sortFor(sort)
    }
    CollectionDetailScaffold(
        title = playlist.name,
        subtitle = playlistSongCountLabel(playlist.songCount, playlist.isDevice),
        imageSong = null,
        onPlay = { onSongClick(sortedSongs, 0) },
        onBack = onBack,
        actions = {
            DetailActionRow(
                onShuffle = { onShufflePlay(sortedSongs) },
                sort = sort,
                onSortSelected = { field -> sortState.value = sort.select(field) },
                center = onAddSongs?.let { add ->
                    { DetailAddSongsPill(onClick = add) }
                },
            )
        },
        activeListState = { listState },
        modifier = modifier,
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 128.dp),
            ) {
                if (playlistSongs.isEmpty()) {
                    item(key = "playlist-empty") {
                        LibraryEmptyMessage(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            title = stringResource(R.string.playlist_empty_title),
                            body = stringResource(
                                if (playlist.isDevice) {
                                    R.string.playlist_device_empty_body
                                } else {
                                    R.string.playlist_empty_body
                                },
                            ),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        )
                    }
                } else {
                    itemsIndexed(
                        sortedSongs,
                        key = { _, song -> "playlist-song-${song.id}" },
                    ) { index, song ->
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentSongId(),
                            canLoadArtwork = { !listState.isScrollInProgress },
                            onClick = { onSongClick(sortedSongs, index) },
                            onMenuClick = { onSongMenuClick(sortedSongs, index) },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            }
        },
    )
}
