package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

data class PillTab(
    val icon: ImageVector,
    val label: String,
)

private val PillToggleButtonShapes = ToggleButtonShapes(
    shape = CircleShape,
    pressedShape = CircleShape,
    checkedShape = CircleShape,
)

internal fun pillTabScrollTarget(
    tabLeft: Float,
    tabRight: Float,
    viewportSize: Int,
    scrollValue: Int,
    maxScroll: Int,
    centerActiveTab: Boolean,
    contentWidth: Float = 0f,
    isRtl: Boolean = false,
): Int {
    if (tabRight <= tabLeft || viewportSize <= 0) return scrollValue
    if (isRtl && contentWidth <= 0f) return scrollValue
    val effectiveLeft = if (isRtl) contentWidth - tabRight else tabLeft
    val effectiveRight = if (isRtl) contentWidth - tabLeft else tabRight
    val safeMaxScroll = maxScroll.coerceAtLeast(0)
    if (!centerActiveTab) {
        val visibleStart = scrollValue
        val visibleEnd = visibleStart + viewportSize
        return if (effectiveLeft < visibleStart || effectiveRight > visibleEnd) {
            effectiveLeft.toInt().coerceIn(0, safeMaxScroll)
        } else {
            scrollValue
        }
    }
    val centered = ((effectiveLeft + effectiveRight) / 2f - viewportSize / 2f).roundToInt()
    return centered.coerceIn(0, safeMaxScroll)
}

/**
 * Horizontal row of icon+label pill tabs backed by a [PagerState]. The selected pill background
 * slides between tabs like a train on rails instead of jumping instantly, and the row scrolls to
 * keep the active tab visible.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PillTabRow(
    tabs: List<PillTab>,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    centerActiveTab: Boolean = false,
) {
    if (tabs.isEmpty()) return

    val colorScheme = MaterialTheme.colorScheme
    val pillColor = colorScheme.primary
    val railColor = colorScheme.surfaceContainer
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val labelLineHeight = MaterialTheme.typography.labelLarge.lineHeight
    val pillHeightPx = with(density) {
        val minHeight = ToggleButtonSize.ExtraSmall.height.toPx()
        val iconHeight = ButtonDefaults.ExtraSmallIconSize.toPx()
        val lineHeight = if (labelLineHeight != TextUnit.Unspecified) {
            labelLineHeight.toPx()
        } else {
            0f
        }
        maxOf(minHeight, maxOf(iconHeight, lineHeight) + 12.dp.toPx())
    }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val layoutDirection = LocalLayoutDirection.current
    val tabRects = remember(tabs.size) {
        mutableStateListOf<Rect>().apply {
            repeat(tabs.size) { add(Rect.Zero) }
        }
    }
    val currentPage = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
    val pill = remember(tabs.size) { Animatable(currentPage.toFloat()) }
    val pillState = pill.asState()
    var tapTarget by remember { mutableStateOf<Int?>(null) }
    var tapToken by remember { mutableIntStateOf(0) }
    var tapJob by remember { mutableStateOf<Job?>(null) }
    val pillTarget = (tapTarget ?: currentPage).coerceIn(0, tabs.lastIndex)
    val isTapScrolling = tapTarget != null
    val isDraggingPager by pagerState.interactionSource.collectIsDraggedAsState()

    // A tab tap animates the pill with a spring. Gesture scrolling is driven by the pager
    // fraction instead so the pill stays attached to the list scroll (10% drag -> 10% travel).
    LaunchedEffect(isTapScrolling) {
        if (!isTapScrolling) {
            snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
                .collect { fraction ->
                    if (tapTarget == null) {
                        pill.snapTo(fraction.coerceIn(0f, tabs.lastIndex.toFloat()))
                    }
                }
        }
    }

    // Grabbing the pager cancels any tap animation and hands the pill back to the scroll.
    LaunchedEffect(isDraggingPager) {
        if (isDraggingPager) {
            tapToken += 1
            tapJob?.cancel()
            tapJob = null
            tapTarget = null
        }
    }

    suspend fun scrollToTab(index: Int) {
        val rect = tabRects[index]
        val viewport = scrollState.viewportSize
        if (rect.width <= 0f || viewport <= 0) return
        val target = pillTabScrollTarget(
            tabLeft = rect.left,
            tabRight = rect.right,
            viewportSize = viewport,
            scrollValue = scrollState.value,
            maxScroll = scrollState.maxValue,
            centerActiveTab = centerActiveTab,
            contentWidth = (scrollState.maxValue + viewport).toFloat(),
            isRtl = layoutDirection == LayoutDirection.Rtl,
        )
        if (target != scrollState.value) {
            scrollState.animateScrollTo(
                value = target,
                animationSpec = motionScheme.fastSpatialSpec(),
            )
        }
    }

    LaunchedEffect(pillTarget, tabRects.toList(), centerActiveTab, layoutDirection) {
        if (tapTarget == null) scrollToTab(pillTarget)
    }

    val onTabClick: (Int) -> Unit = { index ->
        if (index != pagerState.currentPage || pagerState.isScrollInProgress) {
            val token = tapToken + 1
            tapToken = token
            tapJob?.cancel()
            tapTarget = index
            tapJob = scope.launch {
                try {
                    coroutineScope {
                        launch {
                            pill.animateTo(
                                targetValue = index.toFloat(),
                                animationSpec = motionScheme.fastSpatialSpec(),
                            )
                        }
                        launch {
                            pagerState.animateScrollToPage(index)
                        }
                        launch {
                            scrollToTab(index)
                        }
                    }
                } finally {
                    if (token == tapToken) {
                        tapTarget = null
                    }
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .drawBehind {
                tabRects.forEach { rect ->
                    val width = rect.width
                    if (width > 0f && rect.height > 0f) {
                        val height = minOf(rect.height, pillHeightPx)
                        drawRoundRect(
                            color = railColor,
                            topLeft = Offset(rect.left, rect.top + (rect.height - height) / 2f),
                            size = Size(width, height),
                            cornerRadius = CornerRadius(height / 2f),
                        )
                    }
                }

                withPillBounds(
                    fraction = pill.value.coerceIn(0f, tabs.lastIndex.toFloat()),
                    lastIndex = tabs.lastIndex,
                    tabRects = tabRects,
                    pillHeightPx = pillHeightPx,
                ) { left, top, width, height ->
                    drawRoundRect(
                        color = pillColor,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(height / 2f),
                    )
                }
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, tab ->
            PillTabButton(
                tab = tab,
                index = index,
                selected = index == currentPage,
                pillState = pillState,
                tabRects = tabRects,
                pillHeightPx = pillHeightPx,
                onClick = { onTabClick(index) },
                modifier = Modifier.onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInParent()
                    val rect = Rect(
                        left = position.x,
                        top = position.y,
                        right = position.x + coordinates.size.width,
                        bottom = position.y + coordinates.size.height,
                    )
                    if (tabRects[index] != rect) {
                        tabRects[index] = rect
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PillTabButton(
    tab: PillTab,
    index: Int,
    selected: Boolean,
    pillState: State<Float>,
    tabRects: List<Rect>,
    pillHeightPx: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val idleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeContentColor = MaterialTheme.colorScheme.onPrimary
    val pillClip = remember { Path() }
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = modifier,
        buttonSize = ToggleButtonSize.ExtraSmall,
        shapes = PillToggleButtonShapes,
        colors = ToggleButtonDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = idleContentColor,
            checkedContainerColor = Color.Transparent,
            checkedContentColor = activeContentColor,
        ),
    ) {
        PillTabLabel(
            tab = tab,
            index = index,
            pillState = pillState,
            tabRects = tabRects,
            pillHeightPx = pillHeightPx,
            pillClip = pillClip,
            idleContentColor = idleContentColor,
            activeContentColor = activeContentColor,
        )
    }
}

@Composable
private fun PillTabLabel(
    tab: PillTab,
    index: Int,
    pillState: State<Float>,
    tabRects: List<Rect>,
    pillHeightPx: Float,
    pillClip: Path,
    idleContentColor: Color,
    activeContentColor: Color,
) {
    val density = LocalDensity.current
    val horizontalPaddingPx = with(density) { 12.dp.toPx() }
    val verticalPaddingPx = with(density) { 6.dp.toPx() }
    Box {
        PillTabLabelContent(
            tab = tab,
            color = idleContentColor,
        )
        PillTabLabelContent(
            tab = tab,
            color = activeContentColor,
            modifier = Modifier.drawWithContent {
                val tabRect = tabRects[index]
                if (tabRect.width <= 0f) return@drawWithContent
                withPillBounds(
                    fraction = pillState.value.coerceIn(0f, tabRects.lastIndex.toFloat()),
                    lastIndex = tabRects.lastIndex,
                    tabRects = tabRects,
                    pillHeightPx = pillHeightPx,
                ) { left, top, width, height ->
                    val originX = tabRect.left + horizontalPaddingPx
                    val originY = tabRect.top + (tabRect.height - pillHeightPx) / 2f + verticalPaddingPx
                    val localLeft = left - originX
                    val localTop = top - originY
                    val localRight = localLeft + width
                    val localBottom = localTop + height
                    if (localRight > 0f && localLeft < size.width && localBottom > 0f && localTop < size.height) {
                        pillClip.reset()
                        pillClip.addRoundRect(
                            RoundRect(
                                left = localLeft,
                                top = localTop,
                                right = localRight,
                                bottom = localBottom,
                                radiusX = height / 2f,
                                radiusY = height / 2f,
                            ),
                        )
                        clipPath(pillClip) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun PillTabLabelContent(
    tab: PillTab,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(ButtonDefaults.ExtraSmallIconSize),
        )
        Spacer(Modifier.width(ButtonDefaults.ExtraSmallIconSpacing))
        Text(
            text = tab.label,
            color = color,
        )
    }
}

private inline fun withPillBounds(
    fraction: Float,
    lastIndex: Int,
    tabRects: List<Rect>,
    pillHeightPx: Float,
    block: (left: Float, top: Float, width: Float, height: Float) -> Unit,
) {
    val fromIndex = floor(fraction).toInt().coerceIn(0, lastIndex)
    val toIndex = (fromIndex + 1).coerceAtMost(lastIndex)
    val progress = fraction - fromIndex
    val from = tabRects[fromIndex]
    val to = tabRects[toIndex]
    if (from.width <= 0f || to.width <= 0f) return
    val fromHeight = minOf(from.height, pillHeightPx)
    val toHeight = minOf(to.height, pillHeightPx)
    val height = lerpFloat(fromHeight, toHeight, progress)
    val fromTop = from.top + (from.height - fromHeight) / 2f
    val toTop = to.top + (to.height - toHeight) / 2f
    block(
        lerpFloat(from.left, to.left, progress),
        lerpFloat(fromTop, toTop, progress),
        lerpFloat(from.width, to.width, progress),
        height,
    )
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
