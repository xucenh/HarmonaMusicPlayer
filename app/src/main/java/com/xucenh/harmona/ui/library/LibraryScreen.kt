package com.xucenh.harmona.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.DefaultSortFields
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.LibraryTab
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.search
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.sortFor
import com.xucenh.harmona.data.toAlbums
import com.xucenh.harmona.data.toArtists
import com.xucenh.harmona.data.toFolders
import com.xucenh.harmona.data.toGenres
import com.xucenh.harmona.ui.LibraryUiState
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.PillTab
import com.xucenh.harmona.ui.components.PillTabRow
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarDragState
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar
import kotlinx.coroutines.launch

sealed interface LibraryOpenRequest {
    data class Album(val songId: Long) : LibraryOpenRequest
    data class Artist(val songId: Long) : LibraryOpenRequest
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    sorts: Map<LibraryTab, LibrarySort>,
    currentSongId: () -> Long?,
    likedSongIds: Set<Long>,
    playlists: List<Playlist>,
    permissionDenied: Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int, Playlist?) -> Unit,
    onSortSelected: (LibraryTab, SortField) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onShareSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onDeletePlaylists: (List<Playlist>) -> Unit,
    onSearchClick: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrarySettings: () -> Unit,
    onRefresh: () -> Unit,
    onShareLogs: () -> Unit,
    onCreatePlaylist: (String, (Long) -> Unit) -> Unit,
    onAddSongsToPlaylist: (String, List<Long>) -> Unit,
    onRemoveSongsFromPlaylist: (String, List<Long>) -> Unit,
    onMoveSongInPlaylist: (String, Long, Long) -> Unit,
    onSelectionActiveChange: (Boolean) -> Unit,
    headerMenu: @Composable () -> Unit,
    openRequest: LibraryOpenRequest? = null,
    onOpenRequestHandled: () -> Unit = {},
    searchBarModifier: Modifier = Modifier,
    searchIconModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        when (state) {
            LibraryUiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize().systemBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    LoadingIndicator(modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.loading_library),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LibraryUiState.PermissionRequired -> StateMessage(
                icon = Icons.Rounded.LibraryMusic,
                title = stringResource(R.string.permission_title),
                body = stringResource(R.string.permission_body),
            ) {
                Button(onClick = onRequestPermission) {
                    Text(stringResource(R.string.action_allow_access))
                }
                if (permissionDenied) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.permission_denied),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                }
            }

            LibraryUiState.Error -> StateMessage(
                icon = Icons.Rounded.ErrorOutline,
                title = stringResource(R.string.library_error_title),
                body = stringResource(R.string.library_error_body),
            ) {
                Button(onClick = onRefresh) {
                    Text(stringResource(R.string.action_retry))
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = onShareLogs) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_share_logs))
                }
            }

            is LibraryUiState.Ready -> {
                if (state.songs.isEmpty()) {
                    if (state.hasHiddenSongs) {
                        StateMessage(
                            icon = Icons.Rounded.FilterAltOff,
                            title = stringResource(R.string.library_filtered_empty_title),
                            body = stringResource(R.string.library_filtered_empty_body),
                        ) {
                            FilledTonalButton(onClick = onOpenLibrarySettings) {
                                Text(stringResource(R.string.library_filtered_empty_action))
                            }
                        }
                    } else {
                        StateMessage(
                            icon = Icons.Rounded.MusicOff,
                            title = stringResource(R.string.empty_title),
                            body = stringResource(R.string.empty_body),
                        ) {
                            FilledTonalButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_refresh))
                            }
                        }
                    }
                } else {
                    LibraryContent(
                        songs = state.songs,
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                        playlists = playlists,
                        sorts = sorts,
                        currentSongId = currentSongId,
                        likedSongIds = likedSongIds,
                        onSongClick = onSongClick,
                        onSongMenuClick = onSongMenuClick,
                        onSortSelected = onSortSelected,
                        onShufflePlay = onShufflePlay,
                        onAddToQueue = onAddToQueue,
                        onPlayNext = onPlayNext,
                        onAddToPlaylist = onAddToPlaylist,
                        onShareSongs = onShareSongs,
                        onDeleteSongs = onDeleteSongs,
                        onDeletePlaylists = onDeletePlaylists,
                        onSearchClick = onSearchClick,
                        onCreatePlaylist = onCreatePlaylist,
                        onAddSongsToPlaylist = onAddSongsToPlaylist,
                        onRemoveSongsFromPlaylist = onRemoveSongsFromPlaylist,
                        onMoveSongInPlaylist = onMoveSongInPlaylist,
                        onSelectionActiveChange = onSelectionActiveChange,
                        headerMenu = headerMenu,
                        openRequest = openRequest,
                        onOpenRequestHandled = onOpenRequestHandled,
                        searchBarModifier = searchBarModifier,
                        searchIconModifier = searchIconModifier,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryHeader(
    pagerState: PagerState,
    headerMenu: @Composable () -> Unit,
    onSearchClick: () -> Unit,
    searchBarModifier: Modifier = Modifier,
    searchIconModifier: Modifier = Modifier,
) {
    val headerColor = MaterialTheme.colorScheme.surfaceContainer
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .headerCurveBackground(headerColor),
        ) {
            Column(modifier = Modifier.statusBarsPadding().padding(top = 16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    headerMenu()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.library_title),
                            style = MaterialTheme.typography.displaySmallEmphasized,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onSearchClick,
                            modifier = searchBarModifier,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.search_hint),
                                modifier = Modifier.size(24.dp).then(searchIconModifier),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                ViewTabs(
                    pagerState = pagerState,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryActionRow(
    view: LibraryView,
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    onShufflePlay: () -> Unit,
    selectionActive: Boolean,
    selectionCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onSelectionMenuClick: () -> Unit,
    onCreatePlaylist: () -> Unit,
) {
    val headerMotionScheme = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = selectionActive,
        transitionSpec = {
            fadeIn(headerMotionScheme.defaultEffectsSpec()) togetherWith
                fadeOut(headerMotionScheme.defaultEffectsSpec())
        },
        label = "libraryHeaderActions",
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) { selecting ->
        if (selecting) {
            SelectionActionBar(
                selectedCount = selectionCount,
                onSelectAll = onSelectAll,
                onDeselectAll = onDeselectAll,
                onMenuClick = onSelectionMenuClick,
                modifier = Modifier.padding(horizontal = RowSidePadding),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RowSidePadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (view == LibraryView.Playlists) {
                    NewPlaylistPill(onClick = onCreatePlaylist)
                } else {
                    ShufflePill(onClick = onShufflePlay)
                }
                SortMenuButton(
                    sort = sort,
                    onSortSelected = onSortSelected,
                    fields = if (view == LibraryView.Folders) {
                        FolderSortFields
                    } else {
                        DefaultSortFields
                    },
                )
            }
        }
    }
}

@Composable
private fun ViewTabs(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
) {
    PillTabRow(
        tabs = LibraryView.entries.map { view ->
            PillTab(icon = view.icon, label = stringResource(view.labelRes))
        },
        pagerState = pagerState,
        modifier = modifier,
        centerActiveTab = true,
    )
}

private val LibraryView.icon: ImageVector
    get() = when (this) {
        LibraryView.Tracks -> Icons.Rounded.MusicNote
        LibraryView.Albums -> Icons.Rounded.Album
        LibraryView.Artists -> Icons.Rounded.Person
        LibraryView.Genre -> Icons.Rounded.Category
        LibraryView.Playlists -> Icons.Rounded.QueueMusic
        LibraryView.Favorite -> Icons.Rounded.Favorite
        LibraryView.Folders -> Icons.Rounded.Folder
    }

private val LibraryView.labelRes: Int
    get() = when (this) {
        LibraryView.Tracks -> R.string.library_view_songs
        LibraryView.Albums -> R.string.library_view_albums
        LibraryView.Artists -> R.string.library_view_artists
        LibraryView.Genre -> R.string.library_view_genre
        LibraryView.Playlists -> R.string.library_view_playlists
        LibraryView.Favorite -> R.string.library_view_favorite
        LibraryView.Folders -> R.string.library_view_folders
    }

internal enum class LibraryView {
    Favorite,
    Tracks,
    Albums,
    Artists,
    Genre,
    Playlists,
    Folders,
}

private val FolderSortFields = listOf(SortField.Title, SortField.NewlyAdded)

private val LibraryView.sortTab: LibraryTab
    get() = when (this) {
        LibraryView.Favorite -> LibraryTab.Favorite
        LibraryView.Tracks -> LibraryTab.Tracks
        LibraryView.Albums -> LibraryTab.Albums
        LibraryView.Artists -> LibraryTab.Artists
        LibraryView.Genre -> LibraryTab.Genre
        LibraryView.Playlists -> LibraryTab.Playlists
        LibraryView.Folders -> LibraryTab.Folders
    }

private fun Map<LibraryTab, LibrarySort>.forView(view: LibraryView): LibrarySort =
    this[view.sortTab] ?: LibrarySort()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryContent(
    songs: List<Song>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    playlists: List<Playlist>,
    sorts: Map<LibraryTab, LibrarySort>,
    currentSongId: () -> Long?,
    likedSongIds: Set<Long>,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int, Playlist?) -> Unit,
    onSortSelected: (LibraryTab, SortField) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onShareSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onDeletePlaylists: (List<Playlist>) -> Unit,
    onSearchClick: () -> Unit,
    onCreatePlaylist: (String, (Long) -> Unit) -> Unit,
    onAddSongsToPlaylist: (String, List<Long>) -> Unit,
    onRemoveSongsFromPlaylist: (String, List<Long>) -> Unit,
    onMoveSongInPlaylist: (String, Long, Long) -> Unit,
    onSelectionActiveChange: (Boolean) -> Unit,
    headerMenu: @Composable () -> Unit,
    openRequest: LibraryOpenRequest? = null,
    onOpenRequestHandled: () -> Unit = {},
    searchBarModifier: Modifier = Modifier,
    searchIconModifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = LibraryView.Tracks.ordinal) {
        LibraryView.entries.size
    }
    val pullToRefreshState = rememberPullToRefreshState()
    val listStates = remember { LibraryView.entries.map { LazyListState() } }
    val selectedView = LibraryView.entries[pagerState.currentPage]
    var openedAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedArtistKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedGenreKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedFolderKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedPlaylistKey by rememberSaveable { mutableStateOf<String?>(null) }
    var addingSongsPlaylistKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showNewPlaylistDialog by rememberSaveable { mutableStateOf(false) }
    val selection = remember(selectedView) { SelectionState() }
    var selectionMenu by remember(selectedView) { mutableStateOf<SelectionMenuData?>(null) }
    var playlistRowMenu by remember(selectedView) { mutableStateOf<Playlist?>(null) }
    var detailSelectionActive by remember { mutableStateOf(false) }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    val tracksSort = sorts.forView(LibraryView.Tracks)
    val albumsSort = sorts.forView(LibraryView.Albums)
    val artistsSort = sorts.forView(LibraryView.Artists)
    val genresSort = sorts.forView(LibraryView.Genre)
    val foldersSort = sorts.forView(LibraryView.Folders)
    val playlistsSort = sorts.forView(LibraryView.Playlists)
    val favoriteSort = sorts.forView(LibraryView.Favorite)
    LibraryView.entries.forEach { view ->
        LaunchedEffect(sorts.forView(view)) {
            listStates[view.ordinal].scrollToItem(0)
        }
    }
    val sortedTracks = remember(songs, tracksSort) {
        songs.sortFor(tracksSort)
    }
    val albums = remember(songs, albumsSort) {
        songs.toAlbums().sortedFor(
            sort = albumsSort,
            name = { album ->
                if (albumsSort.field == SortField.Artist) {
                    album.artists.joinToString(", ")
                } else {
                    album.name
                }
            },
            newest = { it.newestAddedSeconds },
        )
    }
    val artists = remember(songs, artistsSort) {
        songs.toArtists().sortedFor(
            sort = artistsSort,
            name = { it.name },
            newest = { it.newestAddedSeconds },
        )
    }
    LaunchedEffect(openRequest) {
        val request = openRequest ?: return@LaunchedEffect
        when (request) {
            is LibraryOpenRequest.Album -> {
                val album = albums.firstOrNull { album ->
                    album.songs.any { it.id == request.songId }
                }
                if (album != null) {
                    openedArtistKey = null
                    openedGenreKey = null
                    openedFolderKey = null
                    openedPlaylistKey = null
                    addingSongsPlaylistKey = null
                    openedAlbumKey = album.detailKey()
                }
            }

            is LibraryOpenRequest.Artist -> {
                val artist = artists.firstOrNull { artist ->
                    artist.songs.any { it.id == request.songId }
                }
                if (artist != null) {
                    openedAlbumKey = null
                    openedGenreKey = null
                    openedFolderKey = null
                    openedPlaylistKey = null
                    addingSongsPlaylistKey = null
                    openedArtistKey = artist.detailKey()
                }
            }
        }
        onOpenRequestHandled()
    }
    val genres = remember(songs, genresSort) {
        songs.toGenres().sortedFor(
            sort = genresSort,
            name = { it.name },
            newest = { it.newestAddedSeconds },
        )
    }
    val folders = remember(songs, foldersSort) {
        songs.toFolders().sortedFor(
            sort = foldersSort,
            name = { it.sortKey },
            newest = { it.newestAddedSeconds },
        )
    }
    val sortedPlaylists = remember(playlists, playlistsSort) {
        playlists.sortedFor(
            sort = playlistsSort,
            name = { it.name },
            newest = { it.dateAddedSeconds },
        )
    }
    val favorites = remember(songs, likedSongIds, favoriteSort) {
        songs.filter { it.id in likedSongIds }.sortFor(favoriteSort)
    }
    val selectionKeys = when (selectedView) {
        LibraryView.Tracks -> sortedTracks.map { songSelectionKey(it.id) }
        LibraryView.Favorite -> favorites.map { songSelectionKey(it.id) }
        LibraryView.Albums -> albums.map(::albumSelectionKey)
        LibraryView.Artists -> artists.map(::artistSelectionKey)
        LibraryView.Genre -> genres.map(::genreSelectionKey)
        LibraryView.Folders -> folders.map(::folderSelectionKey)
        LibraryView.Playlists -> sortedPlaylists.map(::playlistSelectionKey)
    }
    val selectionActive = selection.isActive || detailSelectionActive
    LaunchedEffect(selectionActive) {
        onSelectionActiveChange(selectionActive)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionActiveChange(false) }
    }
    LaunchedEffect(selectionKeys) {
        if (selection.isActive) {
            selection.retain(selectionKeys.toSet())
        }
    }
    val openedAlbum = openedAlbumKey?.let { key ->
        albums.firstOrNull { it.detailKey() == key }
    }
    val openedArtist = openedArtistKey?.let { key ->
        artists.firstOrNull { it.detailKey() == key }
    }
    val openedGenre = openedGenreKey?.let { key ->
        genres.firstOrNull { it.detailKey() == key }
    }
    val openedFolder = openedFolderKey?.let { key ->
        folders.firstOrNull { it.detailKey() == key }
    }
    val openedPlaylist = openedPlaylistKey?.let { key ->
        playlists.firstOrNull { it.key == key }
    }
    val destination: LibraryDestination? = when {
        addingSongsPlaylistKey != null -> LibraryDestination.AddSongs(addingSongsPlaylistKey!!)
        openedAlbum != null -> LibraryDestination.Album(openedAlbum.detailKey())
        openedArtist != null -> LibraryDestination.Artist(openedArtist.detailKey())
        openedGenre != null -> LibraryDestination.Genre(openedGenre.detailKey())
        openedFolder != null -> LibraryDestination.Folder(openedFolder.detailKey())
        openedPlaylist != null -> LibraryDestination.Playlist(openedPlaylist.key)
        else -> null
    }
    BackHandler(enabled = destination != null && !detailSelectionActive) {
        when {
            addingSongsPlaylistKey != null -> addingSongsPlaylistKey = null
            openedAlbumKey != null -> openedAlbumKey = null
            openedFolderKey != null -> openedFolderKey = null
            openedPlaylistKey != null -> openedPlaylistKey = null
            openedGenreKey != null -> openedGenreKey = null
            else -> openedArtistKey = null
        }
    }
    BackHandler(enabled = selection.isActive) {
        clearSelection()
    }
    LaunchedEffect(destination) {
        detailSelectionActive = false
        if (destination != null) clearSelection()
    }
    val detailActions = CollectionDetailActions(
        onSongClick = onSongClick,
        onSongMenuClick = onSongMenuClick,
        onShufflePlay = onShufflePlay,
        onAddToQueue = onAddToQueue,
        onPlayNext = onPlayNext,
        onAddToPlaylist = onAddToPlaylist,
        onShareSongs = onShareSongs,
        onDeleteSongs = onDeleteSongs,
        onRemoveSongsFromPlaylist = onRemoveSongsFromPlaylist,
        onMovePlaylistSong = onMoveSongInPlaylist,
        onSelectionActiveChange = { detailSelectionActive = it },
    )
    val motionScheme = MaterialTheme.motionScheme

    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                fadeOut(motionScheme.defaultEffectsSpec())
        },
        label = "libraryDetail",
        modifier = Modifier.fillMaxSize(),
    ) { detail ->
        when (detail) {
            is LibraryDestination.Album -> albums.firstOrNull { it.detailKey() == detail.key }?.let { album ->
                AlbumDetail(
                    album = album,
                    currentSongId = currentSongId,
                    actions = detailActions,
                    onBack = { openedAlbumKey = null },
                )
            }

            is LibraryDestination.Artist -> artists.firstOrNull { it.detailKey() == detail.key }?.let { artist ->
                ArtistDetail(
                    artist = artist,
                    currentSongId = currentSongId,
                    actions = detailActions,
                    onAlbumClick = { openedAlbumKey = it.detailKey() },
                    onBack = { openedArtistKey = null },
                )
            }

            is LibraryDestination.Genre -> genres.firstOrNull { it.detailKey() == detail.key }?.let { genre ->
                GenreDetail(
                    genre = genre,
                    currentSongId = currentSongId,
                    actions = detailActions,
                    onBack = { openedGenreKey = null },
                )
            }

            is LibraryDestination.Folder -> folders.firstOrNull { it.detailKey() == detail.key }?.let { folder ->
                FolderDetail(
                    folder = folder,
                    currentSongId = currentSongId,
                    actions = detailActions,
                    onBack = { openedFolderKey = null },
                )
            }

            is LibraryDestination.Playlist -> playlists.firstOrNull { it.key == detail.key }?.let { playlist ->
                PlaylistDetail(
                    playlist = playlist,
                    songs = songs,
                    currentSongId = currentSongId,
                    actions = detailActions,
                    onAddSongs = { addingSongsPlaylistKey = playlist.key },
                    onBack = { openedPlaylistKey = null },
                )
            }

            is LibraryDestination.AddSongs -> {
                val playlist = playlists.firstOrNull { it.key == detail.playlistKey }
                AddSongsScreen(
                    playlistName = playlist?.name.orEmpty(),
                    existingSongIds = playlist?.songIds.orEmpty().toSet(),
                    songs = songs,
                    onAdd = { selectedIds ->
                        onAddSongsToPlaylist(detail.playlistKey, selectedIds)
                        addingSongsPlaylistKey = null
                    },
                    onBack = { addingSongsPlaylistKey = null },
                )
            }

            null -> Column(modifier = Modifier.fillMaxSize()) {
                LibraryHeader(
                    pagerState = pagerState,
                    headerMenu = headerMenu,
                    onSearchClick = onSearchClick,
                    searchBarModifier = searchBarModifier,
                    searchIconModifier = searchIconModifier,
                )
                Spacer(Modifier.height(RowTopGap))
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    state = pullToRefreshState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            state = pullToRefreshState,
                            isRefreshing = isRefreshing,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    },
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LibraryActionRow(
                            view = selectedView,
                            sort = sorts.forView(selectedView),
                            onSortSelected = { field ->
                                onSortSelected(selectedView.sortTab, field)
                            },
                            onShufflePlay = { onShufflePlay(sortedTracks) },
                            selectionActive = selectionActive,
                            selectionCount = selection.count,
                            onSelectAll = { selection.selectAll(selectionKeys) },
                            onDeselectAll = clearSelection,
                            onSelectionMenuClick = {
                                selectionMenu = buildSelectionMenuData(
                                    view = selectedView,
                                    keys = selection.selectedKeys(),
                                    tracks = sortedTracks,
                                    favorites = favorites,
                                    albums = albums,
                                    artists = artists,
                                    genres = genres,
                                    folders = folders,
                                    playlists = sortedPlaylists,
                                    allSongs = songs,
                                )
                            },
                            onCreatePlaylist = { showNewPlaylistDialog = true },
                        )
                        Spacer(Modifier.height(2.dp))
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            key = { LibraryView.entries[it].name },
                        ) { page ->
                            val view = LibraryView.entries[page]
                            val listState = listStates[page]
                            when {
                                view == LibraryView.Favorite && favorites.isEmpty() -> {
                                    PullableEmptyTab(
                                        listState = listState,
                                        icon = Icons.Rounded.Favorite,
                                        title = stringResource(R.string.library_no_favorites_title),
                                        body = stringResource(R.string.library_no_favorites_body),
                                    )
                                }

                                view == LibraryView.Playlists && sortedPlaylists.isEmpty() -> {
                                    PullableEmptyTab(
                                        listState = listState,
                                        icon = Icons.Rounded.QueueMusic,
                                        title = stringResource(R.string.library_no_playlists_title),
                                        body = stringResource(R.string.library_no_playlists_body),
                                    )
                                }

                                else -> {
                                    val scrollbarDragState = rememberScrollbarDragState()
                                    val canLoadArtwork = {
                                        !listState.isScrollInProgress &&
                                            !pagerState.isScrollInProgress &&
                                            !scrollbarDragState.isDragging
                                    }
                                    val scrollbarVisible = rememberScrollbarVisible(listState)
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScrollbar(listState, scrollbarDragState),
                                        contentPadding = PaddingValues(
                                            end = if (scrollbarVisible) {
                                                ScrollbarListEndPadding - 12.dp
                                            } else {
                                                0.dp
                                            },
                                            bottom = 128.dp,
                                        ),
                                    ) {
                                        when (view) {
                                            LibraryView.Tracks -> itemsIndexed(
                                                sortedTracks,
                                                key = { _, song -> "track-${song.id}" },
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
                                                            onSongClick(sortedTracks, index)
                                                        }
                                                    },
                                                    onMenuClick = { onSongMenuClick(sortedTracks, index, null) },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                )
                                            }

                                            LibraryView.Albums -> items(
                                                albums,
                                                key = { "album-${it.id}-${it.name}" },
                                            ) { albumItem ->
                                                val selectionKey = albumSelectionKey(albumItem)
                                                AlbumRow(
                                                    album = albumItem,
                                                    canLoadArtwork = canLoadArtwork,
                                                    onClick = {
                                                        if (selection.isActive) {
                                                            selection.toggle(selectionKey)
                                                        } else {
                                                            openedAlbumKey = albumItem.detailKey()
                                                        }
                                                    },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                )
                                            }

                                            LibraryView.Artists -> items(
                                                artists,
                                                key = { "artist-${it.name}" },
                                            ) { artist ->
                                                val selectionKey = artistSelectionKey(artist)
                                                ArtistRow(
                                                    artist = artist,
                                                    onClick = {
                                                        if (selection.isActive) {
                                                            selection.toggle(selectionKey)
                                                        } else {
                                                            openedArtistKey = artist.detailKey()
                                                        }
                                                    },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                )
                                            }

                                            LibraryView.Genre -> items(
                                                genres,
                                                key = { "genre-${it.name}" },
                                            ) { genre ->
                                                val selectionKey = genreSelectionKey(genre)
                                                GenreRow(
                                                    genre = genre,
                                                    onClick = {
                                                        if (selection.isActive) {
                                                            selection.toggle(selectionKey)
                                                        } else {
                                                            openedGenreKey = genre.detailKey()
                                                        }
                                                    },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                )
                                            }

                                            LibraryView.Playlists -> items(
                                                sortedPlaylists,
                                                key = { it.key },
                                            ) { playlist ->
                                                val selectionKey = playlistSelectionKey(playlist)
                                                PlaylistRow(
                                                    playlist = playlist,
                                                    onClick = {
                                                        if (selection.isActive) {
                                                            selection.toggle(selectionKey)
                                                        } else {
                                                            openedPlaylistKey = playlist.key
                                                        }
                                                    },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                    onMenuClick = { playlistRowMenu = playlist },
                                                )
                                            }

                                            LibraryView.Folders -> items(
                                                folders,
                                                key = { "folder-${it.detailKey()}" },
                                            ) { folder ->
                                                val selectionKey = folderSelectionKey(folder)
                                                FolderRow(
                                                    folder = folder,
                                                    onClick = {
                                                        if (selection.isActive) {
                                                            selection.toggle(selectionKey)
                                                        } else {
                                                            openedFolderKey = folder.detailKey()
                                                        }
                                                    },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                )
                                            }

                                            LibraryView.Favorite -> itemsIndexed(
                                                favorites,
                                                key = { _, song -> "favorite-${song.id}" },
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
                                                            onSongClick(favorites, index)
                                                        }
                                                    },
                                                    onMenuClick = { onSongMenuClick(favorites, index, null) },
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    selectionNumber = selection.numberFor(selectionKey),
                                                    selectionMode = selection.isActive,
                                                    onLongClick = { selection.toggle(selectionKey) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showNewPlaylistDialog) {
        NewPlaylistDialog(
            onDismiss = { showNewPlaylistDialog = false },
            onCreate = { name ->
                showNewPlaylistDialog = false
                onCreatePlaylist(name) { id ->
                    openedPlaylistKey = id.toString()
                }
            },
        )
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

private sealed interface LibraryDestination {
    data class Album(val key: String) : LibraryDestination
    data class Artist(val key: String) : LibraryDestination
    data class Genre(val key: String) : LibraryDestination
    data class Folder(val key: String) : LibraryDestination
    data class Playlist(val key: String) : LibraryDestination
    data class AddSongs(val playlistKey: String) : LibraryDestination
}

@Composable
private fun AddSongsScreen(
    playlistName: String,
    existingSongIds: Set<Long>,
    songs: List<Song>,
    onAdd: (List<Long>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var query by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val displayedSongs = remember(songs, query) {
        val term = query.trim()
        if (term.isEmpty()) songs else songs.search(term)
    }
    val listState = rememberLazyListState()
    val scrollbarDragState = rememberScrollbarDragState()
    val scrollbarVisible = rememberScrollbarVisible(listState)
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = stringResource(R.string.playlist_add_songs),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                if (playlistName.isNotBlank()) {
                    Text(
                        text = playlistName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FilledTonalButton(
                onClick = { onAdd(selectedIds.toList()) },
                enabled = selectedIds.isNotEmpty(),
            ) {
                Text(
                    text = if (selectedIds.isEmpty()) {
                        stringResource(R.string.action_add)
                    } else {
                        stringResource(R.string.action_add_count, selectedIds.size)
                    },
                )
            }
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(56.dp),
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            placeholder = {
                Text(
                    text = stringResource(R.string.playlist_add_songs_search_hint),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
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
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScrollbar(listState, scrollbarDragState),
            contentPadding = PaddingValues(
                end = if (scrollbarVisible) ScrollbarListEndPadding - 12.dp else 0.dp,
                bottom = 128.dp,
            ),
        ) {
            if (displayedSongs.isEmpty()) {
                item(key = "add-songs-empty") {
                    val searching = query.isNotBlank()
                    LibraryEmptyMessage(
                        icon = Icons.Rounded.MusicOff,
                        title = stringResource(
                            if (searching) R.string.search_empty_title else R.string.empty_title,
                        ),
                        body = stringResource(
                            if (searching) R.string.search_empty_body else R.string.empty_body,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    )
                }
            } else {
                itemsIndexed(displayedSongs, key = { _, song -> "add-song-${song.id}" }) { _, song ->
                    SelectableSongRow(
                        song = song,
                        alreadyAdded = song.id in existingSongIds,
                        selected = song.id in selectedIds,
                        onToggle = {
                            selectedIds = if (song.id in selectedIds) {
                                selectedIds - song.id
                            } else {
                                selectedIds + song.id
                            }
                        },
                        canLoadArtwork = {
                            !listState.isScrollInProgress && !scrollbarDragState.isDragging
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableSongRow(
    song: Song,
    alreadyAdded: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
    canLoadArtwork: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val checked = alreadyAdded || selected
    val indicatorColor = when {
        alreadyAdded -> MaterialTheme.colorScheme.surfaceContainerHighest
        selected -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val iconColor = when {
        alreadyAdded -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .selectable(
                selected = checked,
                enabled = !alreadyAdded,
                role = Role.Checkbox,
                onClick = onToggle,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            song = song,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.size(56.dp),
            iconSize = 26.dp,
            canLoad = canLoadArtwork,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(song.title)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(song.artist)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(indicatorColor)
                .then(
                    if (checked) {
                        Modifier
                    } else {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun NewPlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val canCreate = name.isNotBlank()
    val create = { if (canCreate) onCreate(name.trim()) }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .imePadding(),
            shape = MaterialTheme.shapes.extraLargeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.playlist_create_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Spacer(Modifier.height(16.dp))
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.playlist_name_label),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { create() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                    Button(
                        onClick = create,
                        enabled = canCreate,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.action_create),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                }
            }
        }
    }
}

internal fun <T> List<T>.sortedFor(
    sort: LibrarySort,
    name: (T) -> String,
    newest: (T) -> Long,
): List<T> {
    val byName = compareBy(String.CASE_INSENSITIVE_ORDER, name)
    val comparator = if (sort.field == SortField.NewlyAdded) {
        compareBy<T>(newest).then(byName)
    } else {
        byName
    }
    return sortedWith(if (sort.ascending) comparator else comparator.reversed())
}

@Composable
internal fun collectionSongCount(count: Int): String =
    pluralStringResource(R.plurals.library_collection_song_count, count, count)

@Composable
internal fun collectionAlbumCount(count: Int): String =
    pluralStringResource(R.plurals.library_collection_album_count, count, count)

@Composable
internal fun CollectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun CollectionSubtitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private sealed interface CollectionRowTrailing {
    data object Normal : CollectionRowTrailing
    data object Empty : CollectionRowTrailing
    data class Number(val value: Int) : CollectionRowTrailing
}

@Composable
internal fun CollectionRowShell(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    selectionNumber: Int?,
    selectionMode: Boolean,
    trailingWidth: Dp,
    modifier: Modifier = Modifier,
    normalTrailing: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val isSelected = selectionNumber != null
    val shape = MaterialTheme.shapes.largeIncreased
    val motionScheme = MaterialTheme.motionScheme
    val trailing = when {
        selectionNumber != null -> CollectionRowTrailing.Number(selectionNumber)
        selectionMode -> CollectionRowTrailing.Empty
        normalTrailing != null -> CollectionRowTrailing.Normal
        else -> CollectionRowTrailing.Empty
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .selectionHighlight(isSelected = isSelected, shape = shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) {
                    stringResource(R.string.action_select_item)
                } else {
                    null
                },
                role = Role.Button,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.width(trailingWidth).height(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = trailing,
                transitionSpec = {
                    fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                        fadeOut(motionScheme.defaultEffectsSpec())
                },
                label = "collectionRowTrailing",
                contentAlignment = Alignment.Center,
            ) { state ->
                when (state) {
                    CollectionRowTrailing.Normal -> normalTrailing?.invoke()
                    CollectionRowTrailing.Empty -> Box(Modifier.size(1.dp))
                    is CollectionRowTrailing.Number -> Text(
                        text = state.value.toString(),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlbumRow(
    album: AlbumCollection,
    canLoadArtwork: () -> Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    CollectionRowShell(
        onClick = onClick,
        onLongClick = onLongClick,
        selectionNumber = selectionNumber,
        selectionMode = selectionMode,
        trailingWidth = 64.dp,
        modifier = modifier,
        normalTrailing = {
            Text(
                text = collectionSongCount(album.songCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        AlbumArt(
            song = album.songs.first(),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.size(56.dp),
            iconSize = 26.dp,
            canLoad = canLoadArtwork,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(album.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(
                text = album.artists.singleOrNull() ?: stringResource(R.string.various_artists),
            )
        }
    }
}

@Composable
private fun ArtistRow(
    artist: ArtistCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    CollectionRowShell(
        onClick = onClick,
        onLongClick = onLongClick,
        selectionNumber = selectionNumber,
        selectionMode = selectionMode,
        trailingWidth = 48.dp,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = artist.name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(artist.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(
                text = stringResource(
                    R.string.library_artist_summary,
                    collectionSongCount(artist.songCount),
                    collectionAlbumCount(artist.albumCount),
                ),
            )
        }
    }
}

@Composable
private fun GenreRow(
    genre: GenreCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    CollectionRowShell(
        onClick = onClick,
        onLongClick = onLongClick,
        selectionNumber = selectionNumber,
        selectionMode = selectionMode,
        trailingWidth = 48.dp,
        modifier = modifier,
    ) {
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
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(genre.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(collectionSongCount(genre.songCount))
        }
    }
}

@Composable
internal fun folderDisplayName(folder: FolderCollection): String = when (val path = folder.path) {
    null -> stringResource(R.string.folder_unknown_name)
    "" -> stringResource(R.string.folder_internal_storage)
    else -> path.substringAfterLast('/')
}

@Composable
internal fun folderPathLabel(folder: FolderCollection): String = when (val path = folder.path) {
    null -> stringResource(R.string.folder_unknown_path)
    "" -> stringResource(R.string.folder_root_path)
    else -> path
}

@Composable
private fun FolderRow(
    folder: FolderCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    CollectionRowShell(
        onClick = onClick,
        onLongClick = onLongClick,
        selectionNumber = selectionNumber,
        selectionMode = selectionMode,
        trailingWidth = 64.dp,
        modifier = modifier,
        normalTrailing = {
            Text(
                text = collectionSongCount(folder.songCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(folderDisplayName(folder))
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(folderPathLabel(folder))
        }
    }
}

@Composable
internal fun PlaylistMenuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        shape = MenuButtonShape,
    ) {
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.action_playlist_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
) {
    CollectionRowShell(
        onClick = onClick,
        onLongClick = onLongClick,
        selectionNumber = selectionNumber,
        selectionMode = selectionMode,
        trailingWidth = 48.dp,
        modifier = modifier,
        normalTrailing = onMenuClick?.let { menuClick ->
            { PlaylistMenuButton(onClick = menuClick) }
        },
    ) {
        PlaylistIcon()
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(playlist.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(collectionSongCount(playlist.songCount))
        }
    }
}

@Composable
internal fun PlaylistIcon(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
internal fun ShufflePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.shuffle_label),
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SelectionActionBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onSelectAll,
                contentPadding = SelectionPillPadding,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.selection_select_all),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
            Button(
                onClick = onDeselectAll,
                contentPadding = SelectionPillPadding,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Deselect,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.selection_deselect_all),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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

internal val SelectionPillPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)

@Composable
internal fun NewPlaylistPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.playlist_new),
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}

internal val RowSidePadding = 12.dp
internal val RowTopGap = 8.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortMenuButton(
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
    fields: List<SortField> = DefaultSortFields,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val direction = stringResource(
        if (sort.ascending) R.string.sort_ascending else R.string.sort_descending,
    )
    val arrow = if (sort.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward

    Box(modifier) {
        SortPill(
            sort = sort,
            direction = direction,
            arrow = arrow,
            onClick = { open = true },
        )
    }
    if (open) {
        val sheetState = rememberModalBottomSheetState()
        val scope = rememberCoroutineScope()
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            SortSheet(
                sort = sort,
                direction = direction,
                arrow = arrow,
                fields = fields,
                onSortSelected = { field ->
                    onSortSelected(field)
                    scope.launch {
                        sheetState.hide()
                        open = false
                    }
                },
            )
        }
    }
}

@Composable
internal fun SortPill(
    sort: LibrarySort,
    direction: String,
    arrow: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.semantics { stateDescription = direction },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = arrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(sort.field.labelRes),
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SortSheet(
    sort: LibrarySort,
    direction: String,
    arrow: ImageVector,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
    fields: List<SortField> = DefaultSortFields,
) {
    Column(modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(
            text = stringResource(R.string.sort_sheet_title),
            style = MaterialTheme.typography.titleLargeEmphasized,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        fields.forEach { field ->
            val selected = field == sort.field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(MaterialTheme.shapes.large)
                    .selectable(
                        selected = selected,
                        onClick = { onSortSelected(field) },
                        role = Role.RadioButton,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(field.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(
                        imageVector = arrow,
                        contentDescription = direction,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

private val SortField.labelRes: Int
    get() = when (this) {
        SortField.Title -> R.string.sort_by_title
        SortField.Artist -> R.string.sort_by_artist
        SortField.Album -> R.string.sort_by_album
        SortField.NewlyAdded -> R.string.sort_newly_added
        SortField.PlaylistOrder -> R.string.sort_playlist_order
    }

@Composable
private fun StateMessage(
    icon: ImageVector,
    title: String,
    body: String,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        StateMessageContent(icon = icon, title = title, body = body)
        Spacer(Modifier.height(24.dp))
        actions()
    }
}

@Composable
private fun PullableEmptyTab(
    listState: LazyListState,
    icon: ImageVector,
    title: String,
    body: String,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "empty") {
            LibraryEmptyMessage(
                icon = icon,
                title = title,
                body = body,
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}

@Composable
internal fun LibraryEmptyMessage(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        StateMessageContent(icon = icon, title = title, body = body)
    }
}

@Composable
private fun StateMessageContent(
    icon: ImageVector,
    title: String,
    body: String,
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
