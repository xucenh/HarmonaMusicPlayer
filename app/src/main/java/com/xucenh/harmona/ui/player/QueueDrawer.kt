package com.xucenh.harmona.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.ui.QueueTrack
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.components.headerCurveContentShape

@Composable
fun QueueDrawer(
    tracks: List<QueueTrack>,
    currentMediaIndex: Int,
    onMove: (fromMediaIndex: Int, toMediaIndex: Int) -> Unit,
    onRemove: (mediaIndex: Int) -> Unit,
    onPlay: (mediaIndex: Int) -> Unit,
    onClose: () -> Unit,
    onPullBy: (deltaY: Float) -> Unit,
    onPullRelease: (velocityY: Float) -> Unit,
    onQueueProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val pull = rememberQueuePullState(onPullBy, onPullRelease, onQueueProgress)
    val headerDragState = rememberDraggableState { deltaY -> pull.pullBy(deltaY) }
    val emptyTitle = stringResource(R.string.queue_empty_title)
    val emptyBody = stringResource(R.string.queue_empty_body)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val upNextCount = tracks.count { it.mediaIndex > currentMediaIndex }
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            QueueHeader(
                count = upNextCount,
                onClose = onClose,
                modifier = Modifier.draggable(
                    orientation = Orientation.Vertical,
                    state = headerDragState,
                    onDragStopped = { velocity -> pull.releasePull(velocity) },
                ),
            )
            Spacer(Modifier.height(QueueTopGap))
            QueueList(
                items = tracks,
                currentIndex = currentMediaIndex,
                idOf = { it.song.id },
                indexOf = { it.mediaIndex },
                titleOf = { it.song.title },
                artistOf = { it.song.artist },
                onMove = onMove,
                onRemove = onRemove,
                onPlay = onPlay,
                artwork = { track, canLoad ->
                    AlbumArt(
                        song = track.song,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.size(48.dp),
                        iconSize = 22.dp,
                        canLoad = canLoad,
                    )
                },
                emptyTitle = emptyTitle,
                emptyBody = emptyBody,
                pull = pull,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(headerCurveContentShape()),
            )
        }
    }
}

@Composable
private fun QueueHeader(
    count: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .headerCurveBackground(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.action_close_queue),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.queue_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.queue_up_next_count,
                        count,
                        count,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
