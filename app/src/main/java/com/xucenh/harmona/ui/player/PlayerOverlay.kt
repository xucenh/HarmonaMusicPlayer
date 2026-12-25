package com.xucenh.harmona.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.playback.RepeatMode
import com.xucenh.harmona.ui.PlaybackUiState
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.formatDuration
import kotlinx.coroutines.launch

@Composable
fun PlayerOverlay(
    visible: Boolean,
    song: Song?,
    playback: PlaybackUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val scope = rememberCoroutineScope()
        val offset = remember { Animatable(heightPx) }

        LaunchedEffect(visible, heightPx) {
            if (visible) {
                offset.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
            } else {
                offset.animateTo(heightPx, tween(durationMillis = 320, easing = FastOutSlowInEasing))
            }
        }
        if (!visible && offset.value >= heightPx) return@BoxWithConstraints

        val fraction = (offset.value / heightPx).coerceIn(0f, 1f)
        val corner = (32f * fraction).dp
        val shape = RoundedCornerShape(topStart = corner, topEnd = corner)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = offset.value }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            offset.snapTo((offset.value + delta).coerceIn(0f, heightPx))
                        }
                    },
                    onDragStopped = { velocity ->
                        scope.launch {
                            if (velocity > COLLAPSE_VELOCITY || offset.value > heightPx * COLLAPSE_FRACTION) {
                                onCollapse()
                            } else {
                                offset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    },
                ),
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                MaterialTheme.colorScheme.surface,
                            ),
                            endY = 1500f,
                        ),
                    ),
            ) {
                val current = song
                if (current != null) {
                    PlayerContent(
                        song = current,
                        playback = playback,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onSeek = onSeek,
                        onCollapse = onCollapse,
                    )
                }
            }
        }
        BackHandler(enabled = visible, onBack = onCollapse)
    }
}

@Composable
private fun PlayerContent(
    song: Song,
    playback: PlaybackUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onCollapse: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCollapse) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.action_collapse_player),
                )
            }
            Text(
                text = stringResource(R.string.now_playing),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(48.dp))
        }

        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val artSize = minOf(maxWidth, maxHeight)
            AlbumArt(
                song = song,
                shape = MaterialTheme.shapes.extraExtraLarge,
                modifier = Modifier.size(artSize),
                iconSize = 96.dp,
                size = ArtworkSize.Large,
            )
        }

        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = song.artist,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))

        var dragPositionMs by remember(song.id) { mutableStateOf<Long?>(null) }
        val durationMs = playback.durationMs.coerceAtLeast(1L)
        val sliderMax = durationMs.toFloat()
        val displayPositionMs = (dragPositionMs ?: playback.positionMs).coerceIn(0L, durationMs)

        Slider(
            value = displayPositionMs.toFloat().coerceIn(0f, sliderMax),
            onValueChange = { dragPositionMs = it.toLong() },
            onValueChangeFinished = {
                dragPositionMs?.let(onSeek)
                dragPositionMs = null
            },
            valueRange = 0f..sliderMax,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(displayPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatDuration(playback.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = stringResource(
                    if (playback.shuffleEnabled) R.string.action_shuffle_on else R.string.action_shuffle_off,
                ),
                active = playback.shuffleEnabled,
                onClick = onToggleShuffle,
            )
            ModeButton(
                icon = if (playback.repeatMode == RepeatMode.Track) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = stringResource(
                    when (playback.repeatMode) {
                        RepeatMode.Off -> R.string.action_repeat_off
                        RepeatMode.List -> R.string.action_repeat_list
                        RepeatMode.Track -> R.string.action_repeat_track
                    },
                ),
                active = playback.repeatMode != RepeatMode.Off,
                onClick = onCycleRepeat,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val smallShapes = IconButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = MaterialTheme.shapes.large,
            )
            val playShapes = IconButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = MaterialTheme.shapes.extraLarge,
            )
            FilledTonalIconButton(
                onClick = onPrevious,
                shapes = smallShapes,
                modifier = Modifier.size(72.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.action_previous),
                    modifier = Modifier.size(36.dp),
                )
            }
            FilledIconButton(
                onClick = onTogglePlay,
                shapes = playShapes,
                modifier = Modifier.size(96.dp),
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (playback.isPlaying) R.string.action_pause else R.string.action_play,
                    ),
                    modifier = Modifier.size(48.dp),
                )
            }
            FilledTonalIconButton(
                onClick = onNext,
                shapes = smallShapes,
                enabled = playback.hasNext,
                modifier = Modifier.size(72.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.action_next),
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ModeButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = MaterialTheme.shapes.large,
        ),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (active) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ),
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
        )
    }
}

private const val COLLAPSE_VELOCITY = 1_100f
private const val COLLAPSE_FRACTION = 0.22f
