package com.xucenh.harmona.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.lerp as lerpTextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.playback.RepeatMode
import com.xucenh.harmona.ui.PlaybackUiState
import com.xucenh.harmona.ui.QueueTrack
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.TrackCarousel
import com.xucenh.harmona.ui.formatDuration
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Hosts both player surfaces and morphs between them.
 *
 * The collapsed mini bar and the expanded player share one background surface. A single [progress]
 * value drives every edge of that surface (mini rect -> full screen), the album art bounds
 * (mini art -> full player art) and the content cross-fades, so all four edges and the artwork land
 * on their targets together in both directions. The album art is a single shared [AlbumArt] while
 * the surface is in motion, so it scales/moves instead of cross-fading between two copies.
 *
 * Horizontal track carousels stay the real [TrackCarousel] instances in the mini bar and in the
 * full player; they are only swapped at the settled endpoints, where they occupy the same bounds
 * as the morphing artwork.
 */
@Composable
fun PlayerOverlay(
    visible: Boolean,
    miniPlayerVisible: Boolean,
    song: Song?,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    queueTracks: List<QueueTrack>,
    currentQueueMediaIndex: Int,
    onMoveQueueTrack: (Int, Int) -> Unit,
    onRemoveQueueTrack: (Int) -> Unit,
    onPlayQueueTrack: (Int) -> Unit,
    isPlaying: Boolean,
    playbackFlow: StateFlow<PlaybackUiState>,
    positionMs: StateFlow<Long>,
    liked: Boolean,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onPreviousTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onSeek: (Long) -> Unit,
    onCollapse: () -> Unit,
    onTitleClick: () -> Unit,
    onArtistClick: () -> Unit,
    libraryVisibleFraction: MutableFloatState,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec = remember(motionScheme) { motionScheme.defaultSpatialSpec<Float>() }
    val scope = rememberCoroutineScope()

    val miniPlayerShown = song != null && (miniPlayerVisible || visible)
    val progress = remember { Animatable(0f) }
    val reveal = remember { Animatable(if (miniPlayerShown) 1f else 0f) }
    val miniRevealed by remember { derivedStateOf { reveal.value > 0f } }
    var rendered by remember { mutableStateOf(false) }
    var settledExpanded by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var miniDragging by remember { mutableStateOf(false) }
    var queueMounted by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    var queueProgress by remember { mutableFloatStateOf(0f) }
    var queueAnimJob by remember { mutableStateOf<Job?>(null) }
    var fullArtRect by remember { mutableStateOf<Rect?>(null) }
    var fullTitleRect by remember { mutableStateOf<Rect?>(null) }
    var fullArtistRect by remember { mutableStateOf<Rect?>(null) }
    var miniCarouselRect by remember { mutableStateOf<Rect?>(null) }
    var miniTitleTop by remember { mutableStateOf<Float?>(null) }
    var miniTitleBottom by remember { mutableStateOf<Float?>(null) }
    var miniArtistTop by remember { mutableStateOf<Float?>(null) }
    var miniArtistBottom by remember { mutableStateOf<Float?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }

    fun morphTargetsReady(): Boolean =
        fullArtRect != null &&
            fullTitleRect != null &&
            fullArtistRect != null &&
            miniCarouselRect != null &&
            miniTitleTop != null &&
            miniTitleBottom != null &&
            miniArtistTop != null &&
            miniArtistBottom != null

    LaunchedEffect(miniPlayerShown) {
        if (miniPlayerShown) {
            reveal.animateTo(1f, spatialSpec)
        } else {
            reveal.animateTo(0f, spatialSpec)
        }
    }

    LaunchedEffect(progress) {
        snapshotFlow { progress.value }.collect { value ->
            libraryVisibleFraction.floatValue = (1f - value).coerceIn(0f, 1f)
        }
    }

    fun stopQueueAnimation() {
        queueAnimJob?.cancel()
        queueAnimJob = null
    }

    fun animateQueueTo(target: Float, onFinished: () -> Unit = {}) {
        stopQueueAnimation()
        queueAnimJob = scope.launch {
            animate(
                initialValue = queueProgress,
                targetValue = target,
                animationSpec = spatialSpec,
            ) { value, _ ->
                queueProgress = value
            }
            onFinished()
        }
    }

    fun openQueue() {
        queueMounted = true
        queueOpen = true
        animateQueueTo(1f)
    }

    fun closeQueue() {
        queueOpen = false
        animateQueueTo(0f) {
            if (queueProgress <= 0f) queueMounted = false
        }
    }

    fun settleQueueOpenDrag(velocityY: Float) {
        val open = velocityY < -QUEUE_OPEN_VELOCITY ||
            (velocityY < QUEUE_CLOSE_VELOCITY && queueProgress >= QUEUE_SETTLE_FRACTION)
        if (open) {
            queueOpen = true
            animateQueueTo(1f)
        } else {
            closeQueue()
        }
    }

    fun settleQueuePullRelease(velocityY: Float) {
        val open = velocityY < -QUEUE_OPEN_VELOCITY ||
            (velocityY <= QUEUE_CLOSE_VELOCITY &&
                queueProgress > 1f - QUEUE_SETTLE_FRACTION)
        if (open) {
            queueOpen = true
            animateQueueTo(1f)
        } else {
            closeQueue()
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            rendered = true
            // The full-content and mini layouts report the artwork and text slot bounds; the
            // morph starts once those targets are known.
            withTimeoutOrNull(1_000) {
                snapshotFlow { morphTargetsReady() }
                    .filter { it }
                    .first()
            }
            progress.animateTo(1f, spatialSpec)
            settledExpanded = true
        } else {
            stopQueueAnimation()
            queueOpen = false
            queueMounted = false
            queueProgress = 0f
            settledExpanded = false
            dragging = false
            miniDragging = false
            if (rendered) {
                progress.animateTo(0f, spatialSpec)
                rendered = false
                fullArtRect = null
                fullTitleRect = null
                fullArtistRect = null
            }
        }
    }

    val queueActive = queueMounted && !dragging
    BackHandler(enabled = visible && !queueMounted, onBack = onCollapse)
    BackHandler(enabled = queueMounted) { closeQueue() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val position = coords.positionInRoot()
                if (rootOrigin != position) rootOrigin = position
            },
    ) {
        val rootWidth = constraints.maxWidth
        val rootHeight = constraints.maxHeight
        val widthPx = rootWidth.toFloat()
        val heightPx = rootHeight.toFloat()

        val miniHorizontalPx = with(density) { MiniPlayerBarMarginHorizontal.toPx() }
        val miniVerticalPx = with(density) { MiniPlayerBarMarginVertical.toPx() }
        val miniBarHeightPx = with(density) { MiniPlayerBarHeight.toPx() }
        val miniArtSizePx = with(density) { MiniPlayerArtSize.toPx() }
        val miniArtInsetPx = with(density) { MiniPlayerArtInset.toPx() }
        val miniTextGapPx = with(density) { MiniPlayerTextArtGap.toPx() }
        val miniShadowPx = with(density) { 6.dp.toPx() }
        val layoutDirection = LocalLayoutDirection.current
        val navLeftPx = WindowInsets.navigationBars.getLeft(density, layoutDirection).toFloat()
        val navRightPx = WindowInsets.navigationBars.getRight(density, layoutDirection).toFloat()
        val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

        val miniLeft = navLeftPx + miniHorizontalPx
        val miniTop = heightPx - navBottomPx - miniVerticalPx - miniBarHeightPx
        val miniRect = Rect(
            left = miniLeft,
            top = miniTop,
            right = widthPx - navRightPx - miniHorizontalPx,
            bottom = miniTop + miniBarHeightPx,
        )
        val miniArtRect = Rect(
            left = miniLeft + miniArtInsetPx,
            top = miniTop + miniArtInsetPx,
            right = miniLeft + miniArtInsetPx + miniArtSizePx,
            bottom = miniTop + miniArtInsetPx + miniArtSizePx,
        )
        val fullRect = Rect(0f, 0f, widthPx, heightPx)
        val miniContainerRadiusPx = with(density) {
            MaterialTheme.shapes.extraLargeIncreased.topStart.toPx(Size(widthPx, heightPx), density)
        }
        val miniArtRadiusPx = with(density) { MiniPlayerArtCorner.toPx() }
        val fullArtRadiusPx = with(density) {
            MaterialTheme.shapes.extraExtraLarge.topStart.toPx(Size(widthPx, heightPx), density)
        }
        val collapseTravel = (heightPx - miniTop).coerceAtLeast(1f)

        val containerRect = {
            morphContainerRect(progress.value, reveal.value, miniRect, fullRect, miniBarHeightPx)
        }
        val miniContentRect = {
            val revealValue = reveal.value.coerceIn(0f, 1f)
            miniRect.translate(0f, (1f - revealValue) * miniBarHeightPx)
        }

        val miniBarColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val fullBackgroundBrush = playerBackgroundBrush()

        val miniInteractive = miniPlayerVisible && ((!visible && !rendered) || miniDragging)
        val fullInteractive = ((visible && (settledExpanded || dragging)) || miniDragging) &&
            !queueActive

        val onMorphDrag: (Float) -> Unit = { delta ->
            scope.launch {
                progress.snapTo((progress.value - delta / collapseTravel).coerceIn(0f, 1f))
            }
        }
        val onQueueDrag: (Float) -> Unit = { deltaY ->
            if (!queueMounted) queueMounted = true
            stopQueueAnimation()
            queueProgress = (queueProgress - deltaY / heightPx).coerceIn(0f, 1f)
        }
        val dragState = rememberDraggableState { delta ->
            if (progress.value >= 1f && (delta < 0f || queueMounted)) {
                onQueueDrag(delta)
            } else {
                onMorphDrag(delta)
            }
        }
        val miniDragState = rememberDraggableState(onMorphDrag)

        val artBoundsModifier = Modifier.onGloballyPositioned { coords: LayoutCoordinates ->
            val bounds = coords.boundsInRoot()
            val local = Rect(
                left = bounds.left - rootOrigin.x,
                top = bounds.top - rootOrigin.y,
                right = bounds.right - rootOrigin.x,
                bottom = bounds.bottom - rootOrigin.y,
            )
            if (fullArtRect != local) fullArtRect = local
        }
        val revealShift = {
            (1f - reveal.value.coerceIn(0f, 1f)) * miniBarHeightPx
        }
        val miniCarouselBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            val shift = revealShift()
            val local = Rect(
                left = bounds.left - rootOrigin.x,
                top = bounds.top - rootOrigin.y - shift,
                right = bounds.right - rootOrigin.x,
                bottom = bounds.bottom - rootOrigin.y - shift,
            )
            if (miniCarouselRect != local) miniCarouselRect = local
        }
        val miniTitleBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            val shift = revealShift()
            val top = bounds.top - rootOrigin.y - shift
            val bottom = bounds.bottom - rootOrigin.y - shift
            if (miniTitleTop != top) miniTitleTop = top
            if (miniTitleBottom != bottom) miniTitleBottom = bottom
        }
        val miniArtistBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            val shift = revealShift()
            val top = bounds.top - rootOrigin.y - shift
            val bottom = bounds.bottom - rootOrigin.y - shift
            if (miniArtistTop != top) miniArtistTop = top
            if (miniArtistBottom != bottom) miniArtistBottom = bottom
        }
        val fullTitleBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            val local = Rect(
                left = bounds.left - rootOrigin.x,
                top = bounds.top - rootOrigin.y,
                right = bounds.right - rootOrigin.x,
                bottom = bounds.bottom - rootOrigin.y,
            )
            if (fullTitleRect != local) fullTitleRect = local
        }
        val fullArtistBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            val local = Rect(
                left = bounds.left - rootOrigin.x,
                top = bounds.top - rootOrigin.y,
                right = bounds.right - rootOrigin.x,
                bottom = bounds.bottom - rootOrigin.y,
            )
            if (fullArtistRect != local) fullArtistRect = local
        }
        val miniTitleRect = miniCarouselRect?.let { carousel ->
            val top = miniTitleTop
            val bottom = miniTitleBottom
            if (top != null && bottom != null) {
                Rect(
                    left = carousel.left + miniArtSizePx + miniTextGapPx,
                    top = top,
                    right = carousel.right,
                    bottom = bottom,
                )
            } else {
                null
            }
        }
        val miniArtistRect = miniCarouselRect?.let { carousel ->
            val top = miniArtistTop
            val bottom = miniArtistBottom
            if (top != null && bottom != null) {
                Rect(
                    left = carousel.left + miniArtSizePx + miniTextGapPx,
                    top = top,
                    right = carousel.right,
                    bottom = bottom,
                )
            } else {
                null
            }
        }

        // 1. Morphing player background: mini bar rect -> full screen, shape 32dp -> square.
        val miniSurfaceVisible = song != null && (miniPlayerVisible || visible || miniRevealed)
        if (miniSurfaceVisible || rendered) {
            Box(
                modifier = Modifier
                    .animatedBounds(rootWidth, rootHeight, containerRect)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        val radius = lerp(miniContainerRadiusPx, 0f, p)
                        shape = RoundedCornerShape(radius)
                        clip = true
                        shadowElevation = lerp(miniShadowPx, 0f, p)
                        alpha = reveal.value.coerceIn(0f, 1f)
                    }
                    .drawBehind {
                        drawRect(brush = fullBackgroundBrush)
                        val p = progress.value.coerceIn(0f, 1f)
                        if (p < 1f) {
                            drawRect(color = miniBarColor, alpha = 1f - p)
                        }
                    },
            )
        }

        // 2. Mini bar content. Fades out early and stays at the bar's screen position.
        val currentSong = song
        val artTarget = fullArtRect
        val titleTarget = fullTitleRect
        val artistTarget = fullArtistRect
        // While the shared art is on screen it owns the album-art slot; the mini bar must not
        // draw its own copy or two album arts show up during the morph.
        val sharedArtVisible =
            rendered && !settledExpanded && currentSong != null && artTarget != null
        val sharedTextVisible = rendered && !settledExpanded && currentSong != null &&
            miniTitleRect != null && miniArtistRect != null &&
            titleTarget != null && artistTarget != null
        if (
            currentSong != null &&
            !settledExpanded &&
            (miniPlayerVisible || visible || miniDragging || miniRevealed)
        ) {
            Box(
                modifier = Modifier
                    .animatedBounds(rootWidth, rootHeight, miniContentRect)
                    .graphicsLayer {
                        val revealValue = reveal.value.coerceIn(0f, 1f)
                        val p = progress.value.coerceIn(0f, 1f)
                        alpha = revealValue * miniContentAlpha(p)
                    }
                    .gateInput(blocked = !miniInteractive),
            ) {
                MiniPlayerBar(
                    song = currentSong,
                    previousSongs = previousSongs,
                    nextSongs = nextSongs,
                    isPlaying = isPlaying,
                    onTogglePlay = onTogglePlay,
                    onExpand = onExpand,
                    onNext = onNext,
                    onPrevious = onPreviousTrack,
                    showArtwork = !sharedArtVisible,
                    showText = !sharedTextVisible,
                    carouselBoundsModifier = miniCarouselBoundsModifier,
                    titleBoundsModifier = miniTitleBoundsModifier,
                    artistBoundsModifier = miniArtistBoundsModifier,
                    modifier = Modifier
                        .fillMaxSize()
                        .draggable(
                            orientation = Orientation.Vertical,
                            enabled = !visible && miniInteractive,
                            state = miniDragState,
                            onDragStarted = {
                                rendered = true
                                miniDragging = true
                            },
                            onDragStopped = { velocity ->
                                scope.launch {
                                    miniDragging = false
                                    val expand = velocity < -MORPH_VELOCITY ||
                                        progress.value > MORPH_FRACTION
                                    if (expand) {
                                        onExpand()
                                    } else {
                                        progress.animateTo(0f, spatialSpec)
                                        rendered = false
                                        fullArtRect = null
                                        fullTitleRect = null
                                        fullArtistRect = null
                                    }
                                }
                            },
                        ),
                )
            }
        }

        // 3. Full player content, clipped to the morphing surface and faded in.
        if (rendered) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .draggable(
                        orientation = Orientation.Vertical,
                        enabled = visible && !queueActive,
                        state = dragState,
                        onDragStarted = {
                            settledExpanded = false
                            dragging = true
                        },
                        onDragStopped = { velocity ->
                            scope.launch {
                                dragging = false
                                if (queueMounted) {
                                    settledExpanded = true
                                    settleQueueOpenDrag(velocity)
                                    return@launch
                                }
                                val collapse = velocity > MORPH_VELOCITY ||
                                    progress.value < 1f - MORPH_FRACTION
                                if (collapse) {
                                    onCollapse()
                                } else {
                                    withTimeoutOrNull(1_000) {
                                        snapshotFlow { morphTargetsReady() }
                                            .filter { it }
                                            .first()
                                    }
                                    progress.animateTo(1f, spatialSpec)
                                    settledExpanded = true
                                }
                            }
                        },
                    )
                    .graphicsLayer {
                        alpha = fullContentAlpha(progress.value.coerceIn(0f, 1f))
                    }
                    .drawWithContent {
                        val p = progress.value.coerceIn(0f, 1f)
                        val rect = morphContainerRect(
                            progress = progress.value,
                            reveal = reveal.value,
                            miniRect = miniRect,
                            fullRect = fullRect,
                            barHeightPx = miniBarHeightPx,
                        )
                        val radius = lerp(miniContainerRadiusPx, 0f, p)
                        val path = Path().apply {
                            addRoundRect(RoundRect(rect, CornerRadius(radius, radius)))
                        }
                        clipPath(path) {
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .gateInput(blocked = !fullInteractive),
                ) {
                    if (currentSong != null) {
                        PlayerContent(
                            song = currentSong,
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
                            onTitleClick = onTitleClick,
                            onArtistClick = onArtistClick,
                            onOpenQueue = { openQueue() },
                            showArtworkCarousel = settledExpanded,
                            artBoundsModifier = artBoundsModifier,
                            showTrackText = !sharedTextVisible,
                            titleBoundsModifier = fullTitleBoundsModifier,
                            artistBoundsModifier = fullArtistBoundsModifier,
                        )
                    }
                }
            }
        }

        // 4. Shared title and artist: move and scale between mini and full positions. Drawn
        // before the shared artwork so the image covers any overlap while they cross paths.
        if (sharedTextVisible && currentSong != null &&
            miniTitleRect != null && miniArtistRect != null &&
            titleTarget != null && artistTarget != null
        ) {
            MorphingTrackText(
                title = currentSong.title,
                artist = currentSong.artist,
                miniTitleRect = miniTitleRect,
                fullTitleRect = titleTarget,
                miniArtistRect = miniArtistRect,
                fullArtistRect = artistTarget,
                revealOffset = {
                    (1f - reveal.value.coerceIn(0f, 1f)) * miniBarHeightPx
                },
                progress = { progress.value },
                rootWidth = rootWidth,
                rootHeight = rootHeight,
            )
        }

        // 5. Shared album art: one image travels/scales between mini and full positions.
        if (sharedArtVisible && currentSong != null && artTarget != null) {
            Box(
                modifier = Modifier
                    .animatedBounds(rootWidth, rootHeight) {
                        val revealValue = reveal.value.coerceIn(0f, 1f)
                        val miniArt = miniArtRect.translate(
                            0f,
                            (1f - revealValue) * miniBarHeightPx,
                        )
                        lerpRect(miniArt, artTarget, progress.value.coerceIn(0f, 1f))
                    }
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        val radius = lerp(miniArtRadiusPx, fullArtRadiusPx, p)
                        shape = RoundedCornerShape(radius)
                        clip = true
                    },
            ) {
                AlbumArt(
                    song = currentSong,
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 96.dp,
                    size = ArtworkSize.Large,
                )
            }
        }

        // 6. Queue drawer: slides up over the player and manages the whole player timeline
        // (passed, current, and upcoming tracks). It stays mounted until the close animation
        // finishes so the player stays gated meanwhile.
        if (queueMounted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = queueProgress.coerceIn(0f, 1f)
                        translationY = (1f - p) * rootHeight
                    }
                    .gateInput(blocked = !queueOpen),
            ) {
                QueueDrawer(
                    tracks = queueTracks,
                    currentMediaIndex = currentQueueMediaIndex,
                    onMove = onMoveQueueTrack,
                    onRemove = onRemoveQueueTrack,
                    onPlay = onPlayQueueTrack,
                    onClose = { closeQueue() },
                    onPullBy = onQueueDrag,
                    onPullRelease = { velocity -> settleQueuePullRelease(velocity) },
                    onQueueProgress = { queueProgress },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
internal fun playerBackgroundBrush(): Brush {
    // Composite the translucent tint over the app surface up front so the player surface is fully
    // opaque: the library underneath must not show through the gradient while it grows.
    val surfaceColor = MaterialTheme.colorScheme.surface
    return Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer
                .copy(alpha = 0.5f)
                .compositeOver(surfaceColor),
            surfaceColor,
        ),
        endY = 1500f,
    )
}

private fun morphContainerRect(
    progress: Float,
    reveal: Float,
    miniRect: Rect,
    fullRect: Rect,
    barHeightPx: Float,
): Rect {
    val p = progress.coerceIn(0f, 1f)
    val revealValue = reveal.coerceIn(0f, 1f)
    val offsetY = (1f - revealValue) * barHeightPx
    val mini = Rect(
        left = miniRect.left,
        top = miniRect.top + offsetY,
        right = miniRect.right,
        bottom = miniRect.bottom + offsetY,
    )
    return lerpRect(mini, fullRect, p)
}

private fun lerpRect(start: Rect, stop: Rect, fraction: Float): Rect = Rect(
    left = start.left + (stop.left - start.left) * fraction,
    top = start.top + (stop.top - start.top) * fraction,
    right = start.right + (stop.right - start.right) * fraction,
    bottom = start.bottom + (stop.bottom - start.bottom) * fraction,
)

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun miniContentAlpha(progress: Float): Float =
    (1f - progress / MINI_FADE_END).coerceIn(0f, 1f)

private fun fullContentAlpha(progress: Float): Float =
    ((progress - FULL_FADE_START) / (1f - FULL_FADE_START)).coerceIn(0f, 1f)

/**
 * Measures the child at the animated [rect] and places it there, while the wrapper itself keeps
 * the root bounds so placements are in root coordinates. Reads the rect only during measure/
 * placement, so per-frame animation does not recompose.
 */
private fun Modifier.animatedBounds(
    rootWidth: Int,
    rootHeight: Int,
    rect: () -> Rect,
): Modifier = layout { measurable, _ ->
    val bounds = rect()
    val width = bounds.width.roundToInt().coerceAtLeast(1)
    val height = bounds.height.roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(rootWidth, rootHeight) {
        placeable.place(bounds.left.roundToInt(), bounds.top.roundToInt())
    }
}

/** Blocks pointer input and semantics for inactive layers during the morph. */
private fun Modifier.gateInput(blocked: Boolean): Modifier =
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
    onTitleClick: () -> Unit,
    onArtistClick: () -> Unit,
    onOpenQueue: () -> Unit,
    showArtworkCarousel: Boolean,
    artBoundsModifier: Modifier,
    showTrackText: Boolean,
    titleBoundsModifier: Modifier,
    artistBoundsModifier: Modifier,
) {
    val playback by playbackFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            PlayerHeader(
                onCollapse = onCollapse,
                onOpenQueue = onOpenQueue,
            )

            PlayerArtwork(
                song = song,
                previousSongs = previousSongs,
                nextSongs = nextSongs,
                onPrevious = onPreviousTrack,
                onNext = onNext,
                showCarousel = showArtworkCarousel,
                boundsModifier = artBoundsModifier,
            )

            PlayerTrackInfo(
                song = song,
                showText = showTrackText,
                onTitleClick = onTitleClick,
                onArtistClick = onArtistClick,
                titleBoundsModifier = titleBoundsModifier,
                artistBoundsModifier = artistBoundsModifier,
            )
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
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PlayerHeader(
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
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
        IconButton(onClick = onOpenQueue) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = stringResource(R.string.action_open_queue),
            )
        }
    }
}

@Composable
private fun ColumnScope.PlayerArtwork(
    song: Song,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    showCarousel: Boolean,
    boundsModifier: Modifier,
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
        Box(
            modifier = Modifier
                .size(artSize)
                .then(boundsModifier),
        ) {
            if (showCarousel) {
                TrackCarousel(
                    song = song,
                    previousSongs = previousSongs,
                    nextSongs = nextSongs,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    modifier = Modifier.fillMaxSize(),
                    pageSpacing = 16.dp,
                    clipShape = MaterialTheme.shapes.extraExtraLarge,
                    clipViewport = false,
                    content = artworkContent,
                )
            }
        }
    }
}

@Composable
private fun PlayerTrackInfo(
    song: Song,
    showText: Boolean,
    onTitleClick: () -> Unit,
    onArtistClick: () -> Unit,
    titleBoundsModifier: Modifier,
    artistBoundsModifier: Modifier,
) {
    val titleInteraction = if (showText) {
        Modifier.clickable(role = Role.Button, onClick = onTitleClick)
    } else {
        Modifier.alpha(0f)
    }
    val artistInteraction = if (showText) {
        Modifier.clickable(role = Role.Button, onClick = onArtistClick)
    } else {
        Modifier.alpha(0f)
    }
    MarqueeText(
        text = song.title,
        style = MaterialTheme.typography.headlineSmallEmphasized,
        modifier = titleBoundsModifier.then(titleInteraction),
    )
    Spacer(Modifier.height(4.dp))
    MarqueeText(
        text = song.artist,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = artistBoundsModifier.then(artistInteraction),
    )
}

@Composable
private fun MorphingTrackText(
    title: String,
    artist: String,
    miniTitleRect: Rect,
    fullTitleRect: Rect,
    miniArtistRect: Rect,
    fullArtistRect: Rect,
    revealOffset: () -> Float,
    progress: () -> Float,
    rootWidth: Int,
    rootHeight: Int,
) {
    val miniTitleStyle = MaterialTheme.typography.titleMediumEmphasized
    val fullTitleStyle = MaterialTheme.typography.headlineSmallEmphasized
    val miniArtistStyle = MaterialTheme.typography.bodyMedium
    val fullArtistStyle = MaterialTheme.typography.titleMedium
    val titleColor = MaterialTheme.colorScheme.onSurface
    val artistColor = MaterialTheme.colorScheme.onSurfaceVariant
    val fraction = progress().coerceIn(0f, 1f)
    val titleStyle = lerpTextStyle(miniTitleStyle, fullTitleStyle, fraction)
    val artistStyle = lerpTextStyle(miniArtistStyle, fullArtistStyle, fraction)
    val rectFor: (Rect, Rect) -> Rect = { mini, full ->
        val p = progress().coerceIn(0f, 1f)
        val shift = revealOffset()
        lerpRect(mini.translate(0f, shift), full, p)
    }
    Box(
        modifier = Modifier.animatedBounds(rootWidth, rootHeight) {
            rectFor(miniTitleRect, fullTitleRect)
        },
    ) {
        Text(
            text = title,
            style = titleStyle,
            color = titleColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxSize(),
        )
    }
    Box(
        modifier = Modifier.animatedBounds(rootWidth, rootHeight) {
            rectFor(miniArtistRect, fullArtistRect)
        },
    ) {
        Text(
            text = artist,
            style = artistStyle,
            color = artistColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxSize(),
        )
    }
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

private const val QUEUE_OPEN_VELOCITY = 700f
private const val QUEUE_CLOSE_VELOCITY = 800f
private const val QUEUE_SETTLE_FRACTION = 0.12f
private const val MORPH_VELOCITY = 1_100f
private const val MORPH_FRACTION = 0.22f
private const val MINI_FADE_END = 0.25f
private const val FULL_FADE_START = 0.35f
