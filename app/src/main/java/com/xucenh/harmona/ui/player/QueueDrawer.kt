package com.xucenh.harmona.ui.player

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.QueueTrack
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarDragState
import com.xucenh.harmona.ui.components.headerCurveContentShape
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val QueueRowHeight = 72.dp
private val QueueHandleStripWidth = 64.dp
private val QueueHeaderCurveRadius = 32.dp
private val QueueTopGap = 8.dp
private const val QueuePassedRowAlpha = 0.42f
private const val QueuePassedPeekRows = 2
private val QueueDeleteGap = 6.dp
private val QueueDeleteThreshold = 96.dp
private val QueueDeleteSlideOutExtra = 24.dp
private const val QueueDeleteVelocity = 900f

private data class QueueRowItem(
    val key: Long,
    val mediaIndex: Int,
    val song: Song,
)

@OptIn(ExperimentalFoundationApi::class)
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
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val scrollbarDragState = rememberScrollbarDragState()
    val scope = rememberCoroutineScope()
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }

    val currentOnPullBy by rememberUpdatedState(onPullBy)
    val currentOnPullRelease by rememberUpdatedState(onPullRelease)
    val currentOnQueueProgress by rememberUpdatedState(onQueueProgress)
    var pulled by remember { mutableStateOf(false) }
    val scrolledInGesture = remember { mutableStateOf(false) }
    var positionedCurrent by remember { mutableStateOf(false) }
    var nextKey by remember { mutableLongStateOf(0L) }
    var rows by remember {
        mutableStateOf(
            tracks.mapIndexed { index, track ->
                QueueRowItem(
                    key = -(index + 1).toLong(),
                    mediaIndex = track.mediaIndex,
                    song = track.song,
                )
            },
        )
    }
    var draggingKey by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragOriginalOrder by remember { mutableStateOf(emptyList<Int>()) }
    var autoScrollJob by remember { mutableStateOf<Job?>(null) }

    fun pullBy(deltaY: Float) {
        if (deltaY == 0f) return
        pulled = true
        currentOnPullBy(deltaY)
    }

    fun releasePull(velocityY: Float) {
        if (!pulled) return
        pulled = false
        currentOnPullRelease(velocityY)
    }

    val pullDownConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    draggingKey == null &&
                    available.y < 0f &&
                    currentOnQueueProgress() < 1f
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
                if (draggingKey != null) return Offset.Zero
                // Only a touch drag can start closing the drawer. Fling momentum is
                // ignored, and once the list itself scrolls in this gesture, reaching
                // the top stops there: closing requires a fresh drag from the top.
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.y != 0f) {
                    scrolledInGesture.value = true
                    return Offset.Zero
                }
                if (
                    available.y > 0f &&
                    !scrolledInGesture.value &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                ) {
                    pullBy(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                scrolledInGesture.value = false
                if (pulled || currentOnQueueProgress() < 1f) {
                    releasePull(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val headerDragState = rememberDraggableState { deltaY ->
        pullBy(deltaY)
    }
    val emptyDragState = rememberDraggableState { deltaY ->
        pullBy(deltaY)
    }

    fun syncRows(incoming: List<QueueTrack>) {
        val availableKeys = HashMap<Long, MutableList<Long>>()
        rows.forEach { row ->
            availableKeys.getOrPut(row.song.id) { mutableListOf() }.add(row.key)
        }
        rows = incoming.map { track ->
            val keys = availableKeys[track.song.id]
            val key = if (keys != null && keys.isNotEmpty()) {
                keys.removeAt(0)
            } else {
                nextKey++
            }
            QueueRowItem(key = key, mediaIndex = track.mediaIndex, song = track.song)
        }
    }

    LaunchedEffect(tracks) {
        if (draggingKey == null) syncRows(tracks)
    }

    LaunchedEffect(rows, currentMediaIndex) {
        if (!positionedCurrent) {
            val currentRowIndex = rows.indexOfFirst { it.mediaIndex == currentMediaIndex }
            if (currentRowIndex >= 0) {
                listState.scrollToItem(
                    (currentRowIndex - QueuePassedPeekRows).coerceAtLeast(0),
                )
                positionedCurrent = true
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress && pulled && draggingKey == null) {
            releasePull(0f)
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
        dragOriginalOrder = rows.map { it.mediaIndex }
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
        val fromMediaIndex = originalOrder[start]
        val toMediaIndex = originalOrder[end]
        if (fromMediaIndex != toMediaIndex) {
            onMove(fromMediaIndex, toMediaIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(pullDownConnection)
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
                    onDragStopped = { velocity -> releasePull(velocity) },
                ),
            )
            Spacer(Modifier.height(QueueTopGap))
            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = emptyDragState,
                            onDragStopped = { velocity -> releasePull(velocity) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    QueueEmptyState(modifier = Modifier.fillMaxWidth())
                }
            } else {
                val scrollbarVisible = rememberScrollbarVisible(listState)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(headerCurveContentShape())
                        .verticalScrollbar(listState, scrollbarDragState)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                                scrolledInGesture.value = false
                            }
                        },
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
                                    row = row,
                                    isCurrent = row.mediaIndex == currentMediaIndex,
                                    isPassed = row.mediaIndex < currentMediaIndex,
                                    isDragging = draggingKey == row.key,
                                    dragOffsetY = { dragOffsetY },
                                    canLoadArtwork = {
                                        !listState.isScrollInProgress &&
                                            draggingKey == null &&
                                            !scrollbarDragState.isDragging
                                    },
                                    onPlay = { onPlay(row.mediaIndex) },
                                    onRemove = { onRemove(row.mediaIndex) },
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
}

@Composable
private fun QueueHeader(
    count: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val headerColor = MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val r = QueueHeaderCurveRadius.toPx()
                val k = r * 0.5523f
                val flatY = size.height
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, flatY + r)
                    cubicTo(
                        size.width,
                        flatY + r - k,
                        size.width - r + k,
                        flatY,
                        size.width - r,
                        flatY,
                    )
                    lineTo(r, flatY)
                    cubicTo(r - k, flatY, 0f, flatY + r - k, 0f, flatY + r)
                    close()
                }
                drawPath(path, headerColor)
            },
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

@Composable
private fun QueueEmptyState(modifier: Modifier = Modifier) {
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
            text = stringResource(R.string.queue_empty_title),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.queue_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun QueueRow(
    row: QueueRowItem,
    isCurrent: Boolean,
    isPassed: Boolean,
    isDragging: Boolean,
    dragOffsetY: () -> Float,
    canLoadArtwork: () -> Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec = remember(motionScheme) { motionScheme.defaultSpatialSpec<Float>() }
    val reorderLabel = stringResource(R.string.queue_reorder_handle)
    val deleteThresholdPx = with(density) { QueueDeleteThreshold.toPx() }
    val slideOutExtraPx = with(density) { QueueDeleteSlideOutExtra.toPx() }
    val deleteGapPx = with(density) { QueueDeleteGap.toPx() }
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }
    var rowWidthPx by remember { mutableFloatStateOf(1f) }
    var deleting by remember { mutableStateOf(false) }
    var swipeJob by remember { mutableStateOf<Job?>(null) }
    val containerColor = when {
        isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
        isCurrent -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryContentColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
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
                    .clip(MaterialTheme.shapes.largeIncreased)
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
                AlbumArt(
                    song = row.song,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(48.dp),
                    iconSize = 22.dp,
                    canLoad = canLoadArtwork,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.song.title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = row.song.artist,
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
