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
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.LibraryTab
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.sortFor
import com.xucenh.harmona.data.toAlbums
import com.xucenh.harmona.data.toArtists
import com.xucenh.harmona.data.toGenres
import com.xucenh.harmona.ui.LibraryUiState
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.PillTab
import com.xucenh.harmona.ui.components.PillTabRow
import kotlinx.coroutines.launch

sealed interface LibraryOpenRequest {
    data class Album(val songId: Long) : LibraryOpenRequest
    data class Artist(val songId: Long) : LibraryOpenRequest
}

private class SelectionState {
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

private sealed interface SelectionDelete {
    data class Songs(val songs: List<Song>) : SelectionDelete
    data class Playlists(val playlists: List<Playlist>) : SelectionDelete
}

private data class SelectionMenuData(
    val kind: SelectionKind,
    val itemCount: Int,
    val songs: List<Song>,
    val delete: SelectionDelete?,
    val deleteEnabled: Boolean,
)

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
    onSongMenuClick: (List<Song>, Int) -> Unit,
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
    onRefresh: () -> Unit,
    onCreatePlaylist: (String, (Long) -> Unit) -> Unit,
    onAddSongsToPlaylist: (Long, List<Long>) -> Unit,
    onSelectionActiveChange: (Boolean) -> Unit,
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
            }

            is LibraryUiState.Ready -> {
                if (state.songs.isEmpty()) {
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
                } else {
                    LibraryContent(
                        songs = state.songs,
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
                        onSelectionActiveChange = onSelectionActiveChange,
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
    view: LibraryView,
    pagerState: PagerState,
    subtitle: String,
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    onShufflePlay: () -> Unit,
    selectionActive: Boolean,
    selectionCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onSelectionMenuClick: () -> Unit,
    onSearchClick: () -> Unit,
    onCreatePlaylist: () -> Unit,
    searchBarModifier: Modifier = Modifier,
    searchIconModifier: Modifier = Modifier,
) {
    val headerColor = MaterialTheme.colorScheme.surfaceContainer
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val r = HeaderCurveRadius.toPx()
                    val k = r * 0.5523f
                    val flatY = size.height
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, flatY + r)
                        cubicTo(size.width, flatY + r - k, size.width - r + k, flatY, size.width - r, flatY)
                        lineTo(r, flatY)
                        cubicTo(r - k, flatY, 0f, flatY + r - k, 0f, flatY + r)
                        close()
                    }
                    drawPath(path, headerColor)
                },
        ) {
            Column(modifier = Modifier.statusBarsPadding().padding(top = 16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(12.dp))
                ViewTabs(
                    pagerState = pagerState,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(RowTopGap))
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
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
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
    }

private val LibraryView.labelRes: Int
    get() = when (this) {
        LibraryView.Tracks -> R.string.library_view_songs
        LibraryView.Albums -> R.string.library_view_albums
        LibraryView.Artists -> R.string.library_view_artists
        LibraryView.Genre -> R.string.library_view_genre
        LibraryView.Playlists -> R.string.library_view_playlists
        LibraryView.Favorite -> R.string.library_view_favorite
    }

private enum class LibraryView {
    Favorite,
    Tracks,
    Albums,
    Artists,
    Genre,
    Playlists,
}

private val LibraryView.sortTab: LibraryTab
    get() = when (this) {
        LibraryView.Favorite -> LibraryTab.Favorite
        LibraryView.Tracks -> LibraryTab.Tracks
        LibraryView.Albums -> LibraryTab.Albums
        LibraryView.Artists -> LibraryTab.Artists
        LibraryView.Genre -> LibraryTab.Genre
        LibraryView.Playlists -> LibraryTab.Playlists
    }

private fun Map<LibraryTab, LibrarySort>.forView(view: LibraryView): LibrarySort =
    this[view.sortTab] ?: LibrarySort()

private fun buildPlaylistSelectionMenuData(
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

private fun buildSelectionMenuData(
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
        val selected = keys.mapNotNull(byKey::get).distinctByKey { it.id }
        val availability = selectionDeleteAvailability(
            kind = SelectionKind.Songs,
            itemCount = selected.size,
            editablePlaylistCount = 0,
        )
        SelectionMenuData(
            kind = SelectionKind.Songs,
            itemCount = selected.size,
            songs = selected,
            delete = SelectionDelete.Songs(selected),
            deleteEnabled = availability == SelectionDeleteAvailability.Enabled,
        )
    }

    LibraryView.Albums -> {
        val byKey = albums.associateBy(::albumSelectionKey)
        val selected = keys.mapNotNull(byKey::get)
        val resolvedSongs = selected.flatMap { it.songs }.distinctByKey { it.id }
        val availability = selectionDeleteAvailability(
            kind = SelectionKind.Albums,
            itemCount = selected.size,
            editablePlaylistCount = 0,
        )
        SelectionMenuData(
            kind = SelectionKind.Albums,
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
        val selected = keys.mapNotNull(byKey::get)
        buildPlaylistSelectionMenuData(selected, allSongs)
    }
}

@Composable
private fun selectionMenuTitle(kind: SelectionKind, count: Int): String = when (kind) {
    SelectionKind.Songs -> pluralStringResource(R.plurals.selection_songs_selected, count, count)
    SelectionKind.Albums -> pluralStringResource(R.plurals.selection_albums_selected, count, count)
    SelectionKind.Artists -> pluralStringResource(R.plurals.selection_artists_selected, count, count)
    SelectionKind.Genres -> pluralStringResource(R.plurals.selection_genres_selected, count, count)
    SelectionKind.Playlists -> pluralStringResource(R.plurals.selection_playlists_selected, count, count)
}

@Composable
private fun SelectionActionMenuSheet(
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
        deleteEnabled = data.deleteEnabled,
        songActionsEnabled = songs.isNotEmpty(),
    )
}

@Composable
private fun LibraryContent(
    songs: List<Song>,
    playlists: List<Playlist>,
    sorts: Map<LibraryTab, LibrarySort>,
    currentSongId: () -> Long?,
    likedSongIds: Set<Long>,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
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
    onAddSongsToPlaylist: (Long, List<Long>) -> Unit,
    onSelectionActiveChange: (Boolean) -> Unit,
    openRequest: LibraryOpenRequest? = null,
    onOpenRequestHandled: () -> Unit = {},
    searchBarModifier: Modifier = Modifier,
    searchIconModifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = LibraryView.Tracks.ordinal) {
        LibraryView.entries.size
    }
    val listStates = remember { LibraryView.entries.map { LazyListState() } }
    val selectedView = LibraryView.entries[pagerState.currentPage]
    var openedAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedArtistKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedGenreKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedPlaylistKey by rememberSaveable { mutableStateOf<String?>(null) }
    var addingSongsPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewPlaylistDialog by rememberSaveable { mutableStateOf(false) }
    val selection = remember(selectedView) { SelectionState() }
    var selectionMenu by remember(selectedView) { mutableStateOf<SelectionMenuData?>(null) }
    var playlistRowMenu by remember(selectedView) { mutableStateOf<Playlist?>(null) }
    val clearSelection: () -> Unit = {
        selection.clear()
        selectionMenu = null
    }
    val tracksSort = sorts.forView(LibraryView.Tracks)
    val albumsSort = sorts.forView(LibraryView.Albums)
    val artistsSort = sorts.forView(LibraryView.Artists)
    val genresSort = sorts.forView(LibraryView.Genre)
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
                    openedPlaylistKey = null
                    addingSongsPlaylistId = null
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
                    openedPlaylistKey = null
                    addingSongsPlaylistId = null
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
        LibraryView.Playlists -> sortedPlaylists.map(::playlistSelectionKey)
    }
    val selectionActive = selection.isActive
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
    val openedPlaylist = openedPlaylistKey?.let { key ->
        playlists.firstOrNull { it.key == key }
    }
    val destination: LibraryDestination? = when {
        addingSongsPlaylistId != null -> LibraryDestination.AddSongs(addingSongsPlaylistId!!)
        openedAlbum != null -> LibraryDestination.Album(openedAlbum.detailKey())
        openedArtist != null -> LibraryDestination.Artist(openedArtist.detailKey())
        openedGenre != null -> LibraryDestination.Genre(openedGenre.detailKey())
        openedPlaylist != null -> LibraryDestination.Playlist(openedPlaylist.key)
        else -> null
    }
    BackHandler(enabled = destination != null) {
        when {
            addingSongsPlaylistId != null -> addingSongsPlaylistId = null
            openedAlbumKey != null -> openedAlbumKey = null
            openedPlaylistKey != null -> openedPlaylistKey = null
            openedGenreKey != null -> openedGenreKey = null
            else -> openedArtistKey = null
        }
    }
    BackHandler(enabled = selection.isActive) {
        clearSelection()
    }
    LaunchedEffect(destination) {
        if (destination != null) clearSelection()
    }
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
                    onSongClick = onSongClick,
                    onSongMenuClick = onSongMenuClick,
                    onShufflePlay = onShufflePlay,
                    onBack = { openedAlbumKey = null },
                )
            }

            is LibraryDestination.Artist -> artists.firstOrNull { it.detailKey() == detail.key }?.let { artist ->
                ArtistDetail(
                    artist = artist,
                    currentSongId = currentSongId,
                    onSongClick = onSongClick,
                    onSongMenuClick = onSongMenuClick,
                    onShufflePlay = onShufflePlay,
                    onAlbumClick = { openedAlbumKey = it.detailKey() },
                    onBack = { openedArtistKey = null },
                )
            }

            is LibraryDestination.Genre -> genres.firstOrNull { it.detailKey() == detail.key }?.let { genre ->
                GenreDetail(
                    genre = genre,
                    currentSongId = currentSongId,
                    onSongClick = onSongClick,
                    onSongMenuClick = onSongMenuClick,
                    onShufflePlay = onShufflePlay,
                    onBack = { openedGenreKey = null },
                )
            }

            is LibraryDestination.Playlist -> playlists.firstOrNull { it.key == detail.key }?.let { playlist ->
                PlaylistDetail(
                    playlist = playlist,
                    songs = songs,
                    currentSongId = currentSongId,
                    onSongClick = onSongClick,
                    onSongMenuClick = onSongMenuClick,
                    onShufflePlay = onShufflePlay,
                    onAddSongs = if (playlist.isDevice) {
                        null
                    } else {
                        { addingSongsPlaylistId = playlist.id }
                    },
                    onBack = { openedPlaylistKey = null },
                )
            }

            is LibraryDestination.AddSongs -> {
                val playlist = playlists.firstOrNull { !it.isDevice && it.id == detail.playlistId }
                AddSongsScreen(
                    playlistName = playlist?.name.orEmpty(),
                    existingSongIds = playlist?.songIds.orEmpty().toSet(),
                    songs = songs,
                    onAdd = { selectedIds ->
                        onAddSongsToPlaylist(detail.playlistId, selectedIds)
                        addingSongsPlaylistId = null
                    },
                    onBack = { addingSongsPlaylistId = null },
                )
            }

            null -> Column(modifier = Modifier.fillMaxSize()) {
                val headerSubtitle = when (selectedView) {
                    LibraryView.Favorite -> pluralStringResource(
                        R.plurals.library_favorite_count,
                        favorites.size,
                        favorites.size,
                    )

                    LibraryView.Tracks -> pluralStringResource(
                        R.plurals.library_song_count,
                        songs.size,
                        songs.size,
                    )

                    LibraryView.Albums -> pluralStringResource(
                        R.plurals.library_album_count,
                        albums.size,
                        albums.size,
                    )

                    LibraryView.Artists -> pluralStringResource(
                        R.plurals.library_artist_count,
                        artists.size,
                        artists.size,
                    )

                    LibraryView.Genre -> pluralStringResource(
                        R.plurals.library_genre_count,
                        genres.size,
                        genres.size,
                    )

                    LibraryView.Playlists -> pluralStringResource(
                        R.plurals.library_playlist_count,
                        sortedPlaylists.size,
                        sortedPlaylists.size,
                    )
                }
                LibraryHeader(
                    view = selectedView,
                    pagerState = pagerState,
                    subtitle = headerSubtitle,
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
                            playlists = sortedPlaylists,
                            allSongs = songs,
                        )
                    },
                    onSearchClick = onSearchClick,
                    onCreatePlaylist = { showNewPlaylistDialog = true },
                    searchBarModifier = searchBarModifier,
                    searchIconModifier = searchIconModifier,
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    key = { LibraryView.entries[it].name },
                ) { page ->
                    val view = LibraryView.entries[page]
                    val listState = listStates[page]
                    when {
                        view == LibraryView.Favorite && favorites.isEmpty() -> {
                            LibraryEmptyMessage(
                                icon = Icons.Rounded.Favorite,
                                title = stringResource(R.string.library_no_favorites_title),
                                body = stringResource(R.string.library_no_favorites_body),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        view == LibraryView.Playlists && sortedPlaylists.isEmpty() -> {
                            LibraryEmptyMessage(
                                icon = Icons.Rounded.QueueMusic,
                                title = stringResource(R.string.library_no_playlists_title),
                                body = stringResource(R.string.library_no_playlists_body),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        else -> {
                            val canLoadArtwork = {
                                !listState.isScrollInProgress && !pagerState.isScrollInProgress
                            }
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 128.dp),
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
                                            onMenuClick = { onSongMenuClick(sortedTracks, index) },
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
                                            onMenuClick = { onSongMenuClick(favorites, index) },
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
    if (showNewPlaylistDialog) {
        NewPlaylistDialog(
            onDismiss = { showNewPlaylistDialog = false },
            onCreate = { name ->
                showNewPlaylistDialog = false
                onCreatePlaylist(name) { id ->
                    openedPlaylistKey = Playlist.localKey(id)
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
    data class Playlist(val key: String) : LibraryDestination
    data class AddSongs(val playlistId: Long) : LibraryDestination
}

@Composable
private fun AlbumDetail(
    album: AlbumCollection,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 128.dp),
        ) {
            item(key = "album-hero") {
                CollectionHero(
                    imageSong = album.songs.first(),
                    title = album.name,
                    subtitle = collectionSongCount(album.songCount),
                    onShuffle = { onShufflePlay(album.songs) },
                    onPlay = { onSongClick(album.songs, 0) },
                )
            }
            itemsIndexed(
                album.songs,
                key = { _, song -> "album-song-${song.id}" },
            ) { index, song ->
                SongRow(
                    song = song,
                    isCurrent = song.id == currentSongId(),
                    canLoadArtwork = { !listState.isScrollInProgress },
                    onClick = { onSongClick(album.songs, index) },
                    onMenuClick = { onSongMenuClick(album.songs, index) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                    showArtwork = false,
                )
            }
        }
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }
    }
}

private enum class ArtistTab { Songs, Albums }

@Composable
private fun ArtistDetail(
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
    val albums = remember(artist) {
        artist.songs.toAlbums().sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )
    }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }
    val headerOffset by remember(pagerState, listStates, headerHeightPx) {
        derivedStateOf {
            val listState = listStates[pagerState.currentPage]
            val scrolled = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset
            } else {
                headerHeightPx
            }
            -scrolled.coerceIn(0, headerHeightPx).toFloat()
        }
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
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
                item(key = "artist-header-spacer") {
                    Spacer(Modifier.height(headerHeight))
                }
                when (tab) {
                    ArtistTab.Songs -> itemsIndexed(
                        artist.songs,
                        key = { _, song -> "artist-song-${song.id}" },
                    ) { index, song ->
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentSongId(),
                            canLoadArtwork = canLoadArtwork,
                            onClick = { onSongClick(artist.songs, index) },
                            onMenuClick = { onSongMenuClick(artist.songs, index) },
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = headerOffset }
                .background(MaterialTheme.colorScheme.surface)
                .onSizeChanged { headerHeightPx = it.height },
        ) {
            CollectionHero(
                imageSong = artist.songs.first(),
                title = artist.name,
                subtitle = stringResource(
                    R.string.library_artist_summary,
                    collectionSongCount(artist.songCount),
                    collectionAlbumCount(artist.albumCount),
                ),
                onShuffle = { onShufflePlay(artist.songs) },
                onPlay = { onSongClick(artist.songs, 0) },
            )
            ArtistTabs(pagerState = pagerState)
        }
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }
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

@Composable
private fun GenreDetail(
    genre: GenreCollection,
    currentSongId: () -> Long?,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongMenuClick: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 128.dp),
        ) {
            item(key = "genre-hero") {
                CollectionHero(
                    imageSong = null,
                    title = genre.name,
                    subtitle = collectionSongCount(genre.songCount),
                    onShuffle = { onShufflePlay(genre.songs) },
                    onPlay = { onSongClick(genre.songs, 0) },
                )
            }
            itemsIndexed(
                genre.songs,
                key = { _, song -> "genre-song-${song.id}" },
            ) { index, song ->
                SongRow(
                    song = song,
                    isCurrent = song.id == currentSongId(),
                    canLoadArtwork = { !listState.isScrollInProgress },
                    onClick = { onSongClick(genre.songs, index) },
                    onMenuClick = { onSongMenuClick(genre.songs, index) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }
    }
}

@Composable
private fun PlaylistDetail(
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
    val playlistSongs = remember(songs, playlist.songIds) {
        val byId = songs.associateBy { it.id }
        playlist.songIds.mapNotNull(byId::get)
    }
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 128.dp),
        ) {
            item(key = "playlist-hero") {
                CollectionHero(
                    imageSong = null,
                    title = playlist.name,
                    subtitle = playlistSongCountLabel(playlist.songCount, playlist.isDevice),
                    onShuffle = { onShufflePlay(playlistSongs) },
                    onPlay = { onSongClick(playlistSongs, 0) },
                )
            }
            if (onAddSongs != null) {
                item(key = "playlist-add-songs") {
                    FilledTonalButton(
                        onClick = onAddSongs,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.playlist_add_songs),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (playlistSongs.isEmpty()) {
                item(key = "playlist-empty") {
                    LibraryEmptyMessage(
                        icon = Icons.Rounded.QueueMusic,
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
                    playlistSongs,
                    key = { _, song -> "playlist-song-${song.id}" },
                ) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentSongId(),
                        canLoadArtwork = { !listState.isScrollInProgress },
                        onClick = { onSongClick(playlistSongs, index) },
                        onMenuClick = { onSongMenuClick(playlistSongs, index) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }
    }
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
    val listState = rememberLazyListState()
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
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 128.dp),
        ) {
            itemsIndexed(songs, key = { _, song -> "add-song-${song.id}" }) { _, song ->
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
                    canLoadArtwork = { !listState.isScrollInProgress },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollectionHero(
    imageSong: Song?,
    title: String,
    subtitle: String,
    onShuffle: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    if (imageSong != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            AlbumArt(
                song = imageSong,
                shape = RectangleShape,
                modifier = Modifier.fillMaxSize(),
                iconSize = 64.dp,
                size = ArtworkSize.Large,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(
                        Brush.verticalGradient(
                            0f to surface.copy(alpha = 0.8f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to surface.copy(alpha = 0.55f),
                            1f to surface,
                        ),
                    ),
            )
            HeroTextRow(
                title = title,
                subtitle = subtitle,
                onShuffle = onShuffle,
                onPlay = onPlay,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            )
        }
    } else {
        HeroTextRow(
            title = title,
            subtitle = subtitle,
            onShuffle = onShuffle,
            onPlay = onPlay,
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 14.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroTextRow(
    title: String,
    subtitle: String,
    onShuffle: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val pressedCookieShape = MaterialShapes.Cookie12Sided.toShape()
    val buttonShapes = IconButtonDefaults.shapes(
        shape = cookieShape,
        pressedShape = pressedCookieShape,
    )
    val shuffleColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    )
    val playColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.tertiary,
        contentColor = MaterialTheme.colorScheme.onTertiary,
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MarqueeText(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(96.dp),
        ) {
            FilledTonalIconButton(
                onClick = onShuffle,
                shapes = buttonShapes,
                colors = shuffleColors,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.shuffle_label),
                    modifier = Modifier.size(20.dp),
                )
            }
            FilledTonalIconButton(
                onClick = onPlay,
                shapes = buttonShapes,
                colors = playColors,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(58.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.action_play),
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

private fun <T> List<T>.sortedFor(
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
private fun collectionSongCount(count: Int): String =
    pluralStringResource(R.plurals.library_collection_song_count, count, count)

@Composable
internal fun playlistSongCountLabel(count: Int, isDevice: Boolean): String {
    val songCount = collectionSongCount(count)
    return if (isDevice) {
        stringResource(R.string.playlist_device_subtitle, songCount)
    } else {
        songCount
    }
}

@Composable
private fun collectionAlbumCount(count: Int): String =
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
private fun CollectionRowShell(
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
private fun AlbumRow(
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
            {
                IconButton(
                    onClick = menuClick,
                    shape = MenuButtonShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_playlist_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    ) {
        PlaylistIcon()
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(playlist.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(playlistSongCountLabel(playlist.songCount, playlist.isDevice))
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
private fun ShufflePill(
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
private fun SelectionActionBar(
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

private val SelectionPillPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)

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

private val RowSidePadding = 12.dp
private val RowTopGap = 8.dp
private val HeaderCurveRadius = 32.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortMenuButton(
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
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
private fun SortPill(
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
) {
    Column(modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(
            text = stringResource(R.string.sort_sheet_title),
            style = MaterialTheme.typography.titleLargeEmphasized,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        SortField.entries.forEach { field ->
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
private fun LibraryEmptyMessage(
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
