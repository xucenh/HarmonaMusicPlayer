package com.xucenh.harmona.ui.rooms

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import com.xucenh.harmona.rooms.targetPositionMs
import com.xucenh.harmona.ui.components.MarqueeText
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.components.rememberAnimatedShape
import com.xucenh.harmona.ui.formatDuration
import com.xucenh.harmona.ui.theme.HarmonaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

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
    onCopyRoomId: (String) -> Unit,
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
        onCopyRoomId = { onCopyRoomId(target.summary.id) },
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
    onCopyRoomId: () -> Unit,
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        LiveRoomHeader(
            roomName = roomName,
            roomId = roomId,
            memberCount = snapshot?.count,
            isOwner = isOwner,
            onBack = onBack,
            onCopyRoomId = onCopyRoomId,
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
                        onLeave = onLeave,
                        onSendEvent = onSendEvent,
                        onOpenSearch = onOpenSearch,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveRoomHeader(
    roomName: String,
    roomId: String,
    memberCount: Int?,
    isOwner: Boolean,
    onBack: () -> Unit,
    onCopyRoomId: () -> Unit,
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
                    val subtitle = if (memberCount != null) {
                        stringResource(R.string.rooms_id_subtitle, roomId) + " · " +
                            pluralStringResource(
                                R.plurals.rooms_members_count,
                                memberCount,
                                memberCount,
                            )
                    } else {
                        stringResource(R.string.rooms_id_subtitle, roomId)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onCopyRoomId) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.rooms_copy_id),
                    )
                }
                if (isOwner) {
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
                        }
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
    onLeave: () -> Unit,
    onSendEvent: (RoomEvent) -> Unit,
    onOpenSearch: () -> Unit,
) {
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
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "members") {
                MembersCard(
                    members = snapshot.members,
                    count = snapshot.count,
                    selfId = selfId,
                    ownerId = ownerId,
                )
            }
            item(key = "now_playing") {
                NowPlayingCard(
                    snapshot = snapshot,
                    skewMs = skewMs,
                    onSendEvent = onSendEvent,
                )
            }
            item(key = "add_ytm") {
                FilledTonalButton(
                    onClick = onOpenSearch,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rooms_add_from_ytm),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
            item(key = "queue_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.rooms_queue_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.rooms_queue_count,
                            snapshot.queue.size,
                            snapshot.queue.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (snapshot.queue.isEmpty()) {
                item(key = "queue_empty") {
                    QueueEmptyCard()
                }
            } else {
                itemsIndexed(
                    items = snapshot.queue,
                    key = { index, _ -> "queue-$index" },
                ) { index, track ->
                    RoomQueueRow(
                        index = index,
                        track = track,
                        isCurrent = index == snapshot.index,
                        onJump = { onSendEvent(RoomEvent.QueueJump(index)) },
                        onRemove = { onSendEvent(RoomEvent.QueueRemove(index)) },
                    )
                }
            }
            item(key = "leave") {
                FilledTonalButton(
                    onClick = onLeave,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rooms_leave_room),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun MembersCard(
    members: List<RoomMember>,
    count: Int,
    selfId: String?,
    ownerId: String?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
            if (members.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    members.forEach { member ->
                        val isSelf = member.id == selfId
                        val isOwner = member.id == ownerId
                        Surface(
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
                }
            }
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

@Composable
private fun QueueEmptyCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.rooms_queue_empty_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.rooms_queue_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RoomQueueRow(
    index: Int,
    track: RoomTrack,
    isCurrent: Boolean,
    onJump: () -> Unit,
    onRemove: () -> Unit,
) {
    val rowAnimation = rememberAnimatedShape(
        fromShape = MaterialTheme.shapes.largeIncreased,
        toShape = CircleShape,
        targetSelected = isCurrent,
    )
    val progress = rowAnimation.progress.coerceIn(0f, 1f)
    val containerColor = lerp(
        start = MaterialTheme.colorScheme.surfaceContainerLow,
        stop = MaterialTheme.colorScheme.secondaryContainer,
        fraction = progress,
    )
    val contentColor = lerp(
        start = MaterialTheme.colorScheme.onSurface,
        stop = MaterialTheme.colorScheme.onSecondaryContainer,
        fraction = progress,
    )
    val secondaryColor = lerp(
        start = MaterialTheme.colorScheme.onSurfaceVariant,
        stop = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
        fraction = progress,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(rowAnimation.shape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onJump)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = secondaryColor,
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.rooms_queue_remove),
                tint = contentColor,
            )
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
        queue = listOf(track, RoomTrack(2L, "Second", "Other", 120_000L)),
        index = 0,
        members = listOf(RoomMember("1", "alice"), RoomMember("2", "bob")),
        count = 2,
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
            onCopyRoomId = {},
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
