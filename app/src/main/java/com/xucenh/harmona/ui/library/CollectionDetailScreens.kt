package com.xucenh.harmona.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.sortFor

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
