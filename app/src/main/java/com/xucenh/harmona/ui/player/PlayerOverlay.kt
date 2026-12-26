package com.xucenh.harmona.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.playback.RepeatMode
import com.xucenh.harmona.ui.PlaybackUiState
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.TrackCarousel
import com.xucenh.harmona.ui.formatDuration
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun PlayerOverlay(
    visible: Boolean,
    song: Song?,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    playbackFlow: StateFlow<PlaybackUiState>,
    positionMs: StateFlow<Long>,
    liked: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onPreviousTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onSeek: (Long) -> Unit,
    onCollapse: () -> Unit,
    libraryVisibleFraction: MutableFloatState,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val scope = rememberCoroutineScope()
        val offset = remember { Animatable(heightPx) }
        var rendered by remember { mutableStateOf(visible) }

        LaunchedEffect(offset, heightPx) {
            snapshotFlow { offset.value }.collect { value ->
                libraryVisibleFraction.floatValue = if (heightPx > 0f) {
                    (value / heightPx).coerceIn(0f, 1f)
                } else {
                    1f
                }
            }
        }
        LaunchedEffect(visible, heightPx) {
            if (visible) {
                rendered = true
                offset.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
            } else if (rendered) {
                offset.animateTo(heightPx, tween(durationMillis = 320, easing = FastOutSlowInEasing))
                rendered = false
            }
        }
        BackHandler(enabled = visible, onBack = onCollapse)
        if (!rendered) return@BoxWithConstraints

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = offset.value
                    clip = false
                }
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
            shape = RectangleShape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                PlayerBackground()
                val current = song
                if (current != null) {
                    PlayerContent(
                        song = current,
                        previousSongs = previousSongs,
                        nextSongs = nextSongs,
                        playbackFlow = playbackFlow,
                        positionMs = positionMs,
                        liked = liked,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onPreviousTrack = onPreviousTrack,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onToggleLike = onToggleLike,
                        onSeek = onSeek,
                        onCollapse = onCollapse,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerContent(
    song: Song,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    playbackFlow: StateFlow<PlaybackUiState>,
    positionMs: StateFlow<Long>,
    liked: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onPreviousTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onSeek: (Long) -> Unit,
    onCollapse: () -> Unit,
) {
    val playback by playbackFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        PlayerHeader(onCollapse = onCollapse)

        PlayerArtwork(
            song = song,
            previousSongs = previousSongs,
            nextSongs = nextSongs,
            onPrevious = onPreviousTrack,
            onNext = onNext,
        )

        PlayerTrackInfo(song = song)
        Spacer(Modifier.height(12.dp))

        PlayerProgress(
            songId = song.id,
            durationMs = playback.durationMs,
            positionMs = positionMs,
            onSeek = onSeek,
        )

        Spacer(Modifier.height(16.dp))
        PlayerControls(
            isPlaying = playback.isPlaying,
            hasNext = playback.hasNext,
            onPrevious = onPrevious,
            onTogglePlay = onTogglePlay,
            onNext = onNext,
        )
        Spacer(Modifier.height(20.dp))
        PlayerModeButtons(
            shuffleEnabled = playback.shuffleEnabled,
            repeatMode = playback.repeatMode,
            liked = liked,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onToggleLike = onToggleLike,
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun PlayerBackground() {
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
    )
}

@Composable
private fun PlayerHeader(onCollapse: () -> Unit) {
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
}

@Composable
private fun ColumnScope.PlayerArtwork(
    song: Song,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val artSize = minOf(maxWidth, maxHeight)
        val artworkContent: @Composable (Song) -> Unit = remember {
            { targetSong ->
                AlbumArt(
                    song = targetSong,
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 96.dp,
                    size = ArtworkSize.Large,
                )
            }
        }
        TrackCarousel(
            song = song,
            previousSongs = previousSongs,
            nextSongs = nextSongs,
            onPrevious = onPrevious,
            onNext = onNext,
            modifier = Modifier.size(artSize),
            pageSpacing = 16.dp,
            clipShape = MaterialTheme.shapes.extraExtraLarge,
            clipViewport = false,
            content = artworkContent,
        )
    }
}

@Composable
private fun PlayerTrackInfo(song: Song) {
    MarqueeText(
        text = song.title,
        style = MaterialTheme.typography.headlineSmallEmphasized,
    )
    Spacer(Modifier.height(4.dp))
    MarqueeText(
        text = song.artist,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ColumnScope.PlayerControls(
    isPlaying: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .align(Alignment.CenterHorizontally),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val buttonShapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = MaterialTheme.shapes.large,
        )
        val tonalColors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        )
        val playColors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
        )
        val buttonModifier = Modifier.weight(1f).aspectRatio(99f / 78f)
        FilledTonalIconButton(
            onClick = onPrevious,
            shapes = buttonShapes,
            colors = tonalColors,
            modifier = buttonModifier,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.action_previous),
                modifier = Modifier.size(28.dp),
            )
        }
        FilledTonalIconButton(
            onClick = onTogglePlay,
            shapes = buttonShapes,
            colors = playColors,
            modifier = buttonModifier,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) R.string.action_pause else R.string.action_play,
                ),
                modifier = Modifier.size(32.dp),
            )
        }
        FilledTonalIconButton(
            onClick = onNext,
            shapes = buttonShapes,
            colors = tonalColors,
            enabled = hasNext,
            modifier = buttonModifier,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.action_next),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun ColumnScope.PlayerModeButtons(
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    liked: Boolean,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.82f)
            .height(64.dp)
            .align(Alignment.CenterHorizontally),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = stringResource(
                    if (shuffleEnabled) R.string.action_shuffle_on else R.string.action_shuffle_off,
                ),
                active = shuffleEnabled,
                onClick = onToggleShuffle,
                shape = RoundedCornerShape(
                    topStart = 28.dp,
                    bottomStart = 28.dp,
                    topEnd = 4.dp,
                    bottomEnd = 4.dp,
                ),
                modifier = Modifier.weight(1f),
            )
            SegmentButton(
                icon = if (repeatMode == RepeatMode.Track) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = stringResource(
                    when (repeatMode) {
                        RepeatMode.Off -> R.string.action_repeat_off
                        RepeatMode.List -> R.string.action_repeat_list
                        RepeatMode.Track -> R.string.action_repeat_track
                    },
                ),
                active = repeatMode != RepeatMode.Off,
                onClick = onCycleRepeat,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.weight(1f),
            )
            SegmentButton(
                icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (liked) R.string.action_unlike else R.string.action_like,
                ),
                active = liked,
                onClick = onToggleLike,
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    bottomStart = 4.dp,
                    topEnd = 28.dp,
                    bottomEnd = 28.dp,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PlayerProgress(
    songId: Long,
    durationMs: Long,
    positionMs: StateFlow<Long>,
    onSeek: (Long) -> Unit,
) {
    val currentPositionMs by positionMs.collectAsStateWithLifecycle()
    var dragPositionMs by remember(songId) { mutableStateOf<Long?>(null) }
    val maxDurationMs = durationMs.coerceAtLeast(1L)
    val sliderMax = maxDurationMs.toFloat()
    val displayPositionMs = (dragPositionMs ?: currentPositionMs).coerceIn(0L, maxDurationMs)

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
            text = formatDuration(durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SegmentButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

private const val COLLAPSE_VELOCITY = 1_100f
private const val COLLAPSE_FRACTION = 0.22f
