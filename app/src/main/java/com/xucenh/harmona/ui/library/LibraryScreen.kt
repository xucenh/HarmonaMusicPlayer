package com.xucenh.harmona.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.toAlbums
import com.xucenh.harmona.data.toArtists
import com.xucenh.harmona.data.toGenres
import com.xucenh.harmona.ui.LibraryUiState
import com.xucenh.harmona.ui.components.AlbumArt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    sort: LibrarySort,
    currentSongId: Long?,
    likedSongIds: Set<Long>,
    permissionDenied: Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSortSelected: (SortField) -> Unit,
    onShufflePlay: () -> Unit,
    onSearchClick: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    searchBarModifier: Modifier = Modifier,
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
                        playlists = state.playlists,
                        sort = sort,
                        currentSongId = currentSongId,
                        likedSongIds = likedSongIds,
                        onSongClick = onSongClick,
                        onSortSelected = onSortSelected,
                        onShufflePlay = onShufflePlay,
                        onSearchClick = onSearchClick,
                        searchBarModifier = searchBarModifier,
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
    onViewSelected: (LibraryView) -> Unit,
    songCount: Int,
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    onShufflePlay: () -> Unit,
    onSearchClick: () -> Unit,
    searchBarModifier: Modifier = Modifier,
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
            Column(modifier = Modifier.padding(top = 16.dp)) {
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
                    FilledTonalIconButton(
                        onClick = onSearchClick,
                        modifier = searchBarModifier,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search_hint),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = pluralStringResource(R.plurals.library_song_count, songCount, songCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(12.dp))
                ViewTabs(
                    selected = view,
                    onViewSelected = onViewSelected,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(RowTopGap))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RowSidePadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShufflePill(onClick = onShufflePlay)
            SortMenuButton(
                sort = sort,
                onSortSelected = onSortSelected,
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ViewTabs(
    selected: LibraryView,
    onViewSelected: (LibraryView) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LibraryView.entries.forEach { view ->
            ToggleButton(
                checked = view == selected,
                onCheckedChange = { onViewSelected(view) },
                buttonSize = ToggleButtonSize.ExtraSmall,
                shapes = PillToggleButtonShapes,
                icon = {
                    Icon(
                        imageVector = view.icon,
                        contentDescription = null,
                    )
                },
            ) {
                Text(stringResource(view.labelRes))
            }
        }
    }
}

private val PillToggleButtonShapes = ToggleButtonShapes(
    shape = CircleShape,
    pressedShape = CircleShape,
    checkedShape = CircleShape,
)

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
        LibraryView.Tracks -> R.string.library_view_tracks
        LibraryView.Albums -> R.string.library_view_albums
        LibraryView.Artists -> R.string.library_view_artists
        LibraryView.Genre -> R.string.library_view_genre
        LibraryView.Playlists -> R.string.library_view_playlists
        LibraryView.Favorite -> R.string.library_view_favorite
    }

private enum class LibraryView {
    Tracks,
    Albums,
    Artists,
    Genre,
    Playlists,
    Favorite,
}

@Composable
private fun LibraryContent(
    songs: List<Song>,
    playlists: List<Playlist>,
    sort: LibrarySort,
    currentSongId: Long?,
    likedSongIds: Set<Long>,
    onSongClick: (List<Song>, Int) -> Unit,
    onSortSelected: (SortField) -> Unit,
    onShufflePlay: () -> Unit,
    onSearchClick: () -> Unit,
    searchBarModifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var selectedView by rememberSaveable { mutableStateOf(LibraryView.Tracks) }
    LaunchedEffect(sort, selectedView) {
        listState.scrollToItem(0)
    }
    val albums = remember(songs, sort) {
        songs.toAlbums().sortedFor(
            sort = sort,
            name = { album ->
                if (sort.field == SortField.Artist) album.artists.joinToString(", ") else album.name
            },
            newest = { it.newestAddedSeconds },
        )
    }
    val artists = remember(songs, sort) {
        songs.toArtists().sortedFor(
            sort = sort,
            name = { it.name },
            newest = { it.newestAddedSeconds },
        )
    }
    val genres = remember(songs, sort) {
        songs.toGenres().sortedFor(
            sort = sort,
            name = { it.name },
            newest = { it.newestAddedSeconds },
        )
    }
    val sortedPlaylists = remember(playlists, sort) {
        playlists.sortedFor(
            sort = sort,
            name = { it.name },
            newest = { it.dateAddedSeconds },
        )
    }
    val favorites = remember(songs, likedSongIds) {
        songs.filter { it.id in likedSongIds }
    }

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        LibraryHeader(
            view = selectedView,
            onViewSelected = { selectedView = it },
            songCount = songs.size,
            sort = sort,
            onSortSelected = onSortSelected,
            onShufflePlay = onShufflePlay,
            onSearchClick = onSearchClick,
            searchBarModifier = searchBarModifier,
        )
        when {
            selectedView == LibraryView.Favorite && favorites.isEmpty() -> {
                LibraryEmptyMessage(
                    icon = Icons.Rounded.Favorite,
                    title = stringResource(R.string.library_no_favorites_title),
                    body = stringResource(R.string.library_no_favorites_body),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }

            selectedView == LibraryView.Playlists && sortedPlaylists.isEmpty() -> {
                LibraryEmptyMessage(
                    icon = Icons.Rounded.QueueMusic,
                    title = stringResource(R.string.library_no_playlists_title),
                    body = stringResource(R.string.library_no_playlists_body),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 128.dp),
                ) {
                    when (selectedView) {
                        LibraryView.Tracks -> itemsIndexed(
                            songs,
                            key = { _, song -> "track-${song.id}" },
                        ) { index, song ->
                            SongRow(
                                song = song,
                                isCurrent = song.id == currentSongId,
                                canLoadArtwork = { !listState.isScrollInProgress },
                                onClick = { onSongClick(songs, index) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }

                        LibraryView.Albums -> items(
                            albums,
                            key = { "album-${it.id}-${it.name}" },
                        ) { album ->
                            AlbumRow(
                                album = album,
                                canLoadArtwork = { !listState.isScrollInProgress },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }

                        LibraryView.Artists -> items(
                            artists,
                            key = { "artist-${it.name}" },
                        ) { artist ->
                            ArtistRow(
                                artist = artist,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }

                        LibraryView.Genre -> items(
                            genres,
                            key = { "genre-${it.name}" },
                        ) { genre ->
                            GenreRow(
                                genre = genre,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }

                        LibraryView.Playlists -> items(
                            sortedPlaylists,
                            key = { "playlist-${it.id}" },
                        ) { playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }

                        LibraryView.Favorite -> itemsIndexed(
                            favorites,
                            key = { _, song -> "favorite-${song.id}" },
                        ) { index, song ->
                            SongRow(
                                song = song,
                                isCurrent = song.id == currentSongId,
                                canLoadArtwork = { !listState.isScrollInProgress },
                                onClick = { onSongClick(favorites, index) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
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
private fun collectionAlbumCount(count: Int): String =
    pluralStringResource(R.plurals.library_collection_album_count, count, count)

@Composable
private fun CollectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CollectionSubtitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AlbumRow(
    album: AlbumCollection,
    canLoadArtwork: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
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
        Spacer(Modifier.width(10.dp))
        Text(
            text = collectionSongCount(album.songCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ArtistRow(
    artist: ArtistCollection,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(playlist.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(collectionSongCount(playlist.songCount))
        }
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
