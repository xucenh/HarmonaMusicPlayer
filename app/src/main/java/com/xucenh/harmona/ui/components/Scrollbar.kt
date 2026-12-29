package com.xucenh.harmona.ui.components

import androidx.compose.foundation.ScrollIndicatorState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// Segmented scrollbar geometry, sized from the right-edge reference crop at 2x density.
internal val ScrollbarListEndPadding = 22.dp
private val ScrollbarWidth = 8.5.dp
private val ScrollbarEndInset = 7.dp
private val ScrollbarVerticalInset = 12.5.dp
private val ScrollbarActiveHeight = 52.dp
private val ScrollbarSegmentGap = 4.5.dp
private val ScrollbarHitSlop = 8.dp

// Keep lazy-list drags to roughly one row per frame so LazyColumn composes only the rows that
// enter the viewport instead of rebuilding a full page in a single frame.
private const val ScrollbarMaxStepRows = 1.25f

internal val LocalScrollbarBottomInset = compositionLocalOf { 0.dp }

@Stable
class ScrollbarDragState internal constructor() {
    var isDragging: Boolean by mutableStateOf(false)
        internal set
}

@Composable
fun rememberScrollbarDragState(): ScrollbarDragState = remember { ScrollbarDragState() }

@Composable
fun rememberScrollbarVisible(state: LazyListState): Boolean =
    state.canScrollForward || state.canScrollBackward

@Composable
fun rememberScrollbarVisible(state: ScrollState): Boolean =
    state.maxValue in 1 until Int.MAX_VALUE

private class ScrollbarMetrics(
    val trackLeft: Float,
    val trackTop: Float,
    val trackWidth: Float,
    val trackHeight: Float,
    val activeTopMin: Float,
    val activeTravel: Float,
    val activeHeight: Float,
    val segmentGap: Float,
    val maxScrollOffset: Int,
) {
    val trackRight: Float = trackLeft + trackWidth
    val trackBottom: Float = trackTop + trackHeight
    val activeTopMax: Float = activeTopMin + activeTravel

    fun contains(position: Offset, hitSlop: Float, layoutDirection: LayoutDirection): Boolean {
        val inHorizontalBounds = if (layoutDirection == LayoutDirection.Ltr) {
            position.x in (trackLeft - hitSlop)..trackRight
        } else {
            position.x in trackLeft..(trackRight + hitSlop)
        }
        return inHorizontalBounds && position.y in trackTop..trackBottom
    }

    fun fractionForScrollOffset(scrollOffset: Int): Float =
        if (maxScrollOffset > 0) {
            (scrollOffset.toFloat() / maxScrollOffset).coerceIn(0f, 1f)
        } else {
            0f
        }

    fun activeTopForFraction(fraction: Float): Float =
        activeTopMin + fraction.coerceIn(0f, 1f) * activeTravel

    fun activeTop(scrollOffset: Int): Float = activeTopForFraction(fractionForScrollOffset(scrollOffset))

    fun fractionForActiveTop(top: Float): Float =
        if (activeTravel > 0f) {
            ((top - activeTopMin) / activeTravel).coerceIn(0f, 1f)
        } else {
            0f
        }
}

private fun scrollbarMetrics(
    state: ScrollIndicatorState,
    width: Float,
    height: Float,
    density: Density,
    layoutDirection: LayoutDirection,
    bottomInset: Float,
): ScrollbarMetrics? {
    val viewportSize = state.viewportSize
    val contentSize = state.contentSize
    if (contentSize <= viewportSize || viewportSize <= 0 || contentSize <= 0) return null

    val barWidth = with(density) { ScrollbarWidth.toPx() }
    val endInset = with(density) { ScrollbarEndInset.toPx() }
    val verticalInset = with(density) { ScrollbarVerticalInset.toPx() }
    val activeHeight = with(density) { ScrollbarActiveHeight.toPx() }
    val gap = with(density) { ScrollbarSegmentGap.toPx() }
    val trackTop = verticalInset
    val trackHeight = height - bottomInset - 2f * verticalInset
    val activeTravel = trackHeight - activeHeight
    if (activeTravel <= 0f) return null

    val trackLeft = if (layoutDirection == LayoutDirection.Ltr) {
        width - endInset - barWidth
    } else {
        endInset
    }
    return ScrollbarMetrics(
        trackLeft = trackLeft,
        trackTop = trackTop,
        trackWidth = barWidth,
        trackHeight = trackHeight,
        activeTopMin = trackTop,
        activeTravel = activeTravel,
        activeHeight = activeHeight,
        segmentGap = gap,
        maxScrollOffset = contentSize - viewportSize,
    )
}

private fun lazyListScrollTarget(
    state: LazyListState,
    fraction: Float,
): Pair<Int, Int>? {
    val indicatorState = state.scrollIndicatorState ?: return null
    val layoutInfo = state.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalItems <= 0 || visibleItems.isEmpty()) return null

    val viewportSize = indicatorState.viewportSize
    val contentSize = indicatorState.contentSize
    if (viewportSize <= 0 || contentSize <= viewportSize) return null
    val maxScrollOffset = contentSize - viewportSize

    var visibleSizeSum = 0L
    for (item in visibleItems) visibleSizeSum += item.size
    val averageItemSize = visibleSizeSum.toFloat() / visibleItems.size +
        layoutInfo.mainAxisItemSpacing
    if (averageItemSize <= 0f) return null

    val targetOffset = (fraction.coerceIn(0f, 1f) * maxScrollOffset).roundToInt()
    val targetIndex = (targetOffset / averageItemSize).toInt()
        .coerceIn(0, totalItems - 1)
    val targetItemOffset = (targetOffset - targetIndex * averageItemSize)
        .roundToInt()
        .coerceAtLeast(0)
    return targetIndex to targetItemOffset
}

private fun averageLazyItemSize(state: LazyListState): Float? {
    val layoutInfo = state.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty()) return null
    var visibleSizeSum = 0L
    for (item in visibleItems) visibleSizeSum += item.size
    val averageItemSize = visibleSizeSum.toFloat() / visibleItems.size +
        layoutInfo.mainAxisItemSpacing
    return averageItemSize.takeIf { it > 0f }
}

private suspend fun scrollLazyListTowardFraction(
    state: LazyListState,
    fraction: Float,
) {
    val indicatorState = state.scrollIndicatorState ?: return
    val viewportSize = indicatorState.viewportSize
    val contentSize = indicatorState.contentSize
    if (viewportSize <= 0 || contentSize <= viewportSize) return

    val maxScrollOffset = contentSize - viewportSize
    val targetOffset = fraction.coerceIn(0f, 1f) * maxScrollOffset
    val delta = targetOffset - indicatorState.scrollOffset
    if (abs(delta) < 0.5f) return

    val averageItemSize = averageLazyItemSize(state) ?: return
    val maxStep = averageItemSize * ScrollbarMaxStepRows
    state.scrollBy(delta.coerceIn(-maxStep, maxStep))
}

@Composable
fun Modifier.verticalScrollbar(
    state: LazyListState,
    dragState: ScrollbarDragState? = null,
): Modifier = verticalScrollbar(
    state = state.scrollIndicatorState,
    dragState = dragState,
    paced = true,
    onJumpToFraction = { fraction ->
        lazyListScrollTarget(state, fraction)?.let { (index, offset) ->
            state.requestScrollToItem(index, offset)
        }
    },
    onStepToFraction = { fraction -> scrollLazyListTowardFraction(state, fraction) },
)

@Composable
fun Modifier.verticalScrollbar(
    state: ScrollState,
    dragState: ScrollbarDragState? = null,
): Modifier {
    val indicatorState = state.scrollIndicatorState
    return verticalScrollbar(
        state = indicatorState,
        dragState = dragState,
        paced = false,
        onJumpToFraction = { fraction ->
            if (indicatorState != null) {
                val maxScrollOffset = indicatorState.contentSize - indicatorState.viewportSize
                if (maxScrollOffset > 0) {
                    val target = (fraction.coerceIn(0f, 1f) * maxScrollOffset)
                        .roundToInt()
                        .coerceIn(0, state.maxValue)
                    state.dispatchRawDelta((target - state.value).toFloat())
                }
            }
        },
    )
}

@Composable
private fun Modifier.verticalScrollbar(
    state: ScrollIndicatorState?,
    dragState: ScrollbarDragState?,
    paced: Boolean,
    onJumpToFraction: (Float) -> Unit,
    onStepToFraction: (suspend (Float) -> Unit)? = null,
): Modifier {
    if (state == null) return this
    val scope = rememberCoroutineScope()
    val dragFraction = remember { mutableStateOf<Float?>(null) }
    val layoutDirection = LocalLayoutDirection.current
    val bottomInset = with(LocalDensity.current) { LocalScrollbarBottomInset.current.toPx() }
    val inactiveColor = MaterialTheme.colorScheme.secondaryContainer
    val activeColor = MaterialTheme.colorScheme.primary
    return this
        .drawWithContent {
            drawContent()
            val metrics = scrollbarMetrics(
                state = state,
                width = size.width,
                height = size.height,
                density = this,
                layoutDirection = layoutDirection,
                bottomInset = bottomInset,
            ) ?: return@drawWithContent
            val activeTop = metrics.activeTopForFraction(
                dragFraction.value ?: metrics.fractionForScrollOffset(state.scrollOffset),
            )
            val cornerRadius = CornerRadius(metrics.trackWidth / 2f)

            val topSegmentHeight = activeTop - metrics.segmentGap - metrics.trackTop
            if (topSegmentHeight > 0f) {
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(metrics.trackLeft, metrics.trackTop),
                    size = Size(metrics.trackWidth, topSegmentHeight),
                    cornerRadius = cornerRadius,
                )
            }

            drawRoundRect(
                color = activeColor,
                topLeft = Offset(metrics.trackLeft, activeTop),
                size = Size(metrics.trackWidth, metrics.activeHeight),
                cornerRadius = cornerRadius,
            )

            val bottomSegmentTop = activeTop + metrics.activeHeight + metrics.segmentGap
            val bottomSegmentHeight = metrics.trackBottom - bottomSegmentTop
            if (bottomSegmentHeight > 0f) {
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(metrics.trackLeft, bottomSegmentTop),
                    size = Size(metrics.trackWidth, bottomSegmentHeight),
                    cornerRadius = cornerRadius,
                )
            }
        }
        .pointerInput(state, layoutDirection, bottomInset, dragState, paced) {
            val density = this
            val hitSlop = with(density) { ScrollbarHitSlop.toPx() }
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val metrics = scrollbarMetrics(
                    state = state,
                    width = size.width.toFloat(),
                    height = size.height.toFloat(),
                    density = density,
                    layoutDirection = layoutDirection,
                    bottomInset = bottomInset,
                ) ?: return@awaitEachGesture
                if (!metrics.contains(down.position, hitSlop, layoutDirection)) {
                    return@awaitEachGesture
                }
                down.consume()
                dragState?.isDragging = true
                var frameJob: Job? = null

                fun updatePacedFraction(fraction: Float) {
                    dragFraction.value = fraction
                    if (frameJob == null && paced) {
                        val step = onStepToFraction ?: return
                        frameJob = scope.launch {
                            while (isActive) {
                                withFrameNanos { }
                                val target = dragFraction.value ?: break
                                step(target)
                            }
                        }
                    }
                }

                try {
                    val activeTop = metrics.activeTop(state.scrollOffset)
                    val dragOffsetInActive = if (
                        down.position.y in activeTop..(activeTop + metrics.activeHeight)
                    ) {
                        (down.position.y - activeTop).coerceIn(0f, metrics.activeHeight)
                    } else {
                        val targetTop = (down.position.y - metrics.activeHeight / 2f)
                            .coerceIn(metrics.activeTopMin, metrics.activeTopMax)
                        val fraction = metrics.fractionForActiveTop(targetTop)
                        if (paced) {
                            updatePacedFraction(fraction)
                        } else {
                            onJumpToFraction(fraction)
                        }
                        (down.position.y - targetTop).coerceIn(0f, metrics.activeHeight)
                    }

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            val targetTop = (change.position.y - dragOffsetInActive)
                                .coerceIn(metrics.activeTopMin, metrics.activeTopMax)
                            val fraction = metrics.fractionForActiveTop(targetTop)
                            if (paced) {
                                updatePacedFraction(fraction)
                            } else {
                                onJumpToFraction(fraction)
                            }
                        }
                    }
                } finally {
                    frameJob?.cancel()
                    if (paced) {
                        dragFraction.value?.let(onJumpToFraction)
                        dragFraction.value = null
                    }
                    dragState?.isDragging = false
                }
            }
        }
}
