package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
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
        val contentHeight = if (labelLineHeight != TextUnit.Unspecified) {
            labelLineHeight.toPx() + 12.dp.toPx()
        } else {
            0f
        }
        maxOf(minHeight, contentHeight)
    }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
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

    LaunchedEffect(pillTarget, tabRects.toList()) {
        val rect = tabRects[pillTarget]
        if (rect.width <= 0f) return@LaunchedEffect
        val viewport = scrollState.viewportSize
        if (viewport <= 0) return@LaunchedEffect
        val visibleStart = scrollState.value
        val visibleEnd = visibleStart + viewport
        if (rect.left < visibleStart || rect.right > visibleEnd) {
            scrollState.animateScrollTo(
                value = rect.left.toInt().coerceIn(0, scrollState.maxValue),
                animationSpec = motionScheme.fastSpatialSpec(),
            )
        }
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

                val fraction = pill.value.coerceIn(0f, tabs.lastIndex.toFloat())
                val fromIndex = floor(fraction).toInt().coerceIn(0, tabs.lastIndex)
                val toIndex = (fromIndex + 1).coerceAtMost(tabs.lastIndex)
                val progress = fraction - fromIndex
                val from = tabRects[fromIndex]
                val to = tabRects[toIndex]
                if (from.width > 0f && to.width > 0f) {
                    val fromHeight = minOf(from.height, pillHeightPx)
                    val toHeight = minOf(to.height, pillHeightPx)
                    val height = lerpFloat(fromHeight, toHeight, progress)
                    val fromTop = from.top + (from.height - fromHeight) / 2f
                    val toTop = to.top + (to.height - toHeight) / 2f
                    drawRoundRect(
                        color = pillColor,
                        topLeft = Offset(
                            lerpFloat(from.left, to.left, progress),
                            lerpFloat(fromTop, toTop, progress),
                        ),
                        size = Size(
                            lerpFloat(from.width, to.width, progress),
                            height,
                        ),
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val idleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeContentColor = MaterialTheme.colorScheme.onPrimary
    val contentColor by remember(index, idleContentColor, activeContentColor, pillState) {
        derivedStateOf {
            val coverage = (1f - abs(pillState.value - index)).coerceIn(0f, 1f)
            lerp(idleContentColor, activeContentColor, coverage)
        }
    }
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = modifier,
        buttonSize = ToggleButtonSize.ExtraSmall,
        shapes = PillToggleButtonShapes,
        colors = ToggleButtonDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = contentColor,
            checkedContainerColor = Color.Transparent,
            checkedContentColor = contentColor,
        ),
        icon = {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
            )
        },
    ) {
        Text(tab.label)
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
