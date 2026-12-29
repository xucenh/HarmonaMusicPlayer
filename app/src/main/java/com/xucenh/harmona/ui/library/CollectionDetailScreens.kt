package com.xucenh.harmona.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.sortFor
import com.xucenh.harmona.data.toAlbums
import com.xucenh.harmona.ui.components.PillTab
import com.xucenh.harmona.ui.components.PillTabRow
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarDragState
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar

internal data class CollectionDetailActions(
    val onSongClick: (List<Song>, Int) -> Unit,
    val onSongMenuClick: (List<Song>, Int, Playlist?) -> Unit,
    val onShufflePlay: (List<Song>) -> Unit,
    val onAddToQueue: (List<Song>) -> Unit,
    val onPlayNext: (List<Song>) -> Unit,
    val onAddToPlaylist: (List<Song>) -> Unit,
    val onShareSongs: (List<Song>) -> Unit,
    val onDeleteSongs: (List<Song>) -> Unit,
    val onRemoveSongsFromPlaylist: (Long, List<Long>) -> Unit,
    val onSelectionActiveChange: (Boolean) -> Unit,
)

@Composable
private fun DetailSelectionLifecycle(
    selection: SelectionState,
    clearSelection: () -> Unit,
    onSelectionActiveChange: (Boolean) -> Unit,
) {
    LaunchedEffect(selection.isActive) {
        onSelectionActiveChange(selection.isActive)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionActiveChange(false) }
    }
    BackHandler(enabled = selection.isActive) {
        clearSelection()
    }
}

private val AlbumDetailSortFields = listOf(
    SortField.Title,
    SortField.Artist,
    SortField.NewlyAdded,
)

@Composable
internal fun AlbumDetail(
    album: AlbumCollection,
    currentSongId: () -> Long?,
    actions: CollectionDetailActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollbarDragState = rememberScrollbarDragState()
    val scrollbarVisible = rememberScrollbarVisible(listState)
    val sortState = rememberDetailSort(AlbumDetailSortFields)
    val sort = sortState.value
    val sortedSongs = remember(album.songs, sort) {
        album.songs.sortFor(sort)
    }
    val songsByKey = remember(sortedSongs) {
        sortedSongs.associateBy { songSelectionKey(it.id) }
    }
    val selection = remember { SelectionState() }
    var selectionMenu by remember { mutableStateOf<SelectionMenuData?>(null) }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    DetailSelectionLifecycle(
        selection = selection,
        clearSelection = clearSelection,
        onSelectionActiveChange = actions.onSelectionActiveChange,
    )
    val artistLabel = album.artists.singleOrNull() ?: stringResource(R.string.various_artists)
    CollectionDetailScaffold(
        title = album.name,
        subtitle = stringResource(
            R.string.collection_artist_and_songs,
            artistLabel,
            collectionSongCount(album.songCount),
        ),
        imageSong = album.songs.firstOrNull(),
        onPlay = {
            if (selection.isActive) clearSelection()
            actions.onSongClick(sortedSongs, 0)
        },
        onBack = {
            if (selection.isActive) clearSelection() else onBack()
        },
        actions = {
            DetailSelectionActionSlot(
                selectionActive = selection.isActive,
                normalContent = {
                    DetailActionRow(
                        onShuffle = { actions.onShufflePlay(sortedSongs) },
                        sort = sort,
                        onSortSelected = { field -> sortState.value = sort.select(field) },
                        fields = AlbumDetailSortFields,
                    )
                },
                selectedContent = {
                    SelectionActionBar(
                        selectedCount = selection.count,
                        onSelectAll = {
                            selection.selectAll(sortedSongs.map { songSelectionKey(it.id) })
                        },
                        onDeselectAll = clearSelection,
                        onMenuClick = {
                            selectionMenu = buildSongSelectionMenuData(
                                resolveSelectedSongs(selection.selectedKeys(), songsByKey),
                            )
                        },
                        modifier = Modifier.padding(horizontal = RowSidePadding),
                    )
                },
            )
        },
        activeListState = { listState },
        modifier = modifier,
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().verticalScrollbar(listState, scrollbarDragState),
                contentPadding = PaddingValues(
                    end = if (scrollbarVisible) ScrollbarListEndPadding - 12.dp else 0.dp,
                    bottom = 128.dp,
                ),
            ) {
                itemsIndexed(
                    sortedSongs,
                    key = { _, song -> "album-song-${song.id}" },
                ) { index, song ->
                    val selectionKey = songSelectionKey(song.id)
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentSongId(),
                        canLoadArtwork = {
                            !listState.isScrollInProgress && !scrollbarDragState.isDragging
                        },
                        onClick = {
                            if (selection.isActive) {
                                selection.toggle(selectionKey)
                            } else {
                                actions.onSongClick(sortedSongs, index)
                            }
                        },
                        onMenuClick = { actions.onSongMenuClick(sortedSongs, index, null) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                        showArtwork = false,
                        selectionNumber = selection.numberFor(selectionKey),
                        selectionMode = selection.isActive,
                        onLongClick = { selection.toggle(selectionKey) },
                    )
                }
            }
        },
    )
    selectionMenu?.let { data ->
        SelectionActionMenuSheet(
            data = data,
            title = selectionMenuTitle(data.kind, data.itemCount),
            onDismissRequest = { selectionMenu = null },
            onDone = clearSelection,
            onSongClick = actions.onSongClick,
            onShufflePlay = actions.onShufflePlay,
            onAddToQueue = actions.onAddToQueue,
            onPlayNext = actions.onPlayNext,
            onAddToPlaylist = actions.onAddToPlaylist,
            onShareSongs = actions.onShareSongs,
            onDeleteSongs = actions.onDeleteSongs,
            onDeletePlaylists = {},
        )
    }
}

@Composable
internal fun GenreDetail(
    genre: GenreCollection,
    currentSongId: () -> Long?,
    actions: CollectionDetailActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SongCollectionDetail(
        title = genre.name,
        subtitle = collectionSongCount(genre.songCount),
        songs = genre.songs,
        songKeyPrefix = "genre-song",
        currentSongId = currentSongId,
        actions = actions,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun FolderDetail(
    folder: FolderCollection,
    currentSongId: () -> Long?,
    actions: CollectionDetailActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SongCollectionDetail(
        title = folderDisplayName(folder),
        subtitle = stringResource(
            R.string.folder_detail_summary,
            folderPathLabel(folder),
            collectionSongCount(folder.songCount),
        ),
        songs = folder.songs,
        songKeyPrefix = "folder-song",
        currentSongId = currentSongId,
        actions = actions,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun SongCollectionDetail(
    title: String,
    subtitle: String,
    songs: List<Song>,
    songKeyPrefix: String,
    currentSongId: () -> Long?,
    actions: CollectionDetailActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollbarDragState = rememberScrollbarDragState()
    val scrollbarVisible = rememberScrollbarVisible(listState)
    val sortState = rememberDetailSort()
    val sort = sortState.value
    val sortedSongs = remember(songs, sort) {
        songs.sortFor(sort)
    }
    val songsByKey = remember(sortedSongs) {
        sortedSongs.associateBy { songSelectionKey(it.id) }
    }
    val selection = remember { SelectionState() }
    var selectionMenu by remember { mutableStateOf<SelectionMenuData?>(null) }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    DetailSelectionLifecycle(
        selection = selection,
        clearSelection = clearSelection,
        onSelectionActiveChange = actions.onSelectionActiveChange,
    )
    CollectionDetailScaffold(
        title = title,
        subtitle = subtitle,
        imageSong = null,
        onPlay = {
            if (selection.isActive) clearSelection()
            actions.onSongClick(sortedSongs, 0)
        },
        onBack = {
            if (selection.isActive) clearSelection() else onBack()
        },
        actions = {
            DetailSelectionActionSlot(
                selectionActive = selection.isActive,
                normalContent = {
                    DetailActionRow(
                        onShuffle = { actions.onShufflePlay(sortedSongs) },
                        sort = sort,
                        onSortSelected = { field -> sortState.value = sort.select(field) },
                    )
                },
                selectedContent = {
                    SelectionActionBar(
                        selectedCount = selection.count,
                        onSelectAll = {
                            selection.selectAll(sortedSongs.map { songSelectionKey(it.id) })
                        },
                        onDeselectAll = clearSelection,
                        onMenuClick = {
                            selectionMenu = buildSongSelectionMenuData(
                                resolveSelectedSongs(selection.selectedKeys(), songsByKey),
                            )
                        },
                        modifier = Modifier.padding(horizontal = RowSidePadding),
                    )
                },
            )
        },
        activeListState = { listState },
        modifier = modifier,
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().verticalScrollbar(listState, scrollbarDragState),
                contentPadding = PaddingValues(
                    end = if (scrollbarVisible) ScrollbarListEndPadding - 12.dp else 0.dp,
                    bottom = 128.dp,
                ),
            ) {
                itemsIndexed(
                    sortedSongs,
                    key = { _, song -> "$songKeyPrefix-${song.id}" },
                ) { index, song ->
                    val selectionKey = songSelectionKey(song.id)
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentSongId(),
                        canLoadArtwork = {
                            !listState.isScrollInProgress && !scrollbarDragState.isDragging
                        },
                        onClick = {
                            if (selection.isActive) {
                                selection.toggle(selectionKey)
                            } else {
                                actions.onSongClick(sortedSongs, index)
                            }
                        },
                        onMenuClick = { actions.onSongMenuClick(sortedSongs, index, null) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                        selectionNumber = selection.numberFor(selectionKey),
                        selectionMode = selection.isActive,
                        onLongClick = { selection.toggle(selectionKey) },
                    )
                }
            }
        },
    )
    selectionMenu?.let { data ->
        SelectionActionMenuSheet(
            data = data,
            title = selectionMenuTitle(data.kind, data.itemCount),
            onDismissRequest = { selectionMenu = null },
            onDone = clearSelection,
            onSongClick = actions.onSongClick,
            onShufflePlay = actions.onShufflePlay,
            onAddToQueue = actions.onAddToQueue,
            onPlayNext = actions.onPlayNext,
            onAddToPlaylist = actions.onAddToPlaylist,
            onShareSongs = actions.onShareSongs,
            onDeleteSongs = actions.onDeleteSongs,
            onDeletePlaylists = {},
        )
    }
}

private enum class ArtistTab { Songs, Albums }

private val ArtistDetailSortFields = listOf(
    SortField.Title,
    SortField.Album,
    SortField.NewlyAdded,
)

@Composable
internal fun ArtistDetail(
    artist: ArtistCollection,
    currentSongId: () -> Long?,
    actions: CollectionDetailActions,
    onAlbumClick: (AlbumCollection) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState { ArtistTab.entries.size }
    val listStates = remember { ArtistTab.entries.map { LazyListState() } }
    val sortState = rememberDetailSort(ArtistDetailSortFields)
    val sort = sortState.value
    val sortedSongs = remember(artist.songs, sort) {
        artist.songs.sortFor(sort)
    }
    val albums = remember(artist.songs, sort) {
        artist.songs.toAlbums().sortedFor(
            sort = sort,
            name = { it.name },
            newest = { it.newestAddedSeconds },
        )
    }
    val songsByKey = remember(sortedSongs) {
        sortedSongs.associateBy { songSelectionKey(it.id) }
    }
    val albumsByKey = remember(albums) {
        albums.associateBy(::albumSelectionKey)
    }
    val selection = remember { SelectionState() }
    var selectionMenu by remember { mutableStateOf<SelectionMenuData?>(null) }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    DetailSelectionLifecycle(
        selection = selection,
        clearSelection = clearSelection,
        onSelectionActiveChange = actions.onSelectionActiveChange,
    )
    LaunchedEffect(pagerState.currentPage) {
        clearSelection()
    }
    val currentTab = ArtistTab.entries[pagerState.currentPage]
    CollectionDetailScaffold(
        title = artist.name,
        subtitle = stringResource(
            R.string.library_artist_summary,
            collectionSongCount(artist.songCount),
            collectionAlbumCount(artist.albumCount),
        ),
        imageSong = artist.songs.firstOrNull(),
        onPlay = {
            if (selection.isActive) clearSelection()
            actions.onSongClick(sortedSongs, 0)
        },
        onBack = {
            if (selection.isActive) clearSelection() else onBack()
        },
        actions = {
            DetailSelectionActionSlot(
                selectionActive = selection.isActive,
                normalContent = {
                    DetailActionRow(
                        onShuffle = { actions.onShufflePlay(sortedSongs) },
                        sort = sort,
                        onSortSelected = { field -> sortState.value = sort.select(field) },
                        fields = ArtistDetailSortFields,
                    )
                },
                selectedContent = {
                    SelectionActionBar(
                        selectedCount = selection.count,
                        onSelectAll = {
                            when (currentTab) {
                                ArtistTab.Songs -> {
                                    selection.selectAll(
                                        sortedSongs.map { songSelectionKey(it.id) },
                                    )
                                }

                                ArtistTab.Albums -> {
                                    selection.selectAll(albums.map(::albumSelectionKey))
                                }
                            }
                        },
                        onDeselectAll = clearSelection,
                        onMenuClick = {
                            selectionMenu = when (currentTab) {
                                ArtistTab.Songs -> buildSongSelectionMenuData(
                                    resolveSelectedSongs(selection.selectedKeys(), songsByKey),
                                )

                                ArtistTab.Albums -> buildAlbumSelectionMenuData(
                                    selection.selectedKeys().mapNotNull(albumsByKey::get),
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = RowSidePadding),
                    )
                },
            )
        },
        activeListState = { listStates[pagerState.currentPage] },
        modifier = modifier,
        tabs = { ArtistTabs(pagerState = pagerState) },
        content = {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { ArtistTab.entries[it].name },
            ) { page ->
                val tab = ArtistTab.entries[page]
                val listState = listStates[page]
                val scrollbarDragState = rememberScrollbarDragState()
                val scrollbarVisible = rememberScrollbarVisible(listState)
                val canLoadArtwork = {
                    !listState.isScrollInProgress &&
                        !pagerState.isScrollInProgress &&
                        !scrollbarDragState.isDragging
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().verticalScrollbar(listState, scrollbarDragState),
                    contentPadding = PaddingValues(
                        end = if (scrollbarVisible) ScrollbarListEndPadding - 12.dp else 0.dp,
                        bottom = 128.dp,
                    ),
                ) {
                    when (tab) {
                        ArtistTab.Songs -> itemsIndexed(
                            sortedSongs,
                            key = { _, song -> "artist-song-${song.id}" },
                        ) { index, song ->
                            val selectionKey = songSelectionKey(song.id)
                            SongRow(
                                song = song,
                                isCurrent = song.id == currentSongId(),
                                canLoadArtwork = canLoadArtwork,
                                onClick = {
                                    if (selection.isActive) {
                                        selection.toggle(selectionKey)
                                    } else {
                                        actions.onSongClick(sortedSongs, index)
                                    }
                                },
                                onMenuClick = {
                                    actions.onSongMenuClick(sortedSongs, index, null)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp),
                                selectionNumber = selection.numberFor(selectionKey),
                                selectionMode = selection.isActive,
                                onLongClick = { selection.toggle(selectionKey) },
                            )
                        }

                        ArtistTab.Albums -> items(
                            albums,
                            key = { "artist-album-${it.id}-${it.name}" },
                        ) { albumItem ->
                            val selectionKey = albumSelectionKey(albumItem)
                            AlbumRow(
                                album = albumItem,
                                canLoadArtwork = canLoadArtwork,
                                onClick = {
                                    if (selection.isActive) {
                                        selection.toggle(selectionKey)
                                    } else {
                                        onAlbumClick(albumItem)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp),
                                selectionNumber = selection.numberFor(selectionKey),
                                selectionMode = selection.isActive,
                                onLongClick = { selection.toggle(selectionKey) },
                            )
                        }
                    }
                }
            }
        },
    )
    selectionMenu?.let { data ->
        SelectionActionMenuSheet(
            data = data,
            title = selectionMenuTitle(data.kind, data.itemCount),
            onDismissRequest = { selectionMenu = null },
            onDone = clearSelection,
            onSongClick = actions.onSongClick,
            onShufflePlay = actions.onShufflePlay,
            onAddToQueue = actions.onAddToQueue,
            onPlayNext = actions.onPlayNext,
            onAddToPlaylist = actions.onAddToPlaylist,
            onShareSongs = actions.onShareSongs,
            onDeleteSongs = actions.onDeleteSongs,
            onDeletePlaylists = {},
        )
    }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaylistSelectionActionBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onRemoveSongs: (() -> Unit)?,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onSelectAll,
                contentPadding = pillPadding,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.selection_select_all),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
            Button(
                onClick = onDeselectAll,
                contentPadding = pillPadding,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Deselect,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.selection_deselect_all),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
            if (onRemoveSongs != null) {
                FilledTonalButton(
                    onClick = onRemoveSongs,
                    contentPadding = pillPadding,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistRemove,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_remove),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selectedCount.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FilledTonalIconButton(
                onClick = onMenuClick,
                shapes = IconButtonDefaults.shapes(
                    shape = MenuButtonShape,
                    pressedShape = MenuButtonShape,
                ),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.action_selection_menu),
                )
            }
        }
    }
}

@Composable
internal fun PlaylistDetail(
    playlist: Playlist,
    songs: List<Song>,
    currentSongId: () -> Long?,
    actions: CollectionDetailActions,
    onAddSongs: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollbarDragState = rememberScrollbarDragState()
    val scrollbarVisible = rememberScrollbarVisible(listState)
    val sortState = rememberDetailSort()
    val sort = sortState.value
    val playlistSongs = remember(songs, playlist.songIds) {
        val byId = songs.associateBy { it.id }
        playlist.songIds.mapNotNull(byId::get)
    }
    val sortedSongs = remember(playlistSongs, sort) {
        playlistSongs.sortFor(sort)
    }
    val songsByKey = remember(sortedSongs) {
        sortedSongs.associateBy { songSelectionKey(it.id) }
    }
    val selection = remember { SelectionState() }
    var selectionMenu by remember { mutableStateOf<SelectionMenuData?>(null) }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    DetailSelectionLifecycle(
        selection = selection,
        clearSelection = clearSelection,
        onSelectionActiveChange = actions.onSelectionActiveChange,
    )
    val selectedSongs = resolveSelectedSongs(selection.selectedKeys(), songsByKey)
    CollectionDetailScaffold(
        title = playlist.name,
        subtitle = playlistSongCountLabel(playlist.songCount, playlist.isDevice),
        imageSong = null,
        onPlay = {
            if (selection.isActive) clearSelection()
            actions.onSongClick(sortedSongs, 0)
        },
        onBack = {
            if (selection.isActive) clearSelection() else onBack()
        },
        actions = {
            DetailSelectionActionSlot(
                selectionActive = selection.isActive,
                normalContent = {
                    DetailActionRow(
                        onShuffle = { actions.onShufflePlay(sortedSongs) },
                        sort = sort,
                        onSortSelected = { field -> sortState.value = sort.select(field) },
                        center = onAddSongs?.let { add ->
                            { DetailAddSongsPill(onClick = add) }
                        },
                    )
                },
                selectedContent = {
                    val selectAll = {
                        selection.selectAll(sortedSongs.map { songSelectionKey(it.id) })
                    }
                    val openMenu = {
                        selectionMenu = buildSongSelectionMenuData(selectedSongs)
                    }
                    val barModifier = Modifier.padding(horizontal = RowSidePadding)
                    if (playlist.isDevice) {
                        SelectionActionBar(
                            selectedCount = selection.count,
                            onSelectAll = selectAll,
                            onDeselectAll = clearSelection,
                            onMenuClick = openMenu,
                            modifier = barModifier,
                        )
                    } else {
                        PlaylistSelectionActionBar(
                            selectedCount = selection.count,
                            onSelectAll = selectAll,
                            onDeselectAll = clearSelection,
                            onRemoveSongs = {
                                actions.onRemoveSongsFromPlaylist(
                                    playlist.id,
                                    selectedSongs.map { it.id },
                                )
                                clearSelection()
                            },
                            onMenuClick = openMenu,
                            modifier = barModifier,
                        )
                    }
                },
            )
        },
        activeListState = { listState },
        modifier = modifier,
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().verticalScrollbar(listState, scrollbarDragState),
                contentPadding = PaddingValues(
                    end = if (scrollbarVisible) ScrollbarListEndPadding - 12.dp else 0.dp,
                    bottom = 128.dp,
                ),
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
                        val selectionKey = songSelectionKey(song.id)
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentSongId(),
                            canLoadArtwork = {
                                !listState.isScrollInProgress && !scrollbarDragState.isDragging
                            },
                            onClick = {
                                if (selection.isActive) {
                                    selection.toggle(selectionKey)
                                } else {
                                    actions.onSongClick(sortedSongs, index)
                                }
                            },
                            onMenuClick = {
                                actions.onSongMenuClick(sortedSongs, index, playlist)
                            },
                            modifier = Modifier.padding(horizontal = 12.dp),
                            selectionNumber = selection.numberFor(selectionKey),
                            selectionMode = selection.isActive,
                            onLongClick = { selection.toggle(selectionKey) },
                        )
                    }
                }
            }
        },
    )
    selectionMenu?.let { data ->
        SelectionActionMenuSheet(
            data = data,
            title = selectionMenuTitle(data.kind, data.itemCount),
            onDismissRequest = { selectionMenu = null },
            onDone = clearSelection,
            onSongClick = actions.onSongClick,
            onShufflePlay = actions.onShufflePlay,
            onAddToQueue = actions.onAddToQueue,
            onPlayNext = actions.onPlayNext,
            onAddToPlaylist = actions.onAddToPlaylist,
            onShareSongs = actions.onShareSongs,
            onDeleteSongs = actions.onDeleteSongs,
            onDeletePlaylists = {},
            onRemoveFromPlaylist = if (playlist.isDevice) {
                null
            } else {
                {
                    actions.onRemoveSongsFromPlaylist(
                        playlist.id,
                        data.songs.map { it.id },
                    )
                }
            },
        )
    }
}
