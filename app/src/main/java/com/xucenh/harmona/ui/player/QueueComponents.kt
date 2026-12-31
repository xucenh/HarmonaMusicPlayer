package com.xucenh.harmona.ui.player

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xucenh.harmona.R
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.lerpCornerShape
import com.xucenh.harmona.ui.components.rememberAnimatedShape
import com.xucenh.harmona.ui.components.rememberScrollbarDragState
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal val QueueRowHeight = 72.dp
internal val QueueHandleStripWidth = 64.dp
internal val QueueTopGap = 8.dp
private const val QueuePassedRowAlpha = 0.42f
private const val QueuePassedPeekRows = 2
private val QueueDeleteGap = 6.dp
private val QueueDeleteThreshold = 96.dp
private val QueueDeleteSlideOutExtra = 24.dp
private const val QueueDeleteVelocity = 900f

internal const val QUEUE_OPEN_VELOCITY = 700f
internal const val QUEUE_CLOSE_VELOCITY = 800f
internal const val QUEUE_SETTLE_FRACTION = 0.12f

/**
 * Tracks the drawer pull gesture shared by the headers and scrollable content of the queue
 * drawers. [pulled] is true while a drag that started on the header/empty state is in flight.
 */
@Stable
internal class QueuePullState internal constructor(
    private val onPullBy: (Float) -> Unit,
    private val onPullRelease: (Float) -> Unit,
    private val progress: () -> Float,
) {
    var pulled by mutableStateOf(false)
        private set
    var scrolledInGesture by mutableStateOf(false)

    fun pullBy(deltaY: Float) {
        if (deltaY == 0f) return
        pulled = true
        onPullBy(deltaY)
    }

    fun releasePull(velocityY: Float) {
        if (!pulled) return
        pulled = false
        onPullRelease(velocityY)
    }

    fun nestedScrollConnection(
        listState: LazyListState,
        isDragging: () -> Boolean,
    ): NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (
                source == NestedScrollSource.UserInput &&
                !isDragging() &&
                available.y < 0f &&
                progress() < 1f
            ) {
                pullBy(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (isDragging()) return Offset.Zero
            // Only a touch drag can start closing the drawer. Fling momentum is ignored, and
            // once the list itself scrolls in this gesture, reaching the top stops there:
            // closing requires a fresh drag from the top.
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            if (consumed.y != 0f) {
                scrolledInGesture = true
                return Offset.Zero
            }
            if (
                available.y > 0f &&
                !scrolledInGesture &&
                listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset == 0
            ) {
                pullBy(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            scrolledInGesture = false
            if (pulled || progress() < 1f) {
                releasePull(available.y)
                return available
            }
            return Velocity.Zero
        }
    }
}

@Composable
internal fun rememberQueuePullState(
    onPullBy: (Float) -> Unit,
    onPullRelease: (Float) -> Unit,
    progress: () -> Float,
): QueuePullState {
    val currentOnPullBy by rememberUpdatedState(onPullBy)
    val currentOnPullRelease by rememberUpdatedState(onPullRelease)
    val currentProgress by rememberUpdatedState(progress)
    return remember {
        QueuePullState(
            onPullBy = { delta -> currentOnPullBy(delta) },
            onPullRelease = { velocity -> currentOnPullRelease(velocity) },
            progress = { currentProgress() },
        )
    }
}

internal fun Modifier.resetPullScrollInGesture(pull: QueuePullState): Modifier =
    pointerInput(pull) {
        awaitEachGesture {
            awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            pull.scrolledInGesture = false
        }
    }

private data class QueueRowItem<T>(
    val key: Long,
    val item: T,
    val index: Int,
)

/**
 * The shared reorderable queue list used by the library player queue drawer and the room queue
 * tab: passed/current/upcoming row styling, swipe-left delete capsule, 6-dot drag handle with
 * auto-scroll, scrollbar, and pull-to-close.
 */
@Composable
internal fun <T> QueueList(
    items: List<T>,
    currentIndex: Int,
    idOf: (T) -> Any,
    indexOf: (T) -> Int,
    titleOf: (T) -> String,
    artistOf: (T) -> String,
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onPlay: (index: Int) -> Unit,
    artwork: @Composable (item: T, shape: Shape, canLoad: () -> Boolean) -> Unit,
    emptyTitle: String,
    emptyBody: String,
    modifier: Modifier = Modifier,
    pull: QueuePullState? = null,
    positionCurrent: Boolean = true,
) {
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val scrollbarDragState = rememberScrollbarDragState()
    val scope = rememberCoroutineScope()
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }

    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnRemove by rememberUpdatedState(onRemove)
    val currentOnPlay by rememberUpdatedState(onPlay)
    val currentIdOf by rememberUpdatedState(idOf)
    val currentIndexOf by rememberUpdatedState(indexOf)

    var positionedCurrent by remember { mutableStateOf(false) }
    var nextKey by remember { mutableLongStateOf(0L) }
    var rows by remember {
        mutableStateOf(
            items.mapIndexed { index, item ->
                QueueRowItem(
                    key = -(index + 1).toLong(),
                    item = item,
                    index = currentIndexOf(item),
                )
            },
        )
    }
    var draggingKey by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragOriginalOrder by remember { mutableStateOf(emptyList<Int>()) }
    var autoScrollJob by remember { mutableStateOf<Job?>(null) }

    fun syncRows(incoming: List<T>) {
        val availableKeys = HashMap<Any, MutableList<Long>>()
        rows.forEach { row ->
            availableKeys.getOrPut(currentIdOf(row.item)) { mutableListOf() }.add(row.key)
        }
        rows = incoming.map { item ->
            val keys = availableKeys[currentIdOf(item)]
            val key = if (keys != null && keys.isNotEmpty()) {
                keys.removeAt(0)
            } else {
                nextKey++
                nextKey
            }
            QueueRowItem(key = key, item = item, index = currentIndexOf(item))
        }
    }

    LaunchedEffect(items) {
        if (draggingKey == null) syncRows(items)
    }

    LaunchedEffect(rows, currentIndex, positionCurrent) {
        if (positionCurrent && !positionedCurrent) {
            val currentRowIndex = rows.indexOfFirst { it.index == currentIndex }
            if (currentRowIndex >= 0) {
                listState.scrollToItem(
                    (currentRowIndex - QueuePassedPeekRows).coerceAtLeast(0),
                )
                positionedCurrent = true
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress, pull) {
        if (!listState.isScrollInProgress && pull != null && pull.pulled && draggingKey == null) {
            pull.releasePull(0f)
        }
    }

    fun reorderRowsForDrag() {
        val key = draggingKey ?: return
        while (dragOffsetY > rowHeightPx / 2f) {
            val index = rows.indexOfFirst { it.key == key }
            if (index < 0 || index >= rows.lastIndex) {
                dragOffsetY = minOf(dragOffsetY, rowHeightPx / 2f)
                break
            }
            rows = rows.toMutableList().apply { add(index + 1, removeAt(index)) }
            dragOffsetY -= rowHeightPx
        }
        while (dragOffsetY < -rowHeightPx / 2f) {
            val index = rows.indexOfFirst { it.key == key }
            if (index <= 0) {
                dragOffsetY = maxOf(dragOffsetY, -rowHeightPx / 2f)
                break
            }
            rows = rows.toMutableList().apply { add(index - 1, removeAt(index)) }
            dragOffsetY += rowHeightPx
        }
    }

    fun applyDragDelta(deltaY: Float) {
        dragOffsetY += deltaY
        reorderRowsForDrag()
    }

    fun beginDrag(key: Long) {
        val index = rows.indexOfFirst { it.key == key }
        if (index < 0) return
        draggingKey = key
        dragOffsetY = 0f
        dragStartIndex = index
        dragOriginalOrder = rows.map { it.index }
        autoScrollJob?.cancel()
        autoScrollJob = scope.launch {
            while (isActive) {
                withFrameNanos { }
                val activeKey = draggingKey ?: break
                val activeIndex = rows.indexOfFirst { it.key == activeKey }
                if (activeIndex < 0) continue
                val itemInfo = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == activeIndex }
                    ?: continue
                val top = itemInfo.offset + dragOffsetY
                val bottom = top + itemInfo.size
                val viewportTop = listState.layoutInfo.viewportStartOffset
                val viewportBottom = listState.layoutInfo.viewportEndOffset
                val direction = when {
                    top < viewportTop + rowHeightPx -> -1f
                    bottom > viewportBottom - rowHeightPx -> 1f
                    else -> 0f
                }
                if (direction == 0f) continue
                val overflow = if (direction < 0f) {
                    viewportTop + rowHeightPx - top
                } else {
                    bottom - (viewportBottom - rowHeightPx)
                }
                val maxStep = rowHeightPx / 6f
                val scroll = (direction * overflow * 0.2f).coerceIn(-maxStep, maxStep)
                val consumed = listState.scrollBy(scroll)
                if (consumed != 0f) {
                    applyDragDelta(consumed)
                }
            }
        }
    }

    fun endDrag() {
        autoScrollJob?.cancel()
        autoScrollJob = null
        val key = draggingKey ?: return
        val start = dragStartIndex
        val end = rows.indexOfFirst { it.key == key }
        val originalOrder = dragOriginalOrder
        draggingKey = null
        dragOffsetY = 0f
        dragStartIndex = -1
        dragOriginalOrder = emptyList()
        if (start < 0 || end < 0 || start == end) return
        if (start !in originalOrder.indices || end !in originalOrder.indices) return
        val fromIndex = originalOrder[start]
        val toIndex = originalOrder[end]
        if (fromIndex != toIndex) {
            currentOnMove(fromIndex, toIndex)
        }
    }

    val pullModifier = if (pull != null) {
        Modifier
            .nestedScroll(pull.nestedScrollConnection(listState) { draggingKey != null })
            .resetPullScrollInGesture(pull)
    } else {
        Modifier
    }

    Box(modifier = modifier.then(pullModifier)) {
        if (rows.isEmpty()) {
            val emptyDragState = rememberDraggableState { deltaY -> pull?.pullBy(deltaY) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (pull != null) {
                            Modifier.draggable(
                                orientation = Orientation.Vertical,
                                state = emptyDragState,
                                onDragStopped = { velocity -> pull.releasePull(velocity) },
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                QueueEmptyState(
                    title = emptyTitle,
                    body = emptyBody,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            val scrollbarVisible = rememberScrollbarVisible(listState)
            val canLoadArtwork = {
                !listState.isScrollInProgress &&
                    draggingKey == null &&
                    !scrollbarDragState.isDragging
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScrollbar(listState, scrollbarDragState),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        end = if (scrollbarVisible) ScrollbarListEndPadding else 8.dp,
                        top = 4.dp,
                        bottom = 24.dp,
                    ),
                ) {
                    // Positional keys are intentional: keyed LazyColumn items make the
                    // list re-anchor its scroll position to the first visible item's key
                    // when a drag reorders it, which fights the drag on the first row.
                    items(rows) { row ->
                        key(row.key) {
                            QueueRow(
                                title = titleOf(row.item),
                                artist = artistOf(row.item),
                                isCurrent = row.index == currentIndex,
                                isPassed = row.index < currentIndex,
                                isDragging = draggingKey == row.key,
                                dragOffsetY = { dragOffsetY },
                                canLoadArtwork = canLoadArtwork,
                                onPlay = { currentOnPlay(row.index) },
                                onRemove = { currentOnRemove(row.index) },
                                artwork = { shape, canLoad -> artwork(row.item, shape, canLoad) },
                            )
                        }
                    }
                }
                // A single gesture surface over the handle column keeps the active drag
                // alive while the dragged row's list index changes.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxHeight()
                        .width(QueueHandleStripWidth)
                        .pointerInput(listState) {
                            detectDragGestures(
                                orientationLock = Orientation.Vertical,
                                onDragStart = { down, _, _ ->
                                    val y = down.position.y.toInt()
                                    val itemInfo = listState.layoutInfo.visibleItemsInfo
                                        .firstOrNull {
                                            y >= it.offset && y < it.offset + it.size
                                        }
                                    val row = itemInfo?.let { rows.getOrNull(it.index) }
                                    if (row != null) {
                                        beginDrag(row.key)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (draggingKey != null) {
                                        applyDragDelta(dragAmount.y)
                                    }
                                },
                                onDragEnd = { endDrag() },
                                onDragCancel = { endDrag() },
                            )
                        },
                )
            }
        }
    }
}

@Composable
internal fun QueueEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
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
internal fun QueueRow(
    title: String,
    artist: String,
    isCurrent: Boolean,
    isPassed: Boolean,
    isDragging: Boolean,
    dragOffsetY: () -> Float,
    canLoadArtwork: () -> Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    artwork: @Composable (shape: Shape, canLoad: () -> Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec = remember(motionScheme) { motionScheme.defaultSpatialSpec<Float>() }
    val rowAnimation = rememberAnimatedShape(
        fromShape = MaterialTheme.shapes.largeIncreased,
        toShape = CircleShape,
        targetSelected = isCurrent,
    )
    val reorderLabel = stringResource(R.string.queue_reorder_handle)
    val deleteThresholdPx = with(density) { QueueDeleteThreshold.toPx() }
    val slideOutExtraPx = with(density) { QueueDeleteSlideOutExtra.toPx() }
    val deleteGapPx = with(density) { QueueDeleteGap.toPx() }
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }
    var rowWidthPx by remember { mutableFloatStateOf(1f) }
    var deleting by remember { mutableStateOf(false) }
    var swipeJob by remember { mutableStateOf<Job?>(null) }
    val rowProgress = rowAnimation.progress.coerceIn(0f, 1f)
    // The artwork morphs with the row: rounded square -> circle in lockstep with the pill.
    val artworkBaseShape = MaterialTheme.shapes.medium
    val artworkShape = remember(rowProgress, artworkBaseShape) {
        lerpCornerShape(
            fromShape = artworkBaseShape,
            toShape = CircleShape,
            fraction = rowProgress,
        )
    }
    val containerColor = if (isDragging) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        lerp(
            start = MaterialTheme.colorScheme.surface,
            stop = MaterialTheme.colorScheme.secondaryContainer,
            fraction = rowProgress,
        )
    }
    val contentColor = lerp(
        start = MaterialTheme.colorScheme.onSurface,
        stop = MaterialTheme.colorScheme.onSecondaryContainer,
        fraction = rowProgress,
    )
    val secondaryContentColor = lerp(
        start = MaterialTheme.colorScheme.onSurfaceVariant,
        stop = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
        fraction = rowProgress,
    )
    val swipeState = rememberDraggableState { delta ->
        if (!deleting) {
            // Only a leftward push removes a track; rightward drags are ignored.
            val max = rowWidthPx.coerceAtLeast(1f)
            swipeOffsetX = (swipeOffsetX + delta).coerceIn(-max, 0f)
        }
    }

    fun settleSwipe(velocityX: Float) {
        if (deleting) return
        val offset = swipeOffsetX
        if (offset >= 0f) return
        swipeJob?.cancel()
        val flingLeft = velocityX <= -QueueDeleteVelocity
        if (abs(offset) >= deleteThresholdPx || flingLeft) {
            deleting = true
            swipeJob = scope.launch {
                animate(
                    initialValue = offset,
                    targetValue = -(rowWidthPx.coerceAtLeast(1f) + slideOutExtraPx),
                    animationSpec = spatialSpec,
                ) { value, _ ->
                    swipeOffsetX = value
                }
                onRemove()
            }
        } else {
            swipeJob = scope.launch {
                animate(
                    initialValue = offset,
                    targetValue = 0f,
                    animationSpec = spatialSpec,
                ) { value, _ ->
                    swipeOffsetX = value
                }
            }
        }
    }

    val swiping = swipeOffsetX < 0f
    val deleteRevealPx = (-swipeOffsetX - deleteGapPx).coerceAtLeast(0f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(QueueRowHeight)
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                if (isDragging) {
                    translationY = dragOffsetY()
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) },
        ) {
            if (swiping && deleteRevealPx > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(with(density) { deleteRevealPx.toDp() })
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .padding(end = 20.dp)
                            .size(24.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = swipeOffsetX
                        alpha = if (isPassed && !isDragging && !swiping) {
                            QueuePassedRowAlpha
                        } else {
                            1f
                        }
                    }
                    .clip(rowAnimation.shape)
                    .background(containerColor)
                    .clickable(enabled = !deleting, onClick = onPlay)
                    .draggable(
                        orientation = Orientation.Horizontal,
                        state = swipeState,
                        enabled = !deleting,
                        onDragStarted = { swipeJob?.cancel() },
                        onDragStopped = { velocityX -> settleSwipe(velocityX) },
                    )
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                artwork(artworkShape, canLoadArtwork)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (isCurrent) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = stringResource(R.string.now_playing),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(44.dp)
                        .semantics { contentDescription = reorderLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = null,
                        tint = when {
                            isDragging -> MaterialTheme.colorScheme.primary
                            isCurrent -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

/** Blocks pointer input and semantics for inactive layers during drawer transitions. */
internal fun Modifier.gateInput(blocked: Boolean): Modifier =
    if (!blocked) {
        this
    } else {
        this
            .clearAndSetSemantics {}
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
    }
