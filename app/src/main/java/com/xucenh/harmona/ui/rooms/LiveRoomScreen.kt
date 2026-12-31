package com.xucenh.harmona.ui.rooms

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.xucenh.harmona.R
import com.xucenh.harmona.rooms.ApiError
import com.xucenh.harmona.rooms.LiveRoomTarget
import com.xucenh.harmona.rooms.RemoteSearchResult
import com.xucenh.harmona.rooms.RemoteTrackResult
import com.xucenh.harmona.rooms.RoomConnectionState
import com.xucenh.harmona.rooms.RoomErrorKind
import com.xucenh.harmona.rooms.RoomEvent
import com.xucenh.harmona.rooms.RoomFailure
import com.xucenh.harmona.rooms.RoomMember
import com.xucenh.harmona.rooms.RoomPlayback
import com.xucenh.harmona.rooms.RoomPlaybackUiState
import com.xucenh.harmona.rooms.RoomStateSnapshot
import com.xucenh.harmona.rooms.RoomSummary
import com.xucenh.harmona.rooms.RoomTrack
import com.xucenh.harmona.rooms.orderRoomMembers
import com.xucenh.harmona.rooms.targetPositionMs
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.animatedBounds
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.components.headerCurveContentShape
import com.xucenh.harmona.ui.components.lerpRect
import com.xucenh.harmona.ui.formatDuration
import com.xucenh.harmona.ui.player.QueueEmptyState
import com.xucenh.harmona.ui.player.QueueList
import com.xucenh.harmona.ui.player.QueuePullState
import com.xucenh.harmona.ui.player.QueueTopGap
import com.xucenh.harmona.ui.player.QUEUE_CLOSE_VELOCITY
import com.xucenh.harmona.ui.player.QUEUE_OPEN_VELOCITY
import com.xucenh.harmona.ui.player.QUEUE_SETTLE_FRACTION
import com.xucenh.harmona.ui.player.gateInput
import com.xucenh.harmona.ui.player.morphProgressAfterDrag
import com.xucenh.harmona.ui.player.playerMorphTravel
import com.xucenh.harmona.ui.player.rememberQueuePullState
import com.xucenh.harmona.ui.player.resetPullScrollInGesture
import com.xucenh.harmona.ui.theme.HarmonaTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private enum class LiveRoomDialog {
    Rename,
    Password,
    Delete,
}

private enum class LiveRoomStage {
    Loading,
    Loaded,
    Error,
}

private enum class RoomDrawerTab(val labelRes: Int) {
    Queue(R.string.rooms_queue_section),
    Listeners(R.string.rooms_members_section),
}

private data class RoomQueueItem(
    val index: Int,
    val track: RoomTrack,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LiveRoomScreen(
    target: LiveRoomTarget,
    roomPlayback: RoomPlaybackUiState,
    selfUserId: Long?,
    onBack: () -> Unit,
    onLeave: () -> Unit,
    onReconnect: () -> Unit,
    onSendEvent: (RoomEvent) -> Unit,
    onUnlock: (password: String, onResult: (ApiError?) -> Unit) -> Unit,
    onRenameRoom: (name: String, onResult: (RoomSummary?, ApiError?) -> Unit) -> Unit,
    onSetRoomPassword: (password: String, onResult: (RoomSummary?, ApiError?) -> Unit) -> Unit,
    onDeleteRoom: (onResult: (ApiError?) -> Unit) -> Unit,
    onSearchRemote: (query: String, onResult: (List<RemoteSearchResult>?, ApiError?) -> Unit) -> Unit,
    onImportRemote: (videoId: String, onResult: (RemoteTrackResult?, ApiError?) -> Unit) -> Unit,
    onShareRoom: (roomId: String, roomName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val attached = roomPlayback.activeRoomId == target.summary.id
    val snapshot = if (attached) roomPlayback.snapshot else null
    val connection = if (attached) roomPlayback.connection else RoomConnectionState.Connecting
    val failure = if (attached) roomPlayback.failure else null
    val skewMs = if (attached) roomPlayback.skewMs else null
    val selfId = snapshot?.self ?: selfUserId?.toString()
    val ownerId = snapshot?.owner ?: target.summary.ownerId.toString()

    var searchSheetOpen by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<LiveRoomDialog?>(null) }
    var dialogBusy by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<ApiError?>(null) }
    var unlockOpen by rememberSaveable { mutableStateOf(false) }
    var unlockBusy by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf<ApiError?>(null) }

    LiveRoomContent(
        roomName = target.summary.name,
        roomId = target.summary.id,
        isOwner = target.isOwner,
        snapshot = snapshot,
        skewMs = skewMs,
        connection = connection,
        reconnectAttempt = roomPlayback.reconnectAttempt,
        failure = failure,
        selfId = selfId,
        ownerId = ownerId,
        onBack = onBack,
        onShareRoom = { onShareRoom(target.summary.id, target.summary.name) },
        onLeave = onLeave,
        onSendEvent = onSendEvent,
        onOpenSearch = { searchSheetOpen = true },
        onOpenRename = {
            dialogError = null
            dialogBusy = false
            dialog = LiveRoomDialog.Rename
        },
        onOpenPassword = {
            dialogError = null
            dialogBusy = false
            dialog = LiveRoomDialog.Password
        },
        onOpenDelete = {
            dialogError = null
            dialogBusy = false
            dialog = LiveRoomDialog.Delete
        },
        onRequestUnlock = {
            unlockError = null
            unlockBusy = false
            unlockOpen = true
        },
        modifier = modifier,
    )

    if (searchSheetOpen) {
        YouTubeSearchSheet(
            onDismiss = { searchSheetOpen = false },
            onSearchRemote = onSearchRemote,
            onImportRemote = onImportRemote,
            onAddTrack = { trackId -> onSendEvent(RoomEvent.QueueAdd(trackId)) },
        )
    }

    when (dialog) {
        LiveRoomDialog.Rename -> RenameRoomDialog(
            initialName = target.summary.name,
            busy = dialogBusy,
            error = dialogError,
            onDismiss = { if (!dialogBusy) dialog = null },
            onRename = { name ->
                dialogBusy = true
                dialogError = null
                onRenameRoom(name) { _, error ->
                    dialogBusy = false
                    if (error == null) {
                        dialog = null
                    } else {
                        dialogError = error
                    }
                }
            },
        )
        LiveRoomDialog.Password -> RoomPasswordDialog(
            roomName = target.summary.name,
            busy = dialogBusy,
            error = dialogError,
            onDismiss = { if (!dialogBusy) dialog = null },
            onSave = { password ->
                dialogBusy = true
                dialogError = null
                onSetRoomPassword(password) { _, error ->
                    dialogBusy = false
                    if (error == null) {
                        dialog = null
                    } else {
                        dialogError = error
                    }
                }
            },
        )
        LiveRoomDialog.Delete -> DeleteRoomDialog(
            roomName = target.summary.name,
            busy = dialogBusy,
            error = dialogError,
            onDismiss = { if (!dialogBusy) dialog = null },
            onDelete = {
                dialogBusy = true
                dialogError = null
                onDeleteRoom { error ->
                    dialogBusy = false
                    if (error == null) {
                        dialog = null
                        onLeave()
                    } else {
                        dialogError = error
                    }
                }
            },
        )
        null -> Unit
    }

    if (unlockOpen) {
        UnlockRoomDialog(
            room = target.summary,
            busy = unlockBusy,
            error = unlockError,
            onDismiss = { if (!unlockBusy) unlockOpen = false },
            onUnlock = { password ->
                unlockBusy = true
                unlockError = null
                onUnlock(password) { error ->
                    unlockBusy = false
                    if (error == null) {
                        unlockOpen = false
                        onReconnect()
                    } else {
                        unlockError = error
                    }
                }
            },
        )
    }
}

@Composable
internal fun LiveRoomContent(
    roomName: String,
    roomId: String,
    isOwner: Boolean,
    snapshot: RoomStateSnapshot?,
    skewMs: Long?,
    connection: RoomConnectionState,
    reconnectAttempt: Int,
    failure: RoomFailure?,
    selfId: String?,
    ownerId: String?,
    onBack: () -> Unit,
    onShareRoom: () -> Unit,
    onLeave: () -> Unit,
    onSendEvent: (RoomEvent) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenRename: () -> Unit,
    onOpenPassword: () -> Unit,
    onOpenDelete: () -> Unit,
    onRequestUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = when {
        failure != null -> LiveRoomStage.Error
        snapshot == null -> LiveRoomStage.Loading
        else -> LiveRoomStage.Loaded
    }
    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec = remember(motionScheme) { motionScheme.defaultSpatialSpec<Float>() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var headRect by remember { mutableStateOf<Rect?>(null) }
    var headTabsRect by remember { mutableStateOf<Rect?>(null) }
    var headerTabsRect by remember { mutableStateOf<Rect?>(null) }
    var drawerMounted by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var drawerSettled by remember { mutableStateOf(false) }
    var drawerProgress by remember { mutableFloatStateOf(0f) }
    var drawerTab by remember { mutableStateOf(RoomDrawerTab.Queue) }
    var drawerJob by remember { mutableStateOf<Job?>(null) }

    fun stopDrawerAnimation() {
        drawerJob?.cancel()
        drawerJob = null
    }

    fun animateDrawerTo(target: Float, onFinished: () -> Unit = {}) {
        stopDrawerAnimation()
        drawerJob = scope.launch {
            if (target > drawerProgress) {
                // The shared tabs and the morphing drawer both need the drawer header's tab
                // slot position; wait for its first layout (like the player waits for its
                // full-screen artwork and text slots).
                withTimeoutOrNull(1_000) {
                    snapshotFlow { headerTabsRect != null }
                        .filter { it }
                        .first()
                }
            }
            animate(
                initialValue = drawerProgress,
                targetValue = target,
                animationSpec = spatialSpec,
            ) { value, _ ->
                drawerProgress = value
            }
            onFinished()
        }
    }

    fun expandDrawer() {
        drawerOpen = true
        animateDrawerTo(1f) {
            if (drawerOpen) drawerSettled = true
        }
    }

    fun openDrawer(tab: RoomDrawerTab) {
        drawerTab = tab
        drawerMounted = true
        expandDrawer()
    }

    fun closeDrawer() {
        drawerOpen = false
        drawerSettled = false
        animateDrawerTo(0f) {
            if (drawerProgress <= 0f) {
                drawerMounted = false
                headerTabsRect = null
            }
        }
    }

    fun onHeadDragStart(tab: RoomDrawerTab) {
        // Dragging up from a specific pill opens that tab, so grabbing the Listeners pill
        // lands on Listeners instead of whatever tab was last open.
        drawerTab = tab
    }

    fun onDrawerDrag(deltaY: Float) {
        if (!drawerMounted) drawerMounted = true
        stopDrawerAnimation()
        // Same drag travel as the mini player -> full player morph: the expansion spans the
        // distance from the tabs' top edge to the top of the room view.
        val travel = playerMorphTravel(headRect?.top ?: 1f)
        drawerProgress = morphProgressAfterDrag(drawerProgress, deltaY, travel)
    }

    fun settleHeadDrag(velocityY: Float) {
        val open = velocityY < -QUEUE_OPEN_VELOCITY ||
            (velocityY < QUEUE_CLOSE_VELOCITY && drawerProgress >= QUEUE_SETTLE_FRACTION)
        if (open) {
            expandDrawer()
        } else {
            closeDrawer()
        }
    }

    fun settleDrawerPull(velocityY: Float) {
        val open = velocityY < -QUEUE_OPEN_VELOCITY ||
            (velocityY <= QUEUE_CLOSE_VELOCITY &&
                drawerProgress > 1f - QUEUE_SETTLE_FRACTION)
        if (open) {
            expandDrawer()
        } else {
            closeDrawer()
        }
    }

    LaunchedEffect(snapshot == null) {
        if (snapshot == null && drawerMounted) {
            stopDrawerAnimation()
            drawerMounted = false
            drawerOpen = false
            drawerSettled = false
            drawerProgress = 0f
            headTabsRect = null
            headerTabsRect = null
        }
    }

    BackHandler(enabled = drawerOpen) { closeDrawer() }

    val head = headRect
    val headActive = drawerMounted && head != null
    val headSelectedTab = if (drawerMounted && drawerOpen) drawerTab else null
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .onGloballyPositioned { coords ->
                val position = coords.positionInRoot()
                if (rootOrigin != position) rootOrigin = position
            },
    ) {
        val rootWidth = constraints.maxWidth
        val rootHeight = constraints.maxHeight
        val headBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val local = coords.rootLocalBounds(rootOrigin)
            if (headRect != local) headRect = local
        }
        val headTabsBoundsModifier = Modifier.onGloballyPositioned { coords ->
            val local = coords.rootLocalBounds(rootOrigin)
            if (headTabsRect != local) headTabsRect = local
        }
        Column(modifier = Modifier.fillMaxSize()) {
            LiveRoomHeader(
                roomName = roomName,
                roomId = roomId,
                isOwner = isOwner,
                onBack = onBack,
                onShareRoom = onShareRoom,
                onLeave = onLeave,
                onOpenRename = onOpenRename,
                onOpenPassword = onOpenPassword,
                onOpenDelete = onOpenDelete,
            )
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                        fadeOut(motionScheme.defaultEffectsSpec())
                },
                label = "liveRoomStage",
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { currentStage ->
                when (currentStage) {
                    LiveRoomStage.Error -> LiveRoomErrorContent(
                        failure = failure ?: RoomFailure(RoomErrorKind.Unknown),
                        onRequestUnlock = onRequestUnlock,
                        onBack = onBack,
                    )
                    LiveRoomStage.Loading -> LiveRoomLoadingContent(
                        connection = connection,
                        reconnectAttempt = reconnectAttempt,
                    )
                    LiveRoomStage.Loaded -> {
                        val currentSnapshot = snapshot ?: return@AnimatedContent
                        LiveRoomLoadedContent(
                            snapshot = currentSnapshot,
                            skewMs = skewMs,
                            connection = connection,
                            reconnectAttempt = reconnectAttempt,
                            selfId = selfId,
                            ownerId = ownerId,
                            onSendEvent = onSendEvent,
                            onOpenSearch = onOpenSearch,
                            headSelectedTab = headSelectedTab,
                            onOpenDrawer = { tab -> openDrawer(tab) },
                            onHeadDragStart = { tab -> onHeadDragStart(tab) },
                            onDrawerDragBy = { delta -> onDrawerDrag(delta) },
                            onDrawerDragRelease = { velocity -> settleHeadDrag(velocity) },
                            headVisible = !headActive,
                            headBoundsModifier = headBoundsModifier,
                            headTabsBoundsModifier = headTabsBoundsModifier,
                        )
                    }
                }
            }
        }
        val activeSnapshot = snapshot
        if (headActive && activeSnapshot != null) {
            val fullRect = Rect(0f, 0f, rootWidth.toFloat(), rootHeight.toFloat())
            val headRadiusPx = with(density) {
                MaterialTheme.shapes.extraLargeIncreased.topStart.toPx(
                    Size(rootWidth.toFloat(), rootHeight.toFloat()),
                    density,
                )
            }
            val drawerSurfaceColor = MaterialTheme.colorScheme.surface
            val headSurfaceColor = MaterialTheme.colorScheme.surfaceContainer

            // 1. Morphing container: the bottom tabs pill rect -> full screen, rounded -> square,
            // head surface color -> drawer surface color. The same single-progress morph the
            // mini player uses when it expands into the full player.
            Box(
                modifier = Modifier
                    .animatedBounds(rootWidth, rootHeight) {
                        lerpRect(head, fullRect, drawerProgress.coerceIn(0f, 1f))
                    }
                    .graphicsLayer {
                        val p = drawerProgress.coerceIn(0f, 1f)
                        shape = RoundedCornerShape(lerp(headRadiusPx, 0f, p))
                        clip = true
                    }
                    .drawBehind {
                        drawRect(drawerSurfaceColor)
                        val p = drawerProgress.coerceIn(0f, 1f)
                        if (p < 1f) drawRect(headSurfaceColor, alpha = 1f - p)
                    },
            )

            // 2. Expanded drawer content: one panel (header + list) translated up from below
            // the screen with the drawer progress, like the library queue drawer, and clipped
            // to the morphing container (no fade: it moves into place as the container grows).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val p = drawerProgress.coerceIn(0f, 1f)
                        val rect = lerpRect(head, fullRect, p)
                        val radius = lerp(headRadiusPx, 0f, p)
                        val path = Path().apply {
                            addRoundRect(RoundRect(rect, CornerRadius(radius, radius)))
                        }
                        clipPath(path) { this@drawWithContent.drawContent() }
                    }
                    .gateInput(blocked = !(drawerOpen && drawerSettled)),
            ) {
                RoomDrawer(
                    snapshot = activeSnapshot,
                    selectedTab = drawerTab,
                    onSelectTab = { drawerTab = it },
                    selfId = selfId,
                    ownerId = ownerId,
                    onClose = { closeDrawer() },
                    onPullBy = { delta -> onDrawerDrag(delta) },
                    onPullRelease = { velocity -> settleDrawerPull(velocity) },
                    onQueueProgress = { drawerProgress },
                    onSendEvent = onSendEvent,
                    onOpenSearch = onOpenSearch,
                    onHeaderTabsBounds = { rect ->
                        if (headerTabsRect != rect) headerTabsRect = rect
                    },
                    modifier = Modifier.graphicsLayer {
                        val p = drawerProgress.coerceIn(0f, 1f)
                        // The panel's top edge stays glued to the morph container's top edge
                        // while the container grows from the tabs pill to full screen.
                        translationY = (1f - p) * head.top
                    },
                )
            }

            // 3. Shared tabs: one row travels from the collapsed pill slot to the drawer
            // header slot as the drawer expands (the tab slot itself stays a layout placeholder
            // in the drawer header, hidden so the two copies never overlap).
            val headTabs = headTabsRect
            val headerTabs = headerTabsRect
            if (headTabs != null) {
                val targetTabs = headerTabs ?: headTabs
                Box(
                    modifier = Modifier
                        .animatedBounds(rootWidth, rootHeight) {
                            val p = drawerProgress.coerceIn(0f, 1f)
                            // Ride the sliding panel's header slot, with a decaying correction
                            // that starts the row exactly at the collapsed pill slot.
                            val top = targetTabs.top +
                                (1f - p) * head.top +
                                (1f - p) * (headTabs.top - targetTabs.top - head.top)
                            val left = lerp(headTabs.left, targetTabs.left, p)
                            val width = lerp(headTabs.width, targetTabs.width, p)
                            val height = lerp(headTabs.height, targetTabs.height, p)
                            Rect(left, top, left + width, top + height)
                        }
                        .gateInput(blocked = !(drawerOpen && drawerSettled)),
                ) {
                    RoomDrawerTabs(
                        selected = headSelectedTab,
                        onSelect = { tab -> drawerTab = tab },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** Top padding that follows a per-frame value read during measure (no recomposition). */
private fun Modifier.animatedTopInset(topPx: () -> Float): Modifier = layout { measurable, constraints ->
    val top = topPx().roundToInt().coerceAtLeast(0)
    val placeable = measurable.measure(
        constraints.copy(
            minHeight = (constraints.minHeight - top).coerceAtLeast(0),
            maxHeight = if (constraints.maxHeight == Constraints.Infinity) {
                Constraints.Infinity
            } else {
                (constraints.maxHeight - top).coerceAtLeast(0)
            },
        ),
    )
    layout(placeable.width, placeable.height + top) {
        placeable.place(0, top)
    }
}

/** Converts layout bounds in root coordinates into this room root's coordinates. */
private fun LayoutCoordinates.rootLocalBounds(origin: Offset): Rect {
    val bounds = boundsInRoot()
    return Rect(
        left = bounds.left - origin.x,
        top = bounds.top - origin.y,
        right = bounds.right - origin.x,
        bottom = bounds.bottom - origin.y,
    )
}

@Composable
private fun LiveRoomHeader(
    roomName: String,
    roomId: String,
    isOwner: Boolean,
    onBack: () -> Unit,
    onShareRoom: () -> Unit,
    onLeave: () -> Unit,
    onOpenRename: () -> Unit,
    onOpenPassword: () -> Unit,
    onOpenDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val headerColor = MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .headerCurveBackground(headerColor),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 12.dp, bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    MarqueeText(
                        text = roomName,
                        style = MaterialTheme.typography.displaySmallEmphasized,
                    )
                    Text(
                        text = stringResource(R.string.rooms_id_subtitle, roomId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onShareRoom) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.rooms_share_room),
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.rooms_owner_actions),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (isOwner) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.rooms_rename_room)) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenRename()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.rooms_set_password)) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenPassword()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.rooms_delete_room)) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenDelete()
                                },
                            )
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rooms_leave_room)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onLeave()
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LiveRoomLoadingContent(
    connection: RoomConnectionState,
    reconnectAttempt: Int,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LoadingIndicator(modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (connection == RoomConnectionState.Reconnecting) {
                if (reconnectAttempt > 1) {
                    stringResource(R.string.rooms_reconnecting_attempt, reconnectAttempt)
                } else {
                    stringResource(R.string.rooms_reconnecting)
                }
            } else {
                stringResource(R.string.rooms_connecting)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LiveRoomErrorContent(
    failure: RoomFailure,
    onRequestUnlock: () -> Unit,
    onBack: () -> Unit,
) {
    val title: String
    val body: String
    val icon = when (failure.kind) {
        RoomErrorKind.Locked -> {
            title = stringResource(R.string.rooms_locked_title)
            body = stringResource(R.string.rooms_error_room_locked)
            Icons.Rounded.Lock
        }
        RoomErrorKind.NotFound -> {
            title = stringResource(R.string.rooms_not_found_title)
            body = stringResource(R.string.rooms_not_found_body)
            Icons.Rounded.ErrorOutline
        }
        RoomErrorKind.Closed -> {
            title = stringResource(R.string.rooms_closed_title)
            body = stringResource(R.string.rooms_closed_body)
            Icons.Rounded.ErrorOutline
        }
        RoomErrorKind.Unauthorized -> {
            title = stringResource(R.string.rooms_session_expired_title)
            body = stringResource(R.string.rooms_error_session_expired)
            Icons.Rounded.ErrorOutline
        }
        RoomErrorKind.Network -> {
            title = stringResource(R.string.rooms_connection_error_title)
            body = stringResource(R.string.rooms_error_network)
            Icons.Rounded.ErrorOutline
        }
        RoomErrorKind.Unknown -> {
            title = stringResource(R.string.rooms_connection_error_title)
            body = stringResource(R.string.rooms_error_generic)
            Icons.Rounded.ErrorOutline
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (failure.kind == RoomErrorKind.Locked) {
            Button(
                onClick = onRequestUnlock,
                shape = CircleShape,
            ) {
                Text(
                    text = stringResource(R.string.rooms_join_unlock),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        FilledTonalButton(
            onClick = onBack,
            shape = CircleShape,
        ) {
            Text(
                text = stringResource(R.string.rooms_back_to_rooms),
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LiveRoomLoadedContent(
    snapshot: RoomStateSnapshot,
    skewMs: Long?,
    connection: RoomConnectionState,
    reconnectAttempt: Int,
    selfId: String?,
    ownerId: String?,
    onSendEvent: (RoomEvent) -> Unit,
    onOpenSearch: () -> Unit,
    headSelectedTab: RoomDrawerTab?,
    onOpenDrawer: (RoomDrawerTab) -> Unit,
    onHeadDragStart: (RoomDrawerTab) -> Unit,
    onDrawerDragBy: (Float) -> Unit,
    onDrawerDragRelease: (Float) -> Unit,
    headVisible: Boolean,
    headBoundsModifier: Modifier,
    headTabsBoundsModifier: Modifier,
) {
    val listenerCount = maxOf(snapshot.count, snapshot.members.size)
    val nextIndex = snapshot.index + 1
    val nextTrack = snapshot.queue.getOrNull(nextIndex)
    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = connection == RoomConnectionState.Connecting ||
                connection == RoomConnectionState.Reconnecting,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.extraLargeIncreased,
                color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (connection == RoomConnectionState.Reconnecting) {
                            if (reconnectAttempt > 1) {
                                stringResource(
                                    R.string.rooms_reconnecting_attempt,
                                    reconnectAttempt,
                                )
                            } else {
                                stringResource(R.string.rooms_reconnecting)
                            }
                        } else {
                            stringResource(R.string.rooms_connecting)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NowPlayingCard(
                snapshot = snapshot,
                skewMs = skewMs,
                onSendEvent = onSendEvent,
            )
            UpNextSection(
                track = nextTrack,
                onJump = {
                    if (nextTrack != null) {
                        onSendEvent(RoomEvent.QueueJump(nextIndex))
                    }
                },
            )
            ListenersPreview(
                members = snapshot.members,
                count = listenerCount,
                selfId = selfId,
                ownerId = ownerId,
                onShowAll = { onOpenDrawer(RoomDrawerTab.Listeners) },
            )
        }
        RoomDrawerHead(
            selectedTab = headSelectedTab,
            onSelectTab = onOpenDrawer,
            onDragStart = onHeadDragStart,
            onDragBy = onDrawerDragBy,
            onDragRelease = onDrawerDragRelease,
            visible = headVisible,
            boundsModifier = headBoundsModifier,
            tabsBoundsModifier = headTabsBoundsModifier,
        )
    }
}

@Composable
private fun UpNextSection(
    track: RoomTrack?,
    onJump: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.rooms_up_next_section),
            style = MaterialTheme.typography.titleMediumEmphasized,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (track == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLargeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = stringResource(R.string.rooms_nothing_up_next),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                )
            }
        } else {
            Surface(
                onClick = onJump,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLargeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumArt(
                        song = null,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                        iconSize = 22.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MarqueeText(
                            text = track.title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListenersPreview(
    members: List<RoomMember>,
    count: Int,
    selfId: String?,
    ownerId: String?,
    onShowAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.rooms_members_section),
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = pluralStringResource(R.plurals.rooms_members_count, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            orderRoomMembers(members, selfId, ownerId).take(3).forEach { member ->
                ListenerChip(
                    member = member,
                    isSelf = member.id == selfId,
                    isOwner = member.id == ownerId,
                )
            }
            if (count > 3) {
                MoreListenersChip(
                    count = count - 3,
                    onClick = onShowAll,
                )
            }
        }
    }
}

@Composable
private fun ListenerChip(
    member: RoomMember,
    isSelf: Boolean,
    isOwner: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (isSelf) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            val badge = buildList {
                if (isSelf) add(stringResource(R.string.rooms_you))
                if (isOwner) add(stringResource(R.string.rooms_owner))
            }.joinToString(" · ")
            Text(
                text = if (badge.isEmpty()) {
                    member.name
                } else {
                    "${member.name} · $badge"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelf) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MoreListenersChip(
    count: Int,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Text(
            text = pluralStringResource(R.plurals.rooms_more_listeners, count, count),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun RoomDrawerHead(
    selectedTab: RoomDrawerTab?,
    onSelectTab: (RoomDrawerTab) -> Unit,
    onDragStart: (RoomDrawerTab) -> Unit,
    onDragBy: (Float) -> Unit,
    onDragRelease: (Float) -> Unit,
    visible: Boolean,
    boundsModifier: Modifier = Modifier,
    tabsBoundsModifier: Modifier = Modifier,
) {
    val dragState = rememberDraggableState { deltaY -> onDragBy(deltaY) }
    var headWidthPx by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (visible) 1f else 0f }
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        RoomDrawerHeadSurface(
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { headWidthPx = it.width }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = dragState,
                    onDragStarted = { offset ->
                        // The two pills split the surface at its midpoint; the drag started
                        // on the right half means the Listeners pill.
                        val tab = if (offset.x >= headWidthPx / 2f) {
                            RoomDrawerTab.Listeners
                        } else {
                            RoomDrawerTab.Queue
                        }
                        onDragStart(tab)
                    },
                    onDragStopped = { velocity -> onDragRelease(velocity) },
                )
                .then(boundsModifier),
            tabsBoundsModifier = tabsBoundsModifier,
        )
    }
}

@Composable
private fun RoomDrawerHeadSurface(
    selectedTab: RoomDrawerTab?,
    onSelectTab: (RoomDrawerTab) -> Unit,
    modifier: Modifier = Modifier,
    tabsBoundsModifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Box(modifier = Modifier.padding(8.dp)) {
            RoomDrawerTabs(
                selected = selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.fillMaxWidth().then(tabsBoundsModifier),
            )
        }
    }
}

@Composable
private fun RoomDrawerTabs(
    selected: RoomDrawerTab?,
    onSelect: (RoomDrawerTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoomDrawerTab.entries.forEach { tab ->
            RoomDrawerTabPill(
                selected = selected == tab,
                label = stringResource(tab.labelRes),
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RoomDrawerTabPill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme
    val effectsSpec = remember(motionScheme) { motionScheme.defaultEffectsSpec<Color>() }
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = effectsSpec,
        label = "roomDrawerTabContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = effectsSpec,
        label = "roomDrawerTabContent",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun RoomDrawer(
    snapshot: RoomStateSnapshot,
    selectedTab: RoomDrawerTab,
    onSelectTab: (RoomDrawerTab) -> Unit,
    selfId: String?,
    ownerId: String?,
    onClose: () -> Unit,
    onPullBy: (Float) -> Unit,
    onPullRelease: (Float) -> Unit,
    onQueueProgress: () -> Float,
    onSendEvent: (RoomEvent) -> Unit,
    onOpenSearch: () -> Unit,
    onHeaderTabsBounds: (Rect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val pull = rememberQueuePullState(onPullBy, onPullRelease, onQueueProgress)
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    // Header tab-slot bounds measured in the drawer panel's own coordinate space, so the
    // panel's slide translation never affects the settled slot position used by the shared
    // tab row.
    var panelCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var headerTabsCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnHeaderTabsBounds by rememberUpdatedState(onHeaderTabsBounds)
    // Keyed on the measured coordinates: the reads subscribe this scope to the state written
    // from onGloballyPositioned, so the effect runs once both coordinates exist. A SideEffect
    // would not recompose when those states change outside composition.
    LaunchedEffect(panelCoords, headerTabsCoords) {
        val panel = panelCoords
        val tabs = headerTabsCoords
        if (panel != null && tabs != null && panel.isAttached && tabs.isAttached) {
            val measured = panel.localBoundingBoxOf(tabs, clipBounds = false)
            // The header's top inset grows with the drawer progress, so a measurement taken
            // while the drawer is still sliding lacks the rest of the status-bar inset; offset
            // it to the settled (progress = 1) slot the shared tab row targets.
            val remainingInset =
                (1f - onQueueProgress().coerceIn(0f, 1f)) * statusBarTopPx
            currentOnHeaderTabsBounds(
                measured.translate(0f, remainingInset.coerceAtLeast(0f)),
            )
        }
    }
    val headerDragState = rememberDraggableState { deltaY -> pull.pullBy(deltaY) }
    val motionScheme = MaterialTheme.motionScheme
    val queueItems = remember(snapshot.queue) {
        snapshot.queue.mapIndexed { index, track -> RoomQueueItem(index, track) }
    }
    Column(
        modifier = Modifier
            .then(modifier)
            .onGloballyPositioned { panelCoords = it }
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .headerCurveBackground(MaterialTheme.colorScheme.surfaceContainer)
                .draggable(
                    orientation = Orientation.Vertical,
                    state = headerDragState,
                    onDragStopped = { velocity -> pull.releasePull(velocity) },
                ),
        ) {
            // Top inset grows with the drawer progress so the header does not carry an empty
            // status-bar band while it is still sliding up from the bottom tabs.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animatedTopInset {
                        onQueueProgress().coerceIn(0f, 1f) * statusBarTopPx
                    }
                    .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_queue),
                    )
                }
                // Layout slot for the shared tab row that travels between the collapsed pill
                // and this header; the host draws the real, interactive tabs at the animated
                // bounds so the row moves instead of cross-fading.
                RoomDrawerTabs(
                    selected = selectedTab,
                    onSelect = {},
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = 0f }
                        .clearAndSetSemantics {}
                        .onGloballyPositioned { headerTabsCoords = it },
                )
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selectedTab == RoomDrawerTab.Queue,
                        enter = fadeIn(motionScheme.defaultEffectsSpec()),
                        exit = fadeOut(motionScheme.defaultEffectsSpec()),
                    ) {
                        IconButton(onClick = onOpenSearch) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.rooms_add_from_ytm),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(QueueTopGap))
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                    fadeOut(motionScheme.defaultEffectsSpec())
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(headerCurveContentShape()),
            label = "roomDrawerTab",
        ) { tab ->
            when (tab) {
                RoomDrawerTab.Queue -> QueueList(
                    items = queueItems,
                    currentIndex = snapshot.index,
                    idOf = { it.track.id },
                    indexOf = { it.index },
                    titleOf = { it.track.title },
                    artistOf = { it.track.artist },
                    onMove = { from, to -> onSendEvent(RoomEvent.QueueMove(from, to)) },
                    onRemove = { index -> onSendEvent(RoomEvent.QueueRemove(index)) },
                    onPlay = { index -> onSendEvent(RoomEvent.QueueJump(index)) },
                    artwork = { _, shape, canLoad ->
                        AlbumArt(
                            song = null,
                            shape = shape,
                            modifier = Modifier.size(48.dp),
                            iconSize = 22.dp,
                            canLoad = canLoad,
                        )
                    },
                    emptyTitle = stringResource(R.string.rooms_queue_empty_title),
                    emptyBody = stringResource(R.string.rooms_queue_empty_body),
                    pull = pull,
                    modifier = Modifier.fillMaxSize(),
                )
                RoomDrawerTab.Listeners -> RoomListenersTab(
                    members = snapshot.members,
                    selfId = selfId,
                    ownerId = ownerId,
                    pull = pull,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun RoomListenersTab(
    members: List<RoomMember>,
    selfId: String?,
    ownerId: String?,
    pull: QueuePullState,
    modifier: Modifier = Modifier,
) {
    if (members.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            QueueEmptyState(
                title = stringResource(R.string.rooms_listeners_empty_title),
                body = stringResource(R.string.rooms_listeners_empty_body),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }
    val orderedMembers = remember(members, selfId, ownerId) {
        orderRoomMembers(members, selfId, ownerId)
    }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = modifier
            .nestedScroll(pull.nestedScrollConnection(listState) { false })
            .resetPullScrollInGesture(pull),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(orderedMembers, key = { it.id }) { member ->
            ListenerChip(
                member = member,
                isSelf = member.id == selfId,
                isOwner = member.id == ownerId,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NowPlayingCard(
    snapshot: RoomStateSnapshot,
    skewMs: Long?,
    onSendEvent: (RoomEvent) -> Unit,
) {
    val playback = snapshot.playback
    val track = playback?.track
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.rooms_now_playing_section),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (playback == null || track == null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.rooms_nothing_playing_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.rooms_nothing_playing_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                MarqueeText(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Spacer(Modifier.height(4.dp))
                MarqueeText(
                    text = track.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                val durationMs = track.durationMs.coerceAtLeast(0L)
                var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(snapshot.serverTime, playback.playing, track.id) {
                    nowMs = System.currentTimeMillis()
                    if (playback.playing) {
                        while (isActive) {
                            delay(250)
                            nowMs = System.currentTimeMillis()
                        }
                    }
                }
                var seeking by remember { mutableStateOf(false) }
                var seekValueMs by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(track.id) { seeking = false }
                val serverPositionMs = if (durationMs > 0L) {
                    targetPositionMs(snapshot, nowMs, skewMs)
                } else {
                    0L
                }
                val displayedPositionMs = if (seeking) {
                    seekValueMs.toLong()
                } else {
                    serverPositionMs.coerceIn(0L, durationMs)
                }
                val progress = if (durationMs > 0L) {
                    (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Slider(
                    value = progress,
                    onValueChange = { value ->
                        seeking = true
                        seekValueMs = value * durationMs
                    },
                    onValueChangeFinished = {
                        val target = seekValueMs.toLong().coerceIn(0L, durationMs)
                        seeking = false
                        onSendEvent(RoomEvent.Seek(target))
                    },
                    enabled = durationMs > 0L,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = formatDuration(displayedPositionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatDuration(durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        onClick = { onSendEvent(RoomEvent.Prev) },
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
                        onClick = {
                            onSendEvent(
                                if (playback.playing) RoomEvent.Pause else RoomEvent.Play,
                            )
                        },
                        shapes = buttonShapes,
                        colors = playColors,
                        modifier = buttonModifier,
                    ) {
                        Icon(
                            imageVector = if (playback.playing) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = stringResource(
                                if (playback.playing) R.string.action_pause else R.string.action_play,
                            ),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { onSendEvent(RoomEvent.Next) },
                        shapes = buttonShapes,
                        colors = tonalColors,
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YouTubeSearchSheet(
    onDismiss: () -> Unit,
    onSearchRemote: (query: String, onResult: (List<RemoteSearchResult>?, ApiError?) -> Unit) -> Unit,
    onImportRemote: (videoId: String, onResult: (RemoteTrackResult?, ApiError?) -> Unit) -> Unit,
    onAddTrack: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<RemoteSearchResult>?>(null) }
    var searchError by remember { mutableStateOf<ApiError?>(null) }
    var importingVideoId by remember { mutableStateOf<String?>(null) }
    var importError by remember { mutableStateOf<ApiError?>(null) }
    var addedFeedback by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun runSearch() {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || searching) return
        searching = true
        searchError = null
        importError = null
        addedFeedback = false
        keyboardController?.hide()
        onSearchRemote(trimmed) { found, error ->
            searching = false
            searchError = error
            if (found != null) results = found
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.rooms_ytm_sheet_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            Spacer(Modifier.height(12.dp))
            TextField(
                value = query,
                onValueChange = {
                    query = it
                    addedFeedback = false
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                placeholder = {
                    Text(
                        text = stringResource(R.string.rooms_ytm_search_hint),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                trailingIcon = {
                    IconButton(onClick = { runSearch() }, enabled = !searching) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.rooms_search),
                        )
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )
            Spacer(Modifier.height(8.dp))
            val messageError = importError ?: searchError
            if (messageError != null) {
                Text(
                    text = apiErrorText(messageError).orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (addedFeedback) {
                Text(
                    text = stringResource(R.string.rooms_ytm_added),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when {
                    searching -> Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        LoadingIndicator(modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.rooms_ytm_searching),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    results == null -> Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.rooms_ytm_search_prompt_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.rooms_ytm_search_prompt_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    results!!.isEmpty() -> Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.rooms_ytm_no_results_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.rooms_ytm_no_results_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        itemsIndexed(
                            items = results!!,
                            key = { _, item -> item.videoId },
                        ) { _, item ->
                            val importing = importingVideoId == item.videoId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.largeIncreased)
                                    .clickable(
                                        enabled = importingVideoId == null,
                                        role = Role.Button,
                                    ) {
                                        importingVideoId = item.videoId
                                        importError = null
                                        addedFeedback = false
                                        onImportRemote(item.videoId) { imported, error ->
                                            importingVideoId = null
                                            if (error != null) {
                                                importError = error
                                            } else if (imported != null) {
                                                onAddTrack(imported.id)
                                                addedFeedback = true
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = buildString {
                                            append(item.artist)
                                            if (item.album.isNotBlank()) {
                                                append(" · ")
                                                append(item.album)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatDuration(item.durationSeconds * 1000L),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(8.dp))
                                if (importing) {
                                    LoadingIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(
                                            R.string.rooms_ytm_add_track,
                                            item.title,
                                        ),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 880, showBackground = true)
@Composable
private fun LiveRoomPreview() {
    val track = RoomTrack(1L, "A Very Long Track Title That Should Scroll", "Artist", 180_000L)
    val snapshot = RoomStateSnapshot(
        type = "sync",
        serverTime = System.currentTimeMillis(),
        playback = RoomPlayback(track, 42_000L, true),
        queue = listOf(
            track,
            RoomTrack(2L, "Second", "Other", 120_000L),
            RoomTrack(3L, "Third", "Other", 120_000L),
        ),
        index = 0,
        members = listOf(
            RoomMember("1", "alice"),
            RoomMember("2", "bob"),
            RoomMember("3", "carol"),
            RoomMember("4", "dave"),
            RoomMember("5", "erin"),
        ),
        count = 5,
        self = "1",
        owner = "1",
        closed = false,
    )
    HarmonaTheme {
        LiveRoomContent(
            roomName = "Chill room",
            roomId = "ABC123",
            isOwner = true,
            snapshot = snapshot,
            skewMs = 0L,
            connection = RoomConnectionState.Live,
            reconnectAttempt = 0,
            failure = null,
            selfId = "1",
            ownerId = "1",
            onBack = {},
            onShareRoom = {},
            onLeave = {},
            onSendEvent = {},
            onOpenSearch = {},
            onOpenRename = {},
            onOpenPassword = {},
            onOpenDelete = {},
            onRequestUnlock = {},
        )
    }
}
