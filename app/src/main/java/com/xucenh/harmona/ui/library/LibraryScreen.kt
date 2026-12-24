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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.ui.LibraryUiState
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.formatDuration

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    sort: LibrarySort,
    currentSongId: Long?,
    permissionDenied: Boolean,
    onSongClick: (Int) -> Unit,
    onSortSelected: (SortField) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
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
                    SongList(
                        songs = state.songs,
                        sort = sort,
                        currentSongId = currentSongId,
                        onSongClick = onSongClick,
                        onSortSelected = onSortSelected,
                    )
                }
            }
        }
    }
}

@Composable
private fun SongList(
    songs: List<Song>,
    sort: LibrarySort,
    currentSongId: Long?,
    onSongClick: (Int) -> Unit,
    onSortSelected: (SortField) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(sort) {
        listState.scrollToItem(0)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 128.dp),
    ) {
        item(key = "header") {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = pluralStringResource(R.plurals.library_song_count, songs.size, songs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                SortTabs(sort = sort, onSortSelected = onSortSelected)
            }
        }
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            SongRow(
                song = song,
                isCurrent = song.id == currentSongId,
                canLoadArtwork = { !listState.isScrollInProgress },
                onClick = { onSongClick(index) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SortTabs(
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SortField.entries.forEach { field ->
            val selected = field == sort.field
            val direction = stringResource(
                if (sort.ascending) R.string.sort_ascending else R.string.sort_descending,
            )
            ToggleButton(
                checked = selected,
                onCheckedChange = { onSortSelected(field) },
                buttonSize = ToggleButtonSize.ExtraSmall,
                icon = if (selected) {
                    {
                        Icon(
                            imageVector = if (sort.ascending) {
                                Icons.Rounded.ArrowUpward
                            } else {
                                Icons.Rounded.ArrowDownward
                            },
                            contentDescription = null,
                        )
                    }
                } else {
                    null
                },
                modifier = if (selected) {
                    Modifier.semantics { stateDescription = direction }
                } else {
                    Modifier
                },
            ) {
                Text(stringResource(field.labelRes))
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
private fun SongRow(
    song: Song,
    isCurrent: Boolean,
    canLoadArtwork: () -> Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (isCurrent) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(containerColor)
            .clickable(onClick = onClick)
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
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Equalizer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = if (isCurrent) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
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
        Spacer(Modifier.height(24.dp))
        actions()
    }
}
