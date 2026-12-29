package com.xucenh.harmona.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.searchPlaylists
import com.xucenh.harmona.ui.components.DrawerHandle
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar
import com.xucenh.harmona.ui.theme.HarmonaTheme

private const val AddToPlaylistHeightFraction = 0.82f
private val AddToPlaylistHorizontalPadding = 20.dp
private val AddToPlaylistSearchHeight = 56.dp
private val AddToPlaylistButtonHeight = 56.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddToPlaylistDrawer(
    songIds: List<Long>,
    playlists: List<Playlist>,
    onDismissRequest: () -> Unit,
    onCreatePlaylist: (String, (Long) -> Unit) -> Unit,
    onAddToPlaylists: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val sheetShape = MaterialTheme.shapes.extraLargeIncreased.copy(
        bottomStart = CornerSize(0),
        bottomEnd = CornerSize(0),
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            AddToPlaylistSheetContent(
                songIds = songIds,
                playlists = playlists,
                onCreatePlaylist = onCreatePlaylist,
                onAddToPlaylists = onAddToPlaylists,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxHeight * AddToPlaylistHeightFraction),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddToPlaylistSheetContent(
    songIds: List<Long>,
    playlists: List<Playlist>,
    onCreatePlaylist: (String, (Long) -> Unit) -> Unit,
    onAddToPlaylists: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var showNewPlaylistDialog by rememberSaveable { mutableStateOf(false) }
    val filteredPlaylists = remember(playlists, query) {
        if (query.isBlank()) playlists else playlists.searchPlaylists(query)
    }

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .imePadding(),
    ) {
        AddToPlaylistContent(
            songIds = songIds,
            playlists = filteredPlaylists,
            hasAnyPlaylists = playlists.isNotEmpty(),
            query = query,
            selectedIds = selectedIds,
            onQueryChange = { query = it },
            onNewPlaylistClick = { showNewPlaylistDialog = true },
            onTogglePlaylist = { playlistId ->
                selectedIds = if (playlistId in selectedIds) {
                    selectedIds - playlistId
                } else {
                    selectedIds + playlistId
                }
            },
            onAdd = {
                val ids = selectedIds.toList()
                selectedIds = emptySet()
                onAddToPlaylists(ids)
            },
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }

    if (showNewPlaylistDialog) {
        NewPlaylistDialog(
            onDismiss = { showNewPlaylistDialog = false },
            onCreate = { name ->
                showNewPlaylistDialog = false
                onCreatePlaylist(name) { playlistId ->
                    selectedIds = selectedIds + playlistId
                    query = ""
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddToPlaylistContent(
    songIds: List<Long>,
    playlists: List<Playlist>,
    hasAnyPlaylists: Boolean,
    query: String,
    selectedIds: Set<Long>,
    onQueryChange: (String) -> Unit,
    onNewPlaylistClick: () -> Unit,
    onTogglePlaylist: (Long) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val selectedCount = selectedIds.size
    val listState = rememberLazyListState()
    val scrollbarVisible = rememberScrollbarVisible(listState)
    Column(modifier = modifier) {
        DrawerHandle(Modifier.align(Alignment.CenterHorizontally))
        Text(
            text = stringResource(R.string.playlist_picker_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            modifier = Modifier.padding(horizontal = AddToPlaylistHorizontalPadding),
        )
        Spacer(Modifier.height(12.dp))
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AddToPlaylistHorizontalPadding)
                .height(AddToPlaylistSearchHeight),
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            placeholder = {
                Text(
                    text = stringResource(R.string.playlist_picker_search_hint),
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
                    IconButton(onClick = { onQueryChange("") }) {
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
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AddToPlaylistHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NewPlaylistPill(onClick = onNewPlaylistClick)
        }
        Spacer(Modifier.height(8.dp))
        if (playlists.isEmpty()) {
            AddToPlaylistEmptyState(
                hasAnyPlaylists = hasAnyPlaylists,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScrollbar(listState),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = if (scrollbarVisible) ScrollbarListEndPadding else 12.dp,
                    top = 4.dp,
                    bottom = 8.dp,
                ),
            ) {
                items(playlists, key = { it.key }) { playlist ->
                    val alreadyAdded = !playlist.isDevice && songIds.isNotEmpty() &&
                        songIds.all { it in playlist.songIds }
                    val selected = !playlist.isDevice && playlist.id in selectedIds
                    AddToPlaylistRow(
                        playlist = playlist,
                        alreadyAdded = alreadyAdded,
                        selected = selected,
                        enabled = !playlist.isDevice && !alreadyAdded,
                        onToggle = { onTogglePlaylist(playlist.id) },
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AddToPlaylistHorizontalPadding,
                    end = AddToPlaylistHorizontalPadding,
                    top = 8.dp,
                    bottom = 16.dp,
                ),
        ) {
            Button(
                onClick = onAdd,
                enabled = selectedCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AddToPlaylistButtonHeight),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (selectedCount == 0) {
                        stringResource(R.string.action_add)
                    } else {
                        stringResource(R.string.action_add_count, selectedCount)
                    },
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AddToPlaylistEmptyState(
    hasAnyPlaylists: Boolean,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(
        if (hasAnyPlaylists) {
            R.string.playlist_picker_no_matches_title
        } else {
            R.string.library_no_playlists_title
        },
    )
    val body = stringResource(
        if (hasAnyPlaylists) {
            R.string.playlist_picker_no_matches_body
        } else {
            R.string.library_no_playlists_body
        },
    )
    Column(
        modifier = modifier.padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddToPlaylistRow(
    playlist: Playlist,
    alreadyAdded: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val checked = alreadyAdded || selected
    val indicatorColor = when {
        playlist.isDevice || alreadyAdded -> colorScheme.surfaceContainerHighest
        selected -> colorScheme.primary
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .selectable(
                selected = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onClick = onToggle,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistIcon()
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            CollectionTitle(playlist.name)
            Spacer(Modifier.height(2.dp))
            CollectionSubtitle(playlistSongCountLabel(playlist.songCount, playlist.isDevice))
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(indicatorColor)
                .then(
                    if (enabled && !checked) {
                        Modifier.border(2.dp, colorScheme.outline, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                playlist.isDevice -> Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )

                checked -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (alreadyAdded) {
                        colorScheme.onSurfaceVariant
                    } else {
                        colorScheme.onPrimary
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 680, showBackground = true)
@Composable
private fun AddToPlaylistContentPreview() {
    HarmonaTheme(dynamicColor = false) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            AddToPlaylistContent(
                songIds = listOf(42L),
                playlists = listOf(
                    Playlist(
                        id = 1L,
                        name = "Road Trip",
                        dateAddedSeconds = 0L,
                        songIds = listOf(42L, 7L),
                    ),
                    Playlist(
                        id = 2L,
                        name = "Chill",
                        dateAddedSeconds = 0L,
                        songIds = listOf(7L),
                    ),
                    Playlist(
                        id = 3L,
                        name = "On device mix",
                        dateAddedSeconds = 0L,
                        songIds = emptyList(),
                        isDevice = true,
                    ),
                ),
                hasAnyPlaylists = true,
                query = "",
                selectedIds = setOf(2L),
                onQueryChange = {},
                onNewPlaylistClick = {},
                onTogglePlaylist = {},
                onAdd = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
