package com.xucenh.harmona.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.lerp as lerpTextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.DefaultSortFields
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.HeaderCurveRadius
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.animatedBounds
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.components.lerpRect
import kotlin.math.roundToInt

internal val DetailPlayButtonSize = 66.7.dp
internal val DetailPlayIconSize = 32.dp

private class DetailCollapseState {
    var progress by mutableFloatStateOf(0f)
    var rangePx: Float = 1f
}

private fun detailSortSaver(fields: List<SortField>) = listSaver<LibrarySort, Any>(
    save = { listOf(it.field.ordinal, it.ascending) },
    restore = {
        val field = SortField.entries[it[0] as Int]
        if (field in fields) {
            LibrarySort(
                field = field,
                ascending = it[1] as Boolean,
            )
        } else {
            LibrarySort.defaultFor(fields.firstOrNull() ?: SortField.Title)
        }
    },
)

@Composable
internal fun rememberDetailSort(
    fields: List<SortField> = DefaultSortFields,
): MutableState<LibrarySort> =
    rememberSaveable(stateSaver = detailSortSaver(fields)) {
        mutableStateOf(LibrarySort.defaultFor(fields.firstOrNull() ?: SortField.Title))
    }

@Composable
internal fun DetailActionRow(
    onShuffle: () -> Unit,
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
    fields: List<SortField> = DefaultSortFields,
    center: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RowSidePadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShufflePill(onClick = onShuffle)
            if (center != null) {
                center()
            }
        }
        SortMenuButton(
            sort = sort,
            onSortSelected = onSortSelected,
            fields = fields,
        )
    }
}

@Composable
internal fun DetailAddSongsPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.action_add),
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}

@Composable
internal fun DetailSelectionActionSlot(
    selectionActive: Boolean,
    normalContent: @Composable () -> Unit,
    selectedContent: @Composable () -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = selectionActive,
        transitionSpec = {
            fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                fadeOut(motionScheme.defaultEffectsSpec())
        },
        label = "detailHeaderActions",
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) { selecting ->
        if (selecting) {
            selectedContent()
        } else {
            normalContent()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DetailPlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rotationZ: Float = 0f,
) {
    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val pressedCookieShape = MaterialShapes.Cookie12Sided.toShape()
    val playShapes = IconButtonDefaults.shapes(
        shape = cookieShape,
        pressedShape = pressedCookieShape,
    )
    val playColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.tertiary,
        contentColor = MaterialTheme.colorScheme.onTertiary,
    )
    FilledTonalIconButton(
        onClick = onClick,
        shapes = playShapes,
        colors = playColors,
        modifier = modifier
            .size(DetailPlayButtonSize)
            .graphicsLayer { this.rotationZ = rotationZ },
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.action_play),
            modifier = Modifier.size(DetailPlayIconSize),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CollectionDetailScaffold(
    title: String,
    subtitle: String,
    imageSong: Song?,
    onPlay: () -> Unit,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
    activeListState: () -> LazyListState,
    modifier: Modifier = Modifier,
    tabs: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val collapse = remember { DetailCollapseState() }
    val progress = collapse.progress
    val activeListStateState = rememberUpdatedState(activeListState)

    val nestedScrollConnection = remember(collapse, activeListStateState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val currentProgress = collapse.progress
                val range = collapse.rangePx
                if (range <= 0f) return Offset.Zero
                val listState = activeListStateState.value()
                val canCollapse = currentProgress > 0f ||
                    listState.canScrollForward ||
                    listState.canScrollBackward
                if (!canCollapse) return Offset.Zero
                return when {
                    available.y < 0f -> {
                        val delta = minOf(-available.y, (1f - currentProgress) * range)
                        if (delta <= 0f) return Offset.Zero
                        collapse.progress = (currentProgress + delta / range).coerceIn(0f, 1f)
                        Offset(0f, -delta)
                    }

                    available.y > 0f && currentProgress > 0f && !listState.canScrollBackward -> {
                        val delta = minOf(available.y, currentProgress * range)
                        if (delta <= 0f) return Offset.Zero
                        collapse.progress = (currentProgress - delta / range).coerceIn(0f, 1f)
                        Offset(0f, delta)
                    }

                    else -> Offset.Zero
                }
            }
        }
    }

    var rootWidth by remember { mutableIntStateOf(0) }
    var rootHeight by remember { mutableIntStateOf(0) }
    var expandedTitleRect by remember { mutableStateOf(Rect.Zero) }
    var expandedSubtitleRect by remember { mutableStateOf(Rect.Zero) }
    var collapsedTitleRect by remember { mutableStateOf(Rect.Zero) }
    var collapsedSubtitleRect by remember { mutableStateOf(Rect.Zero) }
    var expandedPlayRect by remember { mutableStateOf(Rect.Zero) }
    var collapsedPlayRect by remember { mutableStateOf(Rect.Zero) }

    val expandedTitleStyle = MaterialTheme.typography.headlineSmallEmphasized
    val collapsedTitleStyle = MaterialTheme.typography.titleLargeEmphasized
    val subtitleStyle = MaterialTheme.typography.bodyMedium
    val collapsedSubtitleStyle = MaterialTheme.typography.bodyMedium
    val titleColor = MaterialTheme.colorScheme.onSurface
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    val rootReady = rootWidth > 0 && rootHeight > 0
    val overlayReady = rootReady &&
        expandedTitleRect != Rect.Zero &&
        expandedSubtitleRect != Rect.Zero &&
        collapsedTitleRect != Rect.Zero &&
        collapsedSubtitleRect != Rect.Zero &&
        expandedPlayRect != Rect.Zero &&
        collapsedPlayRect != Rect.Zero
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged {
                if (rootWidth != it.width || rootHeight != it.height) {
                    rootWidth = it.width
                    rootHeight = it.height
                }
            }
            .nestedScroll(nestedScrollConnection),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .headerCurveBackground(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        radius = HeaderCurveRadius,
                        alpha = { progress },
                    ),
            ) {
                DetailHeaderLayout(
                    expandedContent = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = 1f - progress },
                        ) {
                            if (imageSong != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                ) {
                                    AlbumArt(
                                        song = imageSong,
                                        shape = RectangleShape,
                                        modifier = Modifier.fillMaxSize(),
                                        iconSize = 64.dp,
                                        size = ArtworkSize.Large,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .windowInsetsTopHeight(WindowInsets.statusBars)
                                            .background(
                                                Brush.verticalGradient(
                                                    0f to surface.copy(alpha = 0.8f),
                                                    1f to Color.Transparent,
                                                ),
                                            ),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .fillMaxHeight(0.55f)
                                            .background(
                                                Brush.verticalGradient(
                                                    0f to Color.Transparent,
                                                    0.55f to surface.copy(alpha = 0.55f),
                                                    1f to surface,
                                                ),
                                            ),
                                    )
                                    ExpandedTitleRow(
                                        title = title,
                                        subtitle = subtitle,
                                        onPlay = onPlay,
                                        overlayReady = overlayReady,
                                        onTitleBounds = { expandedTitleRect = it },
                                        onSubtitleBounds = { expandedSubtitleRect = it },
                                        onPlayBounds = { expandedPlayRect = it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                    )
                                }
                            } else {
                                ExpandedTitleRow(
                                    title = title,
                                    subtitle = subtitle,
                                    onPlay = onPlay,
                                    overlayReady = overlayReady,
                                    onTitleBounds = { expandedTitleRect = it },
                                    onSubtitleBounds = { expandedSubtitleRect = it },
                                    onPlayBounds = { expandedPlayRect = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 16.dp),
                                )
                            }
                        }
                    },
                    collapsedContent = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(top = 8.dp, bottom = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(Modifier.width(64.dp))
                                CollapsedTitleColumn(
                                    title = title,
                                    subtitle = subtitle,
                                    onTitleBounds = { collapsedTitleRect = it },
                                    onSubtitleBounds = { collapsedSubtitleRect = it },
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(12.dp))
                                Spacer(
                                    modifier = Modifier
                                        .size(DetailPlayButtonSize)
                                        .onGloballyPositioned {
                                            collapsedPlayRect = it.unclippedBoundsInRoot()
                                        },
                                )
                            }
                        }
                    },
                    tabs = tabs,
                    progress = { collapse.progress },
                    onMeasure = { expandedContentHeight, collapsedContentHeight ->
                        collapse.rangePx = (expandedContentHeight - collapsedContentHeight)
                            .coerceAtLeast(1f)
                    },
                )
            }
            Spacer(Modifier.height(RowTopGap))
            actions()
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                content()
            }
        }

        if (overlayReady) {
            PersistentHeaderOverlay(
                title = title,
                subtitle = subtitle,
                expandedTitleRect = expandedTitleRect,
                expandedSubtitleRect = expandedSubtitleRect,
                collapsedTitleRect = collapsedTitleRect,
                collapsedSubtitleRect = collapsedSubtitleRect,
                expandedPlayRect = expandedPlayRect,
                collapsedPlayRect = collapsedPlayRect,
                progress = progress,
                expandedTitleStyle = expandedTitleStyle,
                collapsedTitleStyle = collapsedTitleStyle,
                expandedSubtitleStyle = subtitleStyle,
                collapsedSubtitleStyle = collapsedSubtitleStyle,
                titleColor = titleColor,
                subtitleColor = subtitleColor,
                rootWidth = rootWidth,
                rootHeight = rootHeight,
                onPlay = onPlay,
                modifier = Modifier.fillMaxSize(),
            )
        }

        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedTitleRow(
    title: String,
    subtitle: String,
    onPlay: () -> Unit,
    overlayReady: Boolean,
    onTitleBounds: (Rect) -> Unit,
    onSubtitleBounds: (Rect) -> Unit,
    onPlayBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleColor = if (overlayReady) Color.Transparent else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (overlayReady) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onTitleBounds(it.unclippedBoundsInRoot()) }
                    .then(if (overlayReady) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                MarqueeText(
                    text = title,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = titleColor,
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onSubtitleBounds(it.unclippedBoundsInRoot()) }
                    .then(if (overlayReady) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(DetailPlayButtonSize)
                .onGloballyPositioned { onPlayBounds(it.unclippedBoundsInRoot()) },
        ) {
            if (!overlayReady) {
                DetailPlayButton(onClick = onPlay)
            }
        }
    }
}

@Composable
private fun CollapsedTitleColumn(
    title: String,
    subtitle: String,
    onTitleBounds: (Rect) -> Unit,
    onSubtitleBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.clearAndSetSemantics {}) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { onTitleBounds(it.unclippedBoundsInRoot()) },
        ) {
            MarqueeText(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = Color.Transparent,
            )
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { onSubtitleBounds(it.unclippedBoundsInRoot()) },
        ) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Transparent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PersistentHeaderOverlay(
    title: String,
    subtitle: String,
    expandedTitleRect: Rect,
    expandedSubtitleRect: Rect,
    collapsedTitleRect: Rect,
    collapsedSubtitleRect: Rect,
    expandedPlayRect: Rect,
    collapsedPlayRect: Rect,
    progress: Float,
    expandedTitleStyle: androidx.compose.ui.text.TextStyle,
    collapsedTitleStyle: androidx.compose.ui.text.TextStyle,
    expandedSubtitleStyle: androidx.compose.ui.text.TextStyle,
    collapsedSubtitleStyle: androidx.compose.ui.text.TextStyle,
    titleColor: Color,
    subtitleColor: Color,
    rootWidth: Int,
    rootHeight: Int,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = progress.coerceIn(0f, 1f)
    val titleStyle = lerpTextStyle(expandedTitleStyle, collapsedTitleStyle, fraction)
    val subtitleStyle = lerpTextStyle(expandedSubtitleStyle, collapsedSubtitleStyle, fraction)
    val titleRect = lerpRect(expandedTitleRect, collapsedTitleRect, fraction)
    val subtitleRect = lerpRect(expandedSubtitleRect, collapsedSubtitleRect, fraction)
    val playRect = lerpRect(expandedPlayRect, collapsedPlayRect, fraction)
    val rotationZ = 360f * fraction
    Box(modifier = modifier) {
        Box(
            modifier = Modifier.animatedBounds(rootWidth, rootHeight) { titleRect },
        ) {
            MarqueeText(
                text = title,
                style = titleStyle,
                color = titleColor,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier.animatedBounds(rootWidth, rootHeight) { subtitleRect },
        ) {
            Text(
                text = subtitle,
                style = subtitleStyle,
                color = subtitleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier.animatedBounds(rootWidth, rootHeight) { playRect },
        ) {
            DetailPlayButton(
                onClick = onPlay,
                rotationZ = rotationZ,
            )
        }
    }
}

@Composable
private fun DetailHeaderLayout(
    expandedContent: @Composable () -> Unit,
    collapsedContent: @Composable () -> Unit,
    tabs: (@Composable () -> Unit)?,
    progress: () -> Float,
    onMeasure: (Float, Float) -> Unit,
) {
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
        content = {
            Box(modifier = Modifier.fillMaxWidth()) { expandedContent() }
            Box(modifier = Modifier.fillMaxWidth()) { collapsedContent() }
            if (tabs != null) {
                Box(modifier = Modifier.fillMaxWidth()) { tabs() }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val childConstraints = Constraints(
            minWidth = width,
            maxWidth = width,
            minHeight = 0,
            maxHeight = Constraints.Infinity,
        )
        val expanded = measurables[0].measure(childConstraints)
        val collapsed = measurables[1].measure(childConstraints)
        val tabsPlaceable = measurables.getOrNull(2)?.measure(childConstraints)
        val tabsHeight = tabsPlaceable?.height ?: 0
        onMeasure(expanded.height.toFloat(), collapsed.height.toFloat())
        val p = progress().coerceIn(0f, 1f)
        val contentHeight = (expanded.height + (collapsed.height - expanded.height) * p)
            .roundToInt()
            .coerceAtLeast(collapsed.height)
        val totalHeight = contentHeight + tabsHeight
        layout(width, totalHeight) {
            expanded.placeRelative(0, 0)
            collapsed.placeRelative(0, 0)
            tabsPlaceable?.placeRelative(0, contentHeight)
        }
    }
}

private fun androidx.compose.ui.layout.LayoutCoordinates.unclippedBoundsInRoot(): Rect {
    val position = positionInRoot()
    return Rect(
        left = position.x,
        top = position.y,
        right = position.x + size.width,
        bottom = position.y + size.height,
    )
}
