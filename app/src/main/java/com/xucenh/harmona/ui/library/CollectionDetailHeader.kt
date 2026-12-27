package com.xucenh.harmona.ui.library

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.lerp as lerpTextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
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

private val DetailSortSaver = listSaver<LibrarySort, Any>(
    save = { listOf(it.field.ordinal, it.ascending) },
    restore = {
        LibrarySort(
            field = SortField.entries[it[0] as Int],
            ascending = it[1] as Boolean,
        )
    },
)

@Composable
internal fun rememberDetailSort(): MutableState<LibrarySort> =
    rememberSaveable(stateSaver = DetailSortSaver) { mutableStateOf(LibrarySort()) }

@Composable
internal fun DetailActionRow(
    onShuffle: () -> Unit,
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
    center: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RowSidePadding),
    ) {
        ShufflePill(
            onClick = onShuffle,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        if (center != null) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                center()
            }
        }
        SortMenuButton(
            sort = sort,
            onSortSelected = onSortSelected,
            modifier = Modifier.align(Alignment.CenterEnd),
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
            text = stringResource(R.string.playlist_add_songs),
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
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
    resetCollapseKey: Any? = null,
    content: @Composable () -> Unit,
) {
    val collapse = remember { DetailCollapseState() }
    val motionScheme = MaterialTheme.motionScheme
    val activeListStateState = rememberUpdatedState(activeListState)

    LaunchedEffect(resetCollapseKey) {
        if (collapse.progress > 0f) {
            animate(
                initialValue = collapse.progress,
                targetValue = 0f,
                animationSpec = motionScheme.defaultSpatialSpec(),
            ) { value, _ ->
                collapse.progress = value
            }
        }
    }

    val nestedScrollConnection = remember(collapse, activeListStateState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val progress = collapse.progress
                val range = collapse.rangePx
                if (range <= 0f) return Offset.Zero
                val listState = activeListStateState.value()
                val canCollapse = progress > 0f ||
                    listState.canScrollForward ||
                    listState.canScrollBackward
                if (!canCollapse) return Offset.Zero
                return when {
                    available.y < 0f -> {
                        val delta = minOf(-available.y, (1f - progress) * range)
                        if (delta <= 0f) return Offset.Zero
                        collapse.progress = (progress + delta / range).coerceIn(0f, 1f)
                        Offset(0f, -delta)
                    }

                    available.y > 0f && progress > 0f && !listState.canScrollBackward -> {
                        val delta = minOf(available.y, progress * range)
                        if (delta <= 0f) return Offset.Zero
                        collapse.progress = (progress - delta / range).coerceIn(0f, 1f)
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

    val expandedTitleStyle = MaterialTheme.typography.headlineSmallEmphasized
    val collapsedTitleStyle = MaterialTheme.typography.titleLargeEmphasized
    val subtitleStyle = MaterialTheme.typography.bodyMedium
    val collapsedSubtitleStyle = MaterialTheme.typography.bodyMedium
    val titleColor = MaterialTheme.colorScheme.onSurface
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged {
                rootWidth = it.width
                rootHeight = it.height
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
                        alpha = { collapse.progress },
                    ),
            ) {
                DetailHeaderLayout(
                    expandedContent = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = 1f - collapse.progress },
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
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (imageSong == null) {
                                            Modifier.statusBarsPadding()
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(
                                        start = 20.dp,
                                        end = 20.dp,
                                        top = if (imageSong == null) 64.dp else 14.dp,
                                        bottom = 16.dp,
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = if (collapse.progress <= 0f) 1f else 0f
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { expandedTitleRect = it.boundsInRoot() },
                                    ) {
                                        MarqueeText(
                                            text = title,
                                            style = expandedTitleStyle,
                                            color = titleColor,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { expandedSubtitleRect = it.boundsInRoot() },
                                    ) {
                                        Text(
                                            text = subtitle,
                                            style = subtitleStyle,
                                            color = subtitleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                FilledTonalIconButton(
                                    onClick = onPlay,
                                    shapes = playShapes,
                                    colors = playColors,
                                    modifier = Modifier.size(DetailPlayButtonSize),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.action_play),
                                        modifier = Modifier.size(DetailPlayIconSize),
                                    )
                                }
                            }
                        }
                    },
                    collapsedContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = if (collapse.progress >= 1f) 1f else 0f
                                },
                        ) {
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
                                    Spacer(Modifier.width(48.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned {
                                                    collapsedTitleRect = it.boundsInRoot()
                                                },
                                        ) {
                                            MarqueeText(
                                                text = title,
                                                style = collapsedTitleStyle,
                                                color = titleColor,
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned {
                                                    collapsedSubtitleRect = it.boundsInRoot()
                                                },
                                        ) {
                                            Text(
                                                text = subtitle,
                                                style = collapsedSubtitleStyle,
                                                color = subtitleColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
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

        if (rootWidth > 0 && rootHeight > 0) {
            DetailMorphOverlay(
                title = title,
                subtitle = subtitle,
                expandedTitleRect = expandedTitleRect,
                expandedSubtitleRect = expandedSubtitleRect,
                collapsedTitleRect = collapsedTitleRect,
                collapsedSubtitleRect = collapsedSubtitleRect,
                progress = { collapse.progress },
                expandedTitleStyle = expandedTitleStyle,
                collapsedTitleStyle = collapsedTitleStyle,
                expandedSubtitleStyle = subtitleStyle,
                collapsedSubtitleStyle = collapsedSubtitleStyle,
                titleColor = titleColor,
                subtitleColor = subtitleColor,
                rootWidth = rootWidth,
                rootHeight = rootHeight,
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

@Composable
private fun DetailMorphOverlay(
    title: String,
    subtitle: String,
    expandedTitleRect: Rect,
    expandedSubtitleRect: Rect,
    collapsedTitleRect: Rect,
    collapsedSubtitleRect: Rect,
    progress: () -> Float,
    expandedTitleStyle: androidx.compose.ui.text.TextStyle,
    collapsedTitleStyle: androidx.compose.ui.text.TextStyle,
    expandedSubtitleStyle: androidx.compose.ui.text.TextStyle,
    collapsedSubtitleStyle: androidx.compose.ui.text.TextStyle,
    titleColor: Color,
    subtitleColor: Color,
    rootWidth: Int,
    rootHeight: Int,
    modifier: Modifier = Modifier,
) {
    val fraction = progress().coerceIn(0f, 1f)
    if (fraction <= 0f || fraction >= 1f) return
    if (expandedTitleRect == Rect.Zero || collapsedTitleRect == Rect.Zero) return
    val titleStyle = lerpTextStyle(expandedTitleStyle, collapsedTitleStyle, fraction)
    val subtitleStyle = lerpTextStyle(expandedSubtitleStyle, collapsedSubtitleStyle, fraction)
    Box(
        modifier = modifier.clearAndSetSemantics {},
    ) {
        Box(
            modifier = Modifier.animatedBounds(rootWidth, rootHeight) {
                lerpRect(expandedTitleRect, collapsedTitleRect, fraction)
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
        if (expandedSubtitleRect != Rect.Zero && collapsedSubtitleRect != Rect.Zero) {
            Box(
                modifier = Modifier.animatedBounds(rootWidth, rootHeight) {
                    lerpRect(expandedSubtitleRect, collapsedSubtitleRect, fraction)
                },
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
        }
    }
}
