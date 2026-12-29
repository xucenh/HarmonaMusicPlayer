package com.xucenh.harmona.ui.library

import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.DrawerHandle
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar
import com.xucenh.harmona.ui.theme.HarmonaTheme

private const val SongMenuHeightFraction = 0.6f
private const val SongMenuAddToQueueWeight = 1.4f
private val SongMenuButtonHeight = 64.dp
private val SongMenuIconSize = 24.dp
private val SongMenuArtworkSize = 86.4.dp
private val SongMenuArtworkGap = 16.dp
private val SongMenuGap = 10.dp
private val SongMenuContentGap = 12.dp
private val SongMenuHorizontalPadding = 20.dp
private val SongMenuBottomPadding = 16.dp
private val SongMenuTitleGap = 4.dp
private val SongMenuTextGap = 8.dp
private val SongMenuActionPadding = 14.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SongMenuDrawer(
    song: Song,
    liked: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit = {},
    onToggleLike: () -> Unit = {},
    onShare: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onPlayNext: () -> Unit = {},
    onDelete: () -> Unit = {},
    onPlaylist: () -> Unit = {},
    onRemoveFromPlaylist: (() -> Unit)? = null,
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
            SongMenuSheetContent(
                song = song,
                liked = liked,
                onPlay = onPlay,
                onToggleLike = onToggleLike,
                onShare = onShare,
                onAddToQueue = onAddToQueue,
                onPlayNext = onPlayNext,
                onDelete = onDelete,
                onPlaylist = onPlaylist,
                onRemoveFromPlaylist = onRemoveFromPlaylist,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * SongMenuHeightFraction),
            )
        }
    }
}

@Composable
internal fun SongMenuSheetContent(
    song: Song,
    liked: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onShare: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onDelete: () -> Unit,
    onPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val scrollbarVisible = rememberScrollbarVisible(scrollState)
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .verticalScrollbar(scrollState)
            .verticalScroll(scrollState),
    ) {
        DrawerHandle(Modifier.align(Alignment.CenterHorizontally))
        SongMenuContent(
            song = song,
            liked = liked,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onShare = onShare,
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onDelete = onDelete,
            onPlaylist = onPlaylist,
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            modifier = Modifier.fillMaxWidth(),
            contentEndPadding = if (scrollbarVisible) {
                ScrollbarListEndPadding
            } else {
                SongMenuHorizontalPadding
            },
        )
    }
}

@Composable
internal fun SongMenuContent(
    song: Song,
    liked: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onShare: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onDelete: () -> Unit,
    onPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentEndPadding: Dp = SongMenuHorizontalPadding,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(
            start = SongMenuHorizontalPadding,
            end = contentEndPadding,
            bottom = SongMenuBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(SongMenuContentGap),
    ) {
        SongMenuHeader(song = song)
        SongMenuActionRow {
            SongMenuIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.action_share),
                containerColor = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
                onClick = onShare,
            )
            SongMenuIconButton(
                icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (liked) R.string.action_unlike else R.string.action_like,
                ),
                containerColor = colorScheme.tertiaryContainer,
                contentColor = colorScheme.onTertiaryContainer,
                onClick = onToggleLike,
            )
            SongMenuActionButton(
                icon = Icons.Rounded.PlayArrow,
                label = stringResource(R.string.action_play),
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
                onClick = onPlay,
                modifier = Modifier.weight(1f),
            )
        }
        SongMenuActionRow {
            SongMenuActionButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.action_add_to_queue),
                containerColor = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer,
                onClick = onAddToQueue,
                modifier = Modifier.weight(SongMenuAddToQueueWeight),
            )
            SongMenuActionButton(
                icon = Icons.Rounded.SkipNext,
                label = stringResource(R.string.action_play_next),
                containerColor = colorScheme.secondary,
                contentColor = colorScheme.onSecondary,
                onClick = onPlayNext,
                modifier = Modifier.weight(1f),
            )
        }
        SongMenuActionRow {
            SongMenuActionButton(
                icon = Icons.Rounded.Delete,
                label = stringResource(R.string.action_delete),
                containerColor = colorScheme.errorContainer,
                contentColor = colorScheme.onErrorContainer,
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
            SongMenuActionButton(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.action_playlist),
                containerColor = colorScheme.tertiary,
                contentColor = colorScheme.onTertiary,
                onClick = onPlaylist,
                modifier = Modifier.weight(1f),
            )
        }
        if (onRemoveFromPlaylist != null) {
            SongMenuActionRow {
                SongMenuActionButton(
                    icon = Icons.Rounded.PlaylistRemove,
                    label = stringResource(R.string.action_remove_from_playlist),
                    containerColor = colorScheme.tertiaryContainer,
                    contentColor = colorScheme.onTertiaryContainer,
                    onClick = onRemoveFromPlaylist,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SelectionMenuSheet(
    title: String,
    onDismissRequest: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    deleteEnabled: Boolean = true,
    songActionsEnabled: Boolean = true,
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
        SelectionMenuContent(
            title = title,
            onPlay = onPlay,
            onShuffle = onShuffle,
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onAddToPlaylist = onAddToPlaylist,
            onShare = onShare,
            onDelete = onDelete,
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            deleteEnabled = deleteEnabled,
            songActionsEnabled = songActionsEnabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun SelectionMenuContent(
    title: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    deleteEnabled: Boolean = true,
    songActionsEnabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(
                start = SongMenuHorizontalPadding,
                end = SongMenuHorizontalPadding,
                bottom = SongMenuBottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(SongMenuContentGap),
    ) {
        DrawerHandle(Modifier.align(Alignment.CenterHorizontally))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        SongMenuActionRow {
            SongMenuActionButton(
                icon = Icons.Rounded.PlayArrow,
                label = stringResource(R.string.action_play),
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
                enabled = songActionsEnabled,
                onClick = onPlay,
                modifier = Modifier.weight(SongMenuAddToQueueWeight),
            )
            SongMenuActionButton(
                icon = Icons.Rounded.Shuffle,
                label = stringResource(R.string.shuffle_label),
                containerColor = colorScheme.tertiary,
                contentColor = colorScheme.onTertiary,
                enabled = songActionsEnabled,
                onClick = onShuffle,
                modifier = Modifier.weight(1f),
            )
        }
        SongMenuActionRow {
            SongMenuActionButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.action_add_to_queue),
                containerColor = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer,
                enabled = songActionsEnabled,
                onClick = onAddToQueue,
                modifier = Modifier.weight(SongMenuAddToQueueWeight),
            )
            SongMenuActionButton(
                icon = Icons.Rounded.SkipNext,
                label = stringResource(R.string.action_play_next),
                containerColor = colorScheme.secondary,
                contentColor = colorScheme.onSecondary,
                enabled = songActionsEnabled,
                onClick = onPlayNext,
                modifier = Modifier.weight(1f),
            )
        }
        SongMenuActionRow {
            SongMenuActionButton(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.action_playlist),
                containerColor = colorScheme.tertiaryContainer,
                contentColor = colorScheme.onTertiaryContainer,
                enabled = songActionsEnabled,
                onClick = onAddToPlaylist,
                modifier = Modifier.weight(1f),
            )
            SongMenuActionButton(
                icon = Icons.Rounded.Share,
                label = stringResource(R.string.action_share),
                containerColor = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
                enabled = songActionsEnabled,
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
        }
        if (onDelete != null || onRemoveFromPlaylist != null) {
            SongMenuActionRow {
                if (onDelete != null) {
                    SongMenuActionButton(
                        icon = Icons.Rounded.Delete,
                        label = stringResource(R.string.action_delete),
                        containerColor = colorScheme.errorContainer,
                        contentColor = colorScheme.onErrorContainer,
                        enabled = deleteEnabled,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (onRemoveFromPlaylist != null) {
                    SongMenuActionButton(
                        icon = Icons.Rounded.PlaylistRemove,
                        label = stringResource(R.string.action_remove_from_playlist),
                        containerColor = colorScheme.tertiaryContainer,
                        contentColor = colorScheme.onTertiaryContainer,
                        enabled = songActionsEnabled,
                        onClick = onRemoveFromPlaylist,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SongMenuHeader(
    song: Song,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            song = song,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.size(SongMenuArtworkSize),
            iconSize = 32.dp,
        )
        Spacer(Modifier.width(SongMenuArtworkGap))
        Column(modifier = Modifier.weight(1f)) {
            MarqueeText(
                text = song.title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(SongMenuTitleGap))
            MarqueeText(
                text = song.artist,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SongMenuActionRow(
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SongMenuGap),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun SongMenuIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.size(SongMenuButtonHeight),
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(SongMenuIconSize),
        )
    }
}

@Composable
private fun SongMenuActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(SongMenuButtonHeight),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = SongMenuActionPadding),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(SongMenuIconSize),
        )
        Spacer(Modifier.width(SongMenuTextGap))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(widthDp = 390, heightDp = 420, showBackground = true)
@Composable
private fun SongMenuContentPreview() {
    HarmonaTheme(dynamicColor = false) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                SongMenuSheetContent(
                    song = Song(
                        id = 1L,
                        title = "Long song title that keeps scrolling across the menu header",
                        artist = "The Example Artist",
                        album = "Example Album",
                        genre = "Pop",
                        albumId = 10L,
                        durationMs = 210_000L,
                        dateAddedSeconds = 0L,
                        contentUri = Uri.EMPTY,
                        artworkUri = null,
                        folderPath = null,
                    ),
                    liked = true,
                    onPlay = {},
                    onToggleLike = {},
                    onShare = {},
                    onAddToQueue = {},
                    onPlayNext = {},
                    onDelete = {},
                    onPlaylist = {},
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
