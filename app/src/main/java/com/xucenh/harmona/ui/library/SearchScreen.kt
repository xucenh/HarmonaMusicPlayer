package com.xucenh.harmona.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.LibrarySearchResults
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.PlaylistSearchResult
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.searchLibrary
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.PillTab
import com.xucenh.harmona.ui.components.PillTabRow

internal val SearchFieldHeight = 56.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    songs: List<Song>,
    playlists: List<Playlist>,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onPlayCollection: (List<Song>) -> Unit,
    onBack: () -> Unit,
    searchBarModifier: Modifier = Modifier,
    searchIconModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(songs, playlists, query) { searchLibrary(songs, playlists, query) }
    val pagerState = rememberPagerState(initialPage = SearchView.All.ordinal) {
        SearchView.entries.size
    }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Spacer(Modifier.width(4.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .weight(1f)
                    .then(searchBarModifier)
                    .height(SearchFieldHeight)
                    .focusRequester(focusRequester),
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_field_placeholder),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).then(searchIconModifier),
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                            )
                        }
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )
        }

        PillTabRow(
            tabs = SearchView.entries.map { view ->
                PillTab(icon = view.icon, label = stringResource(view.labelRes))
            },
            pagerState = pagerState,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            key = { SearchView.entries[it].name },
        ) { page ->
            val view = SearchView.entries[page]
            val resultCount = view.resultCount(results)
            val listState = rememberLazyListState()
            val resultItems = remember(view, results) { view.items(results) }

            LaunchedEffect(query) {
                if (resultCount > 0) listState.scrollToItem(0)
            }

            when {
                query.isBlank() -> SearchMessage(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.search_prompt_title),
                    body = stringResource(R.string.search_prompt_body),
                )

                resultCount == 0 -> SearchMessage(
                    icon = Icons.Rounded.MusicOff,
                    title = stringResource(R.string.search_empty_title),
                    body = stringResource(R.string.search_empty_body),
                )

                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.search_result_count,
                                resultCount,
                                resultCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 4.dp,
                                bottom = 128.dp,
                            ),
                        ) {
                            items(resultItems, key = { it.key }) { item ->
                                SearchResultRow(
                                    item = item,
                                    results = results,
                                    currentSongId = currentSongId,
                                    canLoadArtwork = { !listState.isScrollInProgress },
                                    onSongClick = onSongClick,
                                    onSongMenuClick = { songs, index ->
                                        keyboardController?.hide()
                                        onSongMenuClick(songs, index)
                                    },
                                    onPlayCollection = onPlayCollection,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    item: SearchResultItem,
    results: LibrarySearchResults,
    currentSongId: () -> Long?,
    canLoadArtwork: () -> Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onPlayCollection: (List<Song>) -> Unit,
) {
    when (item) {
        is SearchResultItem.SongItem -> SongRow(
            song = item.song,
            isCurrent = item.song.id == currentSongId(),
            canLoadArtwork = canLoadArtwork,
            onClick = { onSongClick(results.songs, item.index) },
            onMenuClick = { onSongMenuClick(results.songs, item.index) },
        )

        is SearchResultItem.AlbumItem -> CollectionSearchRow(
            title = item.album.name,
            subtitle = item.album.artists.singleOrNull()
                ?: stringResource(R.string.various_artists),
            trailingText = pluralStringResource(
                R.plurals.library_collection_song_count,
                item.album.songCount,
                item.album.songCount,
            ),
            onPlay = { onPlayCollection(item.album.songs) },
            leading = {
                AlbumArt(
                    song = item.album.songs.first(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(56.dp),
                    iconSize = 26.dp,
                    canLoad = canLoadArtwork,
                )
            },
        )

        is SearchResultItem.ArtistItem -> CollectionSearchRow(
            title = item.artist.name,
            subtitle = stringResource(
                R.string.library_artist_summary,
                pluralStringResource(
                    R.plurals.library_collection_song_count,
                    item.artist.songCount,
                    item.artist.songCount,
                ),
                pluralStringResource(
                    R.plurals.library_collection_album_count,
                    item.artist.albumCount,
                    item.artist.albumCount,
                ),
            ),
            onPlay = { onPlayCollection(item.artist.songs) },
            leading = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = item.artist.name.trim().take(1).uppercase(),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            },
        )

        is SearchResultItem.PlaylistItem -> CollectionSearchRow(
            title = item.playlist.playlist.name,
            subtitle = playlistSongCountLabel(
                count = item.playlist.songs.size,
                isDevice = item.playlist.playlist.isDevice,
            ),
            enabled = item.playlist.songs.isNotEmpty(),
            onPlay = { onPlayCollection(item.playlist.songs) },
            leading = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            },
        )

        is SearchResultItem.GenreItem -> CollectionSearchRow(
            title = item.genre.name,
            subtitle = pluralStringResource(
                R.plurals.library_collection_song_count,
                item.genre.songCount,
                item.genre.songCount,
            ),
            onPlay = { onPlayCollection(item.genre.songs) },
            leading = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            },
        )
    }
}

@Composable
private fun CollectionSearchRow(
    title: String,
    subtitle: String,
    onPlay: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(enabled = enabled, onClick = onPlay)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingText != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private enum class SearchView {
    All,
    Songs,
    Albums,
    Artists,
    Playlists,
    Genre,
}

private val SearchView.labelRes: Int
    get() = when (this) {
        SearchView.All -> R.string.search_view_all
        SearchView.Songs -> R.string.library_view_songs
        SearchView.Albums -> R.string.library_view_albums
        SearchView.Artists -> R.string.library_view_artists
        SearchView.Playlists -> R.string.library_view_playlists
        SearchView.Genre -> R.string.library_view_genre
    }

private val SearchView.icon: ImageVector
    get() = when (this) {
        SearchView.All -> Icons.Rounded.LibraryMusic
        SearchView.Songs -> Icons.Rounded.MusicNote
        SearchView.Albums -> Icons.Rounded.Album
        SearchView.Artists -> Icons.Rounded.Person
        SearchView.Playlists -> Icons.Rounded.QueueMusic
        SearchView.Genre -> Icons.Rounded.Category
    }

private fun SearchView.resultCount(results: LibrarySearchResults): Int = when (this) {
    SearchView.All -> results.totalCount
    SearchView.Songs -> results.songs.size
    SearchView.Albums -> results.albums.size
    SearchView.Artists -> results.artists.size
    SearchView.Playlists -> results.playlists.size
    SearchView.Genre -> results.genres.size
}

private fun SearchView.items(results: LibrarySearchResults): List<SearchResultItem> = when (this) {
    SearchView.All -> buildList {
        results.songs.forEachIndexed { index, song ->
            add(SearchResultItem.SongItem(song, index))
        }
        results.albums.forEach { add(SearchResultItem.AlbumItem(it)) }
        results.artists.forEach { add(SearchResultItem.ArtistItem(it)) }
        results.playlists.forEach { add(SearchResultItem.PlaylistItem(it)) }
        results.genres.forEach { add(SearchResultItem.GenreItem(it)) }
    }

    SearchView.Songs -> results.songs.mapIndexed { index, song ->
        SearchResultItem.SongItem(song, index)
    }

    SearchView.Albums -> results.albums.map { SearchResultItem.AlbumItem(it) }
    SearchView.Artists -> results.artists.map { SearchResultItem.ArtistItem(it) }
    SearchView.Playlists -> results.playlists.map { SearchResultItem.PlaylistItem(it) }
    SearchView.Genre -> results.genres.map { SearchResultItem.GenreItem(it) }
}

private sealed interface SearchResultItem {
    val key: String

    data class SongItem(val song: Song, val index: Int) : SearchResultItem {
        override val key: String get() = "song-${song.id}"
    }

    data class AlbumItem(val album: AlbumCollection) : SearchResultItem {
        override val key: String get() = "album-${album.id}-${album.name}"
    }

    data class ArtistItem(val artist: ArtistCollection) : SearchResultItem {
        override val key: String get() = "artist-${artist.name}"
    }

    data class PlaylistItem(val playlist: PlaylistSearchResult) : SearchResultItem {
        override val key: String get() = "playlist-${playlist.playlist.key}"
    }

    data class GenreItem(val genre: GenreCollection) : SearchResultItem {
        override val key: String get() = "genre-${genre.name}"
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchMessage(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(MaterialTheme.shapes.extraExtraLarge)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
