package com.xucenh.harmona.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.Dp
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
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarDragState
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar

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
    onShufflePlay: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onShareSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onDeletePlaylists: (List<Playlist>) -> Unit,
    onSelectionActiveChange: (Boolean) -> Unit,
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
    val selectedView = SearchView.entries[pagerState.currentPage]
    val selection = remember(selectedView) { SelectionState() }
    var selectionMenu by remember(selectedView) { mutableStateOf<SelectionMenuData?>(null) }
    var playlistRowMenu by remember(selectedView) { mutableStateOf<Playlist?>(null) }
    val selectionKeys = remember(selectedView, results) {
        selectedView.items(results).map { it.selectionKey }
    }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val motionScheme = MaterialTheme.motionScheme

    BackHandler {
        if (selection.isActive) clearSelection() else onBack()
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    LaunchedEffect(selection.isActive) {
        if (selection.isActive) keyboardController?.hide()
        onSelectionActiveChange(selection.isActive)
    }
    LaunchedEffect(selectionKeys) {
        if (selection.isActive) {
            selection.retain(selectionKeys.toSet())
        }
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionActiveChange(false) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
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
                    onValueChange = { value ->
                        if (value != query) {
                            clearSelection()
                            query = value
                        }
                    },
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
                            IconButton(
                                onClick = {
                                    clearSelection()
                                    query = ""
                                },
                            ) {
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
                centerActiveTab = true,
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                key = { SearchView.entries[it].name },
            ) { page ->
                val view = SearchView.entries[page]
                val resultCount = view.resultCount(results)
                val listState = rememberLazyListState()
                val scrollbarDragState = rememberScrollbarDragState()
                val scrollbarVisible = rememberScrollbarVisible(listState)
                val resultItems = remember(view, results) { view.items(results) }
                val isCurrentView = view == selectedView
                val selectionMode = isCurrentView && selection.isActive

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
                            Box(
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (isCurrentView) {
                                    AnimatedContent(
                                        targetState = selection.isActive,
                                        transitionSpec = {
                                            fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                                                fadeOut(motionScheme.defaultEffectsSpec())
                                        },
                                        label = "searchSelectionActions",
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterStart,
                                    ) { selecting ->
                                        if (selecting) {
                                            SelectionActionBar(
                                                selectedCount = selection.count,
                                                onSelectAll = { selection.selectAll(selectionKeys) },
                                                onDeselectAll = clearSelection,
                                                onMenuClick = {
                                                    selectionMenu = buildSearchSelectionMenuData(
                                                        view = selectedView,
                                                        keys = selection.selectedKeys(),
                                                        results = results,
                                                        allSongs = songs,
                                                    )
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                            )
                                        } else {
                                            SearchResultCount(resultCount = resultCount)
                                        }
                                    }
                                } else {
                                    SearchResultCount(resultCount = resultCount)
                                }
                            }
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScrollbar(listState, scrollbarDragState),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = if (scrollbarVisible) ScrollbarListEndPadding else 12.dp,
                                    top = 4.dp,
                                    bottom = 128.dp,
                                ),
                            ) {
                                items(resultItems, key = { it.key }) { item ->
                                    SearchResultRow(
                                        item = item,
                                        results = results,
                                        currentSongId = currentSongId,
                                        canLoadArtwork = {
                                            !listState.isScrollInProgress &&
                                                !scrollbarDragState.isDragging
                                        },
                                        selectionNumber = if (isCurrentView) {
                                            selection.numberFor(item.selectionKey)
                                        } else {
                                            null
                                        },
                                        selectionMode = selectionMode,
                                        onSelectToggle = if (isCurrentView) {
                                            { selection.toggle(item.selectionKey) }
                                        } else {
                                            null
                                        },
                                        onSongClick = onSongClick,
                                        onSongMenuClick = { resultSongs, index ->
                                            keyboardController?.hide()
                                            onSongMenuClick(resultSongs, index)
                                        },
                                        onPlayCollection = onPlayCollection,
                                        onPlaylistMenuClick = { playlist ->
                                            keyboardController?.hide()
                                            playlistRowMenu = playlist
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        selectionMenu?.let { data ->
            SelectionActionMenuSheet(
                data = data,
                title = selectionMenuTitle(data.kind, data.itemCount),
                onDismissRequest = { selectionMenu = null },
                onDone = clearSelection,
                onSongClick = onSongClick,
                onShufflePlay = onShufflePlay,
                onAddToQueue = onAddToQueue,
                onPlayNext = onPlayNext,
                onAddToPlaylist = onAddToPlaylist,
                onShareSongs = onShareSongs,
                onDeleteSongs = onDeleteSongs,
                onDeletePlaylists = onDeletePlaylists,
            )
        }

        playlistRowMenu?.let { playlist ->
            val data = remember(playlist, songs) {
                buildPlaylistSelectionMenuData(listOf(playlist), songs)
            }
            SelectionActionMenuSheet(
                data = data,
                title = playlist.name,
                onDismissRequest = { playlistRowMenu = null },
                onDone = { playlistRowMenu = null },
                onSongClick = onSongClick,
                onShufflePlay = onShufflePlay,
                onAddToQueue = onAddToQueue,
                onPlayNext = onPlayNext,
                onAddToPlaylist = onAddToPlaylist,
                onShareSongs = onShareSongs,
                onDeleteSongs = onDeleteSongs,
                onDeletePlaylists = onDeletePlaylists,
            )
        }
    }
}

@Composable
private fun SearchResultCount(
    resultCount: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = pluralStringResource(
            R.plurals.search_result_count,
            resultCount,
            resultCount,
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 28.dp),
    )
}

@Composable
private fun SearchResultRow(
    item: SearchResultItem,
    results: LibrarySearchResults,
    currentSongId: () -> Long?,
    canLoadArtwork: () -> Boolean,
    selectionNumber: Int?,
    selectionMode: Boolean,
    onSelectToggle: (() -> Unit)?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onPlayCollection: (List<Song>) -> Unit,
    onPlaylistMenuClick: (Playlist) -> Unit,
) {
    val onRowClick: (() -> Unit) -> Unit = { normalAction ->
        if (selectionMode) {
            onSelectToggle?.invoke()
        } else {
            normalAction()
        }
    }
    when (item) {
        is SearchResultItem.SongItem -> SongRow(
            song = item.song,
            isCurrent = item.song.id == currentSongId(),
            canLoadArtwork = canLoadArtwork,
            onClick = { onRowClick { onSongClick(results.songs, item.index) } },
            onMenuClick = { onSongMenuClick(results.songs, item.index) },
            selectionNumber = selectionNumber,
            selectionMode = selectionMode,
            onLongClick = onSelectToggle,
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
            trailingWidth = 64.dp,
            onPlay = { onRowClick { onPlayCollection(item.album.songs) } },
            leading = {
                AlbumArt(
                    song = item.album.songs.first(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(56.dp),
                    iconSize = 26.dp,
                    canLoad = canLoadArtwork,
                )
            },
            selectionNumber = selectionNumber,
            selectionMode = selectionMode,
            onLongClick = onSelectToggle,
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
            onPlay = { onRowClick { onPlayCollection(item.artist.songs) } },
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
            selectionNumber = selectionNumber,
            selectionMode = selectionMode,
            onLongClick = onSelectToggle,
        )

        is SearchResultItem.PlaylistItem -> CollectionSearchRow(
            title = item.playlist.playlist.name,
            subtitle = playlistSongCountLabel(
                count = item.playlist.songs.size,
                isDevice = item.playlist.playlist.isDevice,
            ),
            onPlay = {
                onRowClick {
                    if (item.playlist.songs.isNotEmpty()) {
                        onPlayCollection(item.playlist.songs)
                    }
                }
            },
            leading = { PlaylistIcon() },
            onMenuClick = { onPlaylistMenuClick(item.playlist.playlist) },
            selectionNumber = selectionNumber,
            selectionMode = selectionMode,
            onLongClick = onSelectToggle,
        )

        is SearchResultItem.GenreItem -> CollectionSearchRow(
            title = item.genre.name,
            subtitle = pluralStringResource(
                R.plurals.library_collection_song_count,
                item.genre.songCount,
                item.genre.songCount,
            ),
            onPlay = { onRowClick { onPlayCollection(item.genre.songs) } },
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
            selectionNumber = selectionNumber,
            selectionMode = selectionMode,
            onLongClick = onSelectToggle,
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
    onMenuClick: (() -> Unit)? = null,
    trailingWidth: Dp = 48.dp,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    CollectionRowShell(
        onClick = onPlay,
        onLongClick = onLongClick,
        selectionNumber = selectionNumber,
        selectionMode = selectionMode,
        trailingWidth = trailingWidth,
        modifier = modifier,
        normalTrailing = when {
            onMenuClick != null -> {
                { PlaylistMenuButton(onClick = onMenuClick) }
            }

            trailingText != null -> {
                {
                    Text(
                        text = trailingText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> null
        },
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
    }
}

internal enum class SearchView {
    All,
    Songs,
    Albums,
    Artists,
    Genre,
    Playlists,
}

private val SearchView.labelRes: Int
    get() = when (this) {
        SearchView.All -> R.string.search_view_all
        SearchView.Songs -> R.string.library_view_songs
        SearchView.Albums -> R.string.library_view_albums
        SearchView.Artists -> R.string.library_view_artists
        SearchView.Genre -> R.string.library_view_genre
        SearchView.Playlists -> R.string.library_view_playlists
    }

private val SearchView.icon: ImageVector
    get() = when (this) {
        SearchView.All -> Icons.Rounded.LibraryMusic
        SearchView.Songs -> Icons.Rounded.MusicNote
        SearchView.Albums -> Icons.Rounded.Album
        SearchView.Artists -> Icons.Rounded.Person
        SearchView.Genre -> Icons.Rounded.Category
        SearchView.Playlists -> Icons.Rounded.QueueMusic
    }

private fun SearchView.resultCount(results: LibrarySearchResults): Int = when (this) {
    SearchView.All -> results.totalCount
    SearchView.Songs -> results.songs.size
    SearchView.Albums -> results.albums.size
    SearchView.Artists -> results.artists.size
    SearchView.Genre -> results.genres.size
    SearchView.Playlists -> results.playlists.size
}

private fun SearchView.items(results: LibrarySearchResults): List<SearchResultItem> = when (this) {
    SearchView.All -> buildList {
        results.songs.forEachIndexed { index, song ->
            add(SearchResultItem.SongItem(song, index))
        }
        results.albums.forEach { add(SearchResultItem.AlbumItem(it)) }
        results.artists.forEach { add(SearchResultItem.ArtistItem(it)) }
        results.genres.forEach { add(SearchResultItem.GenreItem(it)) }
        results.playlists.forEach { add(SearchResultItem.PlaylistItem(it)) }
    }

    SearchView.Songs -> results.songs.mapIndexed { index, song ->
        SearchResultItem.SongItem(song, index)
    }

    SearchView.Albums -> results.albums.map { SearchResultItem.AlbumItem(it) }
    SearchView.Artists -> results.artists.map { SearchResultItem.ArtistItem(it) }
    SearchView.Genre -> results.genres.map { SearchResultItem.GenreItem(it) }
    SearchView.Playlists -> results.playlists.map { SearchResultItem.PlaylistItem(it) }
}

private sealed interface SearchResultItem {
    val key: String
    val selectionKey: String

    data class SongItem(val song: Song, val index: Int) : SearchResultItem {
        override val key: String get() = "song-${song.id}"
        override val selectionKey: String get() = songSelectionKey(song.id)
    }

    data class AlbumItem(val album: AlbumCollection) : SearchResultItem {
        override val key: String get() = "album-${album.id}-${album.name}"
        override val selectionKey: String get() = albumSelectionKey(album)
    }

    data class ArtistItem(val artist: ArtistCollection) : SearchResultItem {
        override val key: String get() = "artist-${artist.name}"
        override val selectionKey: String get() = artistSelectionKey(artist)
    }

    data class PlaylistItem(val playlist: PlaylistSearchResult) : SearchResultItem {
        override val key: String get() = "playlist-${playlist.playlist.key}"
        override val selectionKey: String get() = playlistSelectionKey(playlist.playlist)
    }

    data class GenreItem(val genre: GenreCollection) : SearchResultItem {
        override val key: String get() = "genre-${genre.name}"
        override val selectionKey: String get() = genreSelectionKey(genre)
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
