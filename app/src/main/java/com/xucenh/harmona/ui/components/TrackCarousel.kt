package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.data.Song
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class CarouselTarget { Rest, Previous, Next }

internal fun carouselTarget(
    offset: Float,
    velocity: Float,
    widthPx: Float,
    hasPrevious: Boolean,
    hasNext: Boolean,
    velocityThreshold: Float,
): CarouselTarget {
    if (widthPx <= 0f) return CarouselTarget.Rest
    return when (swipeDirection(offset, velocity, widthPx * 0.25f, velocityThreshold)) {
        SwipeDirection.Left -> if (hasNext) CarouselTarget.Next else CarouselTarget.Rest
        SwipeDirection.Right -> if (hasPrevious) CarouselTarget.Previous else CarouselTarget.Rest
        null -> CarouselTarget.Rest
    }
}

private data class CarouselSongs(
    val previous: Song?,
    val current: Song,
    val next: Song?,
)

private const val TRACK_CHANGE_TIMEOUT_MS = 700L

/**
 * Three-slot track carousel. The current song sits in the centre with queue neighbours beside it,
 * so horizontal drags move the content with the finger and reveal the next/previous song.
 *
 * While dragging/settling, the pager viewport clips adjacent slots so they cannot show outside the
 * carousel. Once the motion crosses its target, only the active slot is rendered outside that clip,
 * which lets the expressive spring overshoot past the container without cutting its edge.
 */
@Composable
fun TrackCarousel(
    song: Song,
    previousSong: Song?,
    nextSong: Song?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    pageSpacing: Dp = 12.dp,
    clipShape: Shape = RectangleShape,
    content: @Composable (Song) -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val velocityThreshold = remember(density) { with(density) { 450.dp.toPx() } }
    val scope = rememberCoroutineScope()

    var offset by remember { mutableFloatStateOf(0f) }
    var frozen by remember { mutableStateOf<CarouselSongs?>(null) }
    var settled by remember { mutableStateOf(false) }
    var singleMode by remember { mutableStateOf(true) }
    var singleTargetOffset by remember { mutableFloatStateOf(0f) }
    val animationJob = remember { mutableStateOf<Job?>(null) }

    val active = frozen ?: CarouselSongs(
        previous = previousSong,
        current = song,
        next = nextSong,
    )

    LaunchedEffect(song.id, frozen, settled) {
        val snapshot = frozen ?: return@LaunchedEffect
        if (!settled) return@LaunchedEffect
        if (song.id == snapshot.current.id) {
            delay(TRACK_CHANGE_TIMEOUT_MS)
        }
        if (frozen === snapshot) {
            offset = 0f
            frozen = null
            settled = false
            singleMode = true
            singleTargetOffset = 0f
        }
    }

    LaunchedEffect(song.id) {
        if (frozen == null) {
            animationJob.value?.cancel()
            animationJob.value = null
            offset = 0f
            singleMode = true
            singleTargetOffset = 0f
        }
    }

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val spacingPx = with(density) { pageSpacing.toPx() }
        val stridePx = widthPx + spacingPx
        val activeState = rememberUpdatedState(active)
        val strideState = rememberUpdatedState(stridePx)

        val draggableState = rememberDraggableState { delta ->
            val songs = activeState.value
            val stride = strideState.value
            val minOffset = if (songs.next != null) -stride else 0f
            val maxOffset = if (songs.previous != null) stride else 0f
            offset = (offset + delta).coerceIn(minOffset, maxOffset)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = frozen == null,
                    onDragStarted = {
                        animationJob.value?.cancel()
                        animationJob.value = null
                        singleMode = false
                    },
                    onDragStopped = { velocity ->
                        val songs = activeState.value
                        val stride = strideState.value
                        val target = carouselTarget(
                            offset = offset,
                            velocity = velocity,
                            widthPx = widthPx,
                            hasPrevious = songs.previous != null,
                            hasNext = songs.next != null,
                            velocityThreshold = velocityThreshold,
                        )
                        val targetOffset = when (target) {
                            CarouselTarget.Previous -> stride
                            CarouselTarget.Next -> -stride
                            CarouselTarget.Rest -> 0f
                        }
                        if (target != CarouselTarget.Rest) {
                            frozen = songs
                            settled = false
                        }
                        animationJob.value = scope.launch {
                            var previousValue = offset
                            var reachedTarget = false
                            animate(
                                initialValue = offset,
                                targetValue = targetOffset,
                                animationSpec = motionScheme.defaultSpatialSpec<Float>(),
                            ) { value, _ ->
                                if (
                                    !reachedTarget &&
                                    (previousValue - targetOffset) * (value - targetOffset) <= 0f
                                ) {
                                    reachedTarget = true
                                    singleTargetOffset = targetOffset
                                    singleMode = true
                                }
                                previousValue = value
                                offset = value
                            }
                            if (target != CarouselTarget.Rest) {
                                settled = true
                            }
                        }
                        when (target) {
                            CarouselTarget.Previous -> onPrevious()
                            CarouselTarget.Next -> onNext()
                            CarouselTarget.Rest -> Unit
                        }
                    },
                ),
        ) {
            if (singleMode) {
                val targetSong = when {
                    singleTargetOffset > 0f -> active.previous
                    singleTargetOffset < 0f -> active.next
                    else -> active.current
                } ?: active.current
                CarouselSlot(
                    song = targetSong,
                    translationX = { offset - singleTargetOffset },
                    content = content,
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().clip(clipShape)) {
                    active.previous?.let { previous ->
                        CarouselSlot(
                            song = previous,
                            translationX = { offset - stridePx },
                            content = content,
                        )
                    }
                    CarouselSlot(
                        song = active.current,
                        translationX = { offset },
                        content = content,
                    )
                    active.next?.let { next ->
                        CarouselSlot(
                            song = next,
                            translationX = { offset + stridePx },
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselSlot(
    song: Song,
    translationX: () -> Float,
    content: @Composable (Song) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.translationX = translationX() },
    ) {
        content(song)
    }
}
