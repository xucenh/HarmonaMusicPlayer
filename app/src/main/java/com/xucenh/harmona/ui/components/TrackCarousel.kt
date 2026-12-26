package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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

internal data class ShiftedWindow<T>(
    val previous: List<T>,
    val current: T,
    val next: List<T>,
)

private const val MAX_NEIGHBORS = 3
private const val PENDING_TRACK_TIMEOUT_MS = 1_500L

internal fun <T> shiftWindowForward(
    previous: List<T>,
    current: T,
    next: List<T>,
    limit: Int = MAX_NEIGHBORS,
): ShiftedWindow<T>? {
    val upcoming = next.firstOrNull() ?: return null
    return ShiftedWindow(
        previous = (listOf(current) + previous).take(limit),
        current = upcoming,
        next = next.drop(1).take(limit),
    )
}

internal fun <T> shiftWindowBackward(
    previous: List<T>,
    current: T,
    next: List<T>,
    limit: Int = MAX_NEIGHBORS,
): ShiftedWindow<T>? {
    val earlier = previous.firstOrNull() ?: return null
    return ShiftedWindow(
        previous = previous.drop(1).take(limit),
        current = earlier,
        next = (listOf(current) + next).take(limit),
    )
}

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

private data class CarouselWindow(
    val previous: List<Song>,
    val current: Song,
    val next: List<Song>,
)

private data class CarouselLayout(
    val window: CarouselWindow,
    val baseShift: Float = 0f,
)

private fun carouselWindow(
    song: Song,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
): CarouselWindow = CarouselWindow(
    previous = previousSongs.take(MAX_NEIGHBORS),
    current = song,
    next = nextSongs.take(MAX_NEIGHBORS),
)

private fun CarouselWindow.shiftedNext(): CarouselWindow? =
    shiftWindowForward(previous, current, next)?.let {
        CarouselWindow(previous = it.previous, current = it.current, next = it.next)
    }

private fun CarouselWindow.shiftedPrevious(): CarouselWindow? =
    shiftWindowBackward(previous, current, next)?.let {
        CarouselWindow(previous = it.previous, current = it.current, next = it.next)
    }

/**
 * Three-slot track carousel. The current song sits in the centre with queue neighbours beside it,
 * so horizontal drags move the content with the finger and reveal the next/previous song.
 *
 * Window changes are rebased with an equal base-shift, so a content swap never moves anything on
 * screen. The spring animates only the graphics-layer offset, which keeps drags smooth without
 * recomposing content on every frame. Swipes update the visible queue window optimistically and
 * the drag surface stays enabled while settling, so the user can keep scrolling.
 *
 * During a drag the viewport clips to [clipShape] (rounded container). Once the spring overshoots
 * past the target, the viewport is unclipped for the active slot so its edge is not cut.
 */
@Composable
fun TrackCarousel(
    song: Song,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    pageSpacing: Dp = 12.dp,
    clipShape: Shape = RectangleShape,
    clipViewport: Boolean = true,
    content: @Composable (Song) -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val velocityThreshold = remember(density) { with(density) { 450.dp.toPx() } }
    val scope = rememberCoroutineScope()
    val currentSongState = rememberUpdatedState(song)

    val layoutState = remember {
        mutableStateOf(
            CarouselLayout(carouselWindow(song, previousSongs, nextSongs)),
        )
    }
    var pendingTargetId by remember { mutableStateOf<Long?>(null) }
    val offsetState = remember { mutableFloatStateOf(0f) }
    val bounceState = remember { mutableStateOf(false) }
    val animationJob = remember { mutableStateOf<Job?>(null) }
    val pendingTimeoutJob = remember { mutableStateOf<Job?>(null) }
    val settleSpec: FiniteAnimationSpec<Float> = remember(motionScheme) {
        val baseSpec = motionScheme.defaultSpatialSpec<Float>()
        if (baseSpec is SpringSpec<*>) {
            spring(
                dampingRatio = baseSpec.dampingRatio,
                stiffness = baseSpec.stiffness,
                visibilityThreshold = 0.5f,
            )
        } else {
            baseSpec
        }
    }

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val spacingPx = with(density) { pageSpacing.toPx() }
        val stridePx = widthPx + spacingPx
        val strideState = rememberUpdatedState(stridePx)
        val previousSongsState = rememberUpdatedState(previousSongs)
        val nextSongsState = rememberUpdatedState(nextSongs)

        fun animateOffset(
            target: Float,
            baseShift: Float,
            initialVelocity: Float,
        ) {
            animationJob.value?.cancel()
            val startOffset = offsetState.floatValue
            val startVisual = startOffset + baseShift
            bounceState.value = false
            if (startOffset == target && startVisual == 0f) {
                animationJob.value = null
                return
            }
            animationJob.value = scope.launch {
                var previousVisual = startVisual
                var crossed = false
                val animationState = AnimationState(
                    initialValue = startOffset,
                    initialVelocity = initialVelocity,
                )
                animationState.animateTo(
                    targetValue = target,
                    animationSpec = settleSpec,
                ) {
                    val value = this.value
                    val visual = value + baseShift
                    if (
                        !crossed &&
                        visual != 0f &&
                        previousVisual * visual <= 0f
                    ) {
                        crossed = true
                        bounceState.value = true
                    }
                    previousVisual = visual
                    offsetState.floatValue = value
                }
                offsetState.floatValue = target
                bounceState.value = false
            }
        }

        // Adopt player queue updates when they match our optimistic position, or when the track
        // changed externally (buttons, auto-advance, playing a new queue). While our optimistic
        // target is still in flight, ignore stale props until the player catches up.
        LaunchedEffect(song.id, previousSongs, nextSongs) {
            val localLayout = layoutState.value
            val localWindow = localLayout.window
            if (song.id == localWindow.current.id) {
                pendingTimeoutJob.value?.cancel()
                pendingTimeoutJob.value = null
                pendingTargetId = null
                val updatedWindow = CarouselWindow(
                    previous = previousSongs.take(MAX_NEIGHBORS),
                    current = localWindow.current,
                    next = nextSongs.take(MAX_NEIGHBORS),
                )
                if (updatedWindow != localWindow) {
                    layoutState.value = localLayout.copy(window = updatedWindow)
                }
            } else if (pendingTargetId == null) {
                pendingTimeoutJob.value?.cancel()
                pendingTimeoutJob.value = null
                val newWindow = carouselWindow(song, previousSongs, nextSongs)
                when (song.id) {
                    localWindow.next.firstOrNull()?.id -> {
                        val newShift = localLayout.baseShift + stridePx
                        layoutState.value = CarouselLayout(newWindow, newShift)
                        animateOffset(
                            target = -newShift,
                            baseShift = newShift,
                            initialVelocity = 0f,
                        )
                    }
                    localWindow.previous.firstOrNull()?.id -> {
                        val newShift = localLayout.baseShift - stridePx
                        layoutState.value = CarouselLayout(newWindow, newShift)
                        animateOffset(
                            target = -newShift,
                            baseShift = newShift,
                            initialVelocity = 0f,
                        )
                    }
                    else -> {
                        animationJob.value?.cancel()
                        animationJob.value = null
                        offsetState.floatValue = 0f
                        bounceState.value = false
                        layoutState.value = CarouselLayout(newWindow)
                    }
                }
            }
        }

        val draggableState = rememberDraggableState { delta ->
            val layout = layoutState.value
            val baseShift = layout.baseShift
            val visual = offsetState.floatValue + baseShift
            val minVisual = if (layout.window.next.isNotEmpty()) -stridePx else 0f
            val maxVisual = if (layout.window.previous.isNotEmpty()) stridePx else 0f
            val newVisual = (visual + delta).coerceIn(minVisual, maxVisual)
            offsetState.floatValue = newVisual - baseShift
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        animationJob.value?.cancel()
                        animationJob.value = null
                        bounceState.value = false
                    },
                    onDragStopped = { velocity ->
                        val layout = layoutState.value
                        val baseShift = layout.baseShift
                        val visualOffset = offsetState.floatValue + baseShift
                        val target = carouselTarget(
                            offset = visualOffset,
                            velocity = velocity,
                            widthPx = widthPx,
                            hasPrevious = layout.window.previous.isNotEmpty(),
                            hasNext = layout.window.next.isNotEmpty(),
                            velocityThreshold = velocityThreshold,
                        )
                        val nextWindow = when (target) {
                            CarouselTarget.Previous -> layout.window.shiftedPrevious()
                            CarouselTarget.Next -> layout.window.shiftedNext()
                            CarouselTarget.Rest -> null
                        }
                        if (target != CarouselTarget.Rest && nextWindow != null) {
                            val newShift = baseShift +
                                if (target == CarouselTarget.Next) stridePx else -stridePx
                            layoutState.value = CarouselLayout(nextWindow, newShift)
                            val targetId = nextWindow.current.id
                            pendingTargetId = targetId
                            pendingTimeoutJob.value?.cancel()
                            pendingTimeoutJob.value = scope.launch {
                                delay(PENDING_TRACK_TIMEOUT_MS)
                                if (pendingTargetId == targetId) {
                                    val currentProps = currentSongState.value
                                    if (currentProps.id != targetId) {
                                        pendingTargetId = null
                                        animationJob.value?.cancel()
                                        animationJob.value = null
                                        offsetState.floatValue = 0f
                                        bounceState.value = false
                                        layoutState.value = CarouselLayout(
                                            carouselWindow(
                                                currentProps,
                                                previousSongsState.value,
                                                nextSongsState.value,
                                            ),
                                        )
                                    }
                                }
                            }
                            when (target) {
                                CarouselTarget.Previous -> onPrevious()
                                CarouselTarget.Next -> onNext()
                                CarouselTarget.Rest -> Unit
                            }
                            animateOffset(
                                target = -newShift,
                                baseShift = newShift,
                                initialVelocity = velocity,
                            )
                        } else {
                            animateOffset(
                                target = -baseShift,
                                baseShift = baseShift,
                                initialVelocity = velocity,
                            )
                        }
                    },
                )
                .then(
                    if (clipViewport) {
                        Modifier.graphicsLayer {
                            shape = clipShape
                            val visual = offsetState.floatValue + layoutState.value.baseShift
                            clip = !bounceState.value && visual != 0f
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            CarouselSlots(
                layoutState = layoutState,
                offsetState = offsetState,
                bounceState = bounceState,
                stridePx = stridePx,
                clipShape = clipShape,
                content = content,
            )
        }
    }
}

@Composable
private fun CarouselSlots(
    layoutState: State<CarouselLayout>,
    offsetState: MutableFloatState,
    bounceState: State<Boolean>,
    stridePx: Float,
    clipShape: Shape,
    content: @Composable (Song) -> Unit,
) {
    val layout = layoutState.value
    val window = layout.window
    val baseShift = layout.baseShift
    key("previous") {
        window.previous.firstOrNull()?.let { previous ->
            CarouselSlot(
                song = previous,
                translationX = { offsetState.floatValue + baseShift - stridePx },
                alpha = {
                    if (bounceState.value || offsetState.floatValue + baseShift <= 0f) 0f else 1f
                },
                clipShape = clipShape,
                content = content,
            )
        }
    }
    key("current") {
        CarouselSlot(
            song = window.current,
            translationX = { offsetState.floatValue + baseShift },
            alpha = { 1f },
            clipShape = clipShape,
            content = content,
        )
    }
    key("next") {
        window.next.firstOrNull()?.let { next ->
            CarouselSlot(
                song = next,
                translationX = { offsetState.floatValue + baseShift + stridePx },
                alpha = {
                    if (bounceState.value || offsetState.floatValue + baseShift >= 0f) 0f else 1f
                },
                clipShape = clipShape,
                content = content,
            )
        }
    }
}

@Composable
private fun CarouselSlot(
    song: Song,
    translationX: () -> Float,
    alpha: () -> Float,
    clipShape: Shape,
    content: @Composable (Song) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                this.translationX = translationX()
                this.alpha = alpha()
                shape = clipShape
                clip = clipShape != RectangleShape
            },
    ) {
        key(song.id) {
            content(song)
        }
    }
}
