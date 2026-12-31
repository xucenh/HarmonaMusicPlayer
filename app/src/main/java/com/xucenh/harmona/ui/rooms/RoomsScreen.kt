package com.xucenh.harmona.ui.rooms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xucenh.harmona.BuildConfig
import com.xucenh.harmona.R
import com.xucenh.harmona.rooms.ApiError
import com.xucenh.harmona.rooms.AuthSession
import com.xucenh.harmona.rooms.RoomConnectionState
import com.xucenh.harmona.rooms.RoomPlaybackUiState
import com.xucenh.harmona.rooms.RoomSummary
import com.xucenh.harmona.rooms.RoomsUiState
import com.xucenh.harmona.rooms.RoomsViewModel
import com.xucenh.harmona.rooms.User
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.theme.HarmonaTheme
import kotlinx.coroutines.launch

private enum class RoomsStage {
    SignedOut,
    Validating,
    SignedIn,
}

@Composable
fun RoomsScreen(
    viewModel: RoomsViewModel,
    roomPlayback: RoomPlaybackUiState,
    onEnterRoom: (roomId: String, roomName: String) -> Unit,
    onLeaveRoom: () -> Unit,
    onSendRoomEvent: (com.xucenh.harmona.rooms.RoomEvent) -> Unit,
    headerMenu: @Composable () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.rooms_id_copied)
    val genericError = stringResource(R.string.rooms_error_generic)

    var authDialog by rememberSaveable { mutableStateOf<AuthDialogMode?>(null) }
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<ApiError?>(null) }
    var createOpen by rememberSaveable { mutableStateOf(false) }
    var createBusy by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<ApiError?>(null) }
    var joinOpen by rememberSaveable { mutableStateOf(false) }
    var joinBusy by remember { mutableStateOf(false) }
    var joinError by remember { mutableStateOf<ApiError?>(null) }
    var unlockTarget by remember { mutableStateOf<RoomSummary?>(null) }
    var unlockBusy by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf<ApiError?>(null) }
    var renameTarget by remember { mutableStateOf<RoomSummary?>(null) }
    var renameBusy by remember { mutableStateOf(false) }
    var renameError by remember { mutableStateOf<ApiError?>(null) }
    var passwordTarget by remember { mutableStateOf<RoomSummary?>(null) }
    var passwordBusy by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<ApiError?>(null) }
    var deleteTarget by remember { mutableStateOf<RoomSummary?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<ApiError?>(null) }

    LaunchedEffect(state.session) {
        if (state.session == null) {
            createOpen = false
            joinOpen = false
            unlockTarget = null
            renameTarget = null
            passwordTarget = null
            deleteTarget = null
        }
    }

    fun copyRoomId(roomId: String) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("room_id", roomId))
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    fun shareRoom(roomId: String, roomName: String) {
        // The web client joins a room at /room/:id, so the shared link opens the room page
        // (and the system share sheet's Copy action copies the invite text).
        val link = "${BuildConfig.BASE_URL.trimEnd('/')}/room/$roomId"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, roomName)
            putExtra(
                Intent.EXTRA_TEXT,
                context.getString(R.string.rooms_share_message, roomName, link),
            )
        }
        context.startActivity(
            Intent.createChooser(sendIntent, context.getString(R.string.rooms_share_room)),
        )
    }

    val liveTarget = state.liveRoom
    val showLive = state.liveRoomVisible && liveTarget != null && state.session != null

    val handleLiveBack: () -> Unit = {
        val target = liveTarget
        if (
            target != null &&
            roomPlayback.activeRoomId == target.summary.id &&
            roomPlayback.connection == RoomConnectionState.Failed
        ) {
            onLeaveRoom()
            viewModel.closeLiveRoom()
        } else {
            viewModel.hideLiveRoom()
        }
    }

    BackHandler(enabled = showLive) { handleLiveBack() }
    BackHandler(enabled = !showLive) { onBack() }

    LaunchedEffect(state.session, roomPlayback.activeRoomId, roomPlayback.ownsPlayer) {
        if (
            state.session == null &&
            (roomPlayback.activeRoomId != null || roomPlayback.ownsPlayer)
        ) {
            onLeaveRoom()
        }
    }

    LaunchedEffect(showLive, liveTarget?.summary?.id, roomPlayback.activeRoomId) {
        val target = liveTarget
        if (showLive && target != null && roomPlayback.activeRoomId != target.summary.id) {
            onEnterRoom(target.summary.id, target.summary.name)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (showLive && liveTarget != null && state.session != null) {
            LiveRoomScreen(
                target = liveTarget,
                roomPlayback = roomPlayback,
                selfUserId = state.session?.user?.id,
                onBack = handleLiveBack,
                onLeave = {
                    onLeaveRoom()
                    viewModel.closeLiveRoom()
                    viewModel.refreshRooms()
                },
                onReconnect = {
                    onEnterRoom(liveTarget.summary.id, liveTarget.summary.name)
                },
                onSendEvent = onSendRoomEvent,
                onUnlock = { password, onResult ->
                    viewModel.unlockRoom(liveTarget.summary.id, password, onResult)
                },
                onRenameRoom = { name, onResult ->
                    viewModel.renameRoom(liveTarget.summary.id, name, onResult)
                },
                onSetRoomPassword = { password, onResult ->
                    viewModel.setRoomPassword(liveTarget.summary.id, password, onResult)
                },
                onDeleteRoom = { onResult ->
                    viewModel.deleteRoom(liveTarget.summary.id, onResult)
                },
                onSearchRemote = viewModel::searchRemote,
                onImportRemote = viewModel::importRemote,
                onShareRoom = { roomId, roomName -> shareRoom(roomId, roomName) },
            )
        } else {
            RoomsContent(
                state = state,
                roomPlayback = roomPlayback,
                onRefresh = viewModel::refreshRooms,
                onSignIn = {
                    authError = null
                    authBusy = false
                    authDialog = AuthDialogMode.SignIn
                },
                onRegister = {
                    authError = null
                    authBusy = false
                    authDialog = AuthDialogMode.CreateAccount
                },
                onSignOut = {
                    if (roomPlayback.activeRoomId != null || roomPlayback.ownsPlayer) {
                        onLeaveRoom()
                    }
                    viewModel.closeLiveRoom()
                    viewModel.logout()
                },
                onCreateRoom = {
                    createError = null
                    createBusy = false
                    createOpen = true
                },
                onJoinRoom = {
                    joinError = null
                    joinBusy = false
                    joinOpen = true
                },
                onOpenRoom = { room -> viewModel.openRoom(room) },
                onCopyRoomId = ::copyRoomId,
                onRenameRoom = { room ->
                    renameError = null
                    renameBusy = false
                    renameTarget = room
                },
                onSetRoomPassword = { room ->
                    passwordError = null
                    passwordBusy = false
                    passwordTarget = room
                },
                onDeleteRoom = { room ->
                    deleteError = null
                    deleteBusy = false
                    deleteTarget = room
                },
                onReturnToActiveRoom = {
                    val activeId = roomPlayback.activeRoomId
                    if (activeId != null) {
                        viewModel.returnToActiveRoom(activeId) { error ->
                            if (error != null) {
                                if (error.status == 404) onLeaveRoom()
                                scope.launch {
                                    snackbarHostState.showSnackbar(error.message ?: genericError)
                                }
                            }
                        }
                    }
                },
                onLeaveActiveRoom = {
                    onLeaveRoom()
                    viewModel.refreshRooms()
                },
                headerMenu = headerMenu,
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
        )
    }

    authDialog?.let { mode ->
        AuthDialog(
            mode = mode,
            busy = authBusy,
            error = authError,
            onDismiss = { if (!authBusy) authDialog = null },
            onSubmit = { username, password ->
                authBusy = true
                authError = null
                val callback: (ApiError?) -> Unit = { error ->
                    authBusy = false
                    if (error == null) {
                        authDialog = null
                    } else {
                        authError = error
                    }
                }
                if (mode == AuthDialogMode.SignIn) {
                    viewModel.login(username, password, callback)
                } else {
                    viewModel.register(username, password, callback)
                }
            },
        )
    }

    if (createOpen) {
        CreateRoomDialog(
            busy = createBusy,
            error = createError,
            onDismiss = { if (!createBusy) createOpen = false },
            onConfirm = { name, password ->
                createBusy = true
                createError = null
                viewModel.createRoom(name, password) { _, error ->
                    createBusy = false
                    if (error == null) {
                        createOpen = false
                    } else {
                        createError = error
                    }
                }
            },
        )
    }

    if (joinOpen) {
        JoinRoomDialog(
            busy = joinBusy,
            error = joinError,
            onDismiss = { if (!joinBusy) joinOpen = false },
            onContinue = { roomId ->
                joinBusy = true
                joinError = null
                viewModel.lookupRoom(roomId) { summary, error ->
                    joinBusy = false
                    if (error != null || summary == null) {
                        joinError = error ?: ApiError()
                        return@lookupRoom
                    }
                    val userId = state.session?.user?.id
                    if (summary.ownerId == userId || !summary.hasPassword) {
                        joinOpen = false
                        viewModel.openRoom(summary)
                    } else {
                        joinOpen = false
                        unlockTarget = summary
                        unlockBusy = false
                        unlockError = null
                    }
                }
            },
        )
    }

    unlockTarget?.let { room ->
        UnlockRoomDialog(
            room = room,
            busy = unlockBusy,
            error = unlockError,
            onDismiss = { if (!unlockBusy) unlockTarget = null },
            onUnlock = { password ->
                unlockBusy = true
                unlockError = null
                viewModel.unlockRoom(room.id, password) { error ->
                    unlockBusy = false
                    if (error == null) {
                        unlockTarget = null
                        viewModel.openRoom(room)
                    } else {
                        unlockError = error
                    }
                }
            },
        )
    }

    renameTarget?.let { room ->
        RenameRoomDialog(
            initialName = room.name,
            busy = renameBusy,
            error = renameError,
            onDismiss = { if (!renameBusy) renameTarget = null },
            onRename = { name ->
                renameBusy = true
                renameError = null
                viewModel.renameRoom(room.id, name) { _, error ->
                    renameBusy = false
                    if (error == null) {
                        renameTarget = null
                    } else {
                        renameError = error
                    }
                }
            },
        )
    }

    passwordTarget?.let { room ->
        RoomPasswordDialog(
            roomName = room.name,
            busy = passwordBusy,
            error = passwordError,
            onDismiss = { if (!passwordBusy) passwordTarget = null },
            onSave = { password ->
                passwordBusy = true
                passwordError = null
                viewModel.setRoomPassword(room.id, password) { _, error ->
                    passwordBusy = false
                    if (error == null) {
                        passwordTarget = null
                    } else {
                        passwordError = error
                    }
                }
            },
        )
    }

    deleteTarget?.let { room ->
        DeleteRoomDialog(
            roomName = room.name,
            busy = deleteBusy,
            error = deleteError,
            onDismiss = { if (!deleteBusy) deleteTarget = null },
            onDelete = {
                deleteBusy = true
                deleteError = null
                viewModel.deleteRoom(room.id) { error ->
                    deleteBusy = false
                    if (error == null) {
                        deleteTarget = null
                        if (roomPlayback.activeRoomId == room.id) {
                            onLeaveRoom()
                        }
                    } else {
                        deleteError = error
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RoomsContent(
    state: RoomsUiState,
    roomPlayback: RoomPlaybackUiState,
    onRefresh: () -> Unit,
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
    onSignOut: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onOpenRoom: (RoomSummary) -> Unit,
    onCopyRoomId: (String) -> Unit,
    onRenameRoom: (RoomSummary) -> Unit,
    onSetRoomPassword: (RoomSummary) -> Unit,
    onDeleteRoom: (RoomSummary) -> Unit,
    onReturnToActiveRoom: () -> Unit,
    onLeaveActiveRoom: () -> Unit,
    headerMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = when {
        state.session == null -> RoomsStage.SignedOut
        state.validating && !state.roomsLoaded -> RoomsStage.Validating
        else -> RoomsStage.SignedIn
    }
    val motionScheme = MaterialTheme.motionScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        RoomsHeader(
            showRefresh = state.session != null,
            refreshEnabled = stage == RoomsStage.SignedIn &&
                !state.refreshing && !state.roomsLoading,
            onRefresh = onRefresh,
            headerMenu = headerMenu,
        )
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                    fadeOut(motionScheme.defaultEffectsSpec())
            },
            label = "roomsStage",
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { currentStage ->
            when (currentStage) {
                RoomsStage.SignedOut -> SignedOutContent(
                    onSignIn = onSignIn,
                    onRegister = onRegister,
                )
                RoomsStage.Validating -> ValidatingContent()
                RoomsStage.SignedIn -> SignedInRoomsContent(
                    state = state,
                    roomPlayback = roomPlayback,
                    onRefresh = onRefresh,
                    onSignOut = onSignOut,
                    onCreateRoom = onCreateRoom,
                    onJoinRoom = onJoinRoom,
                    onOpenRoom = onOpenRoom,
                    onCopyRoomId = onCopyRoomId,
                    onRenameRoom = onRenameRoom,
                    onSetRoomPassword = onSetRoomPassword,
                    onDeleteRoom = onDeleteRoom,
                    onReturnToActiveRoom = onReturnToActiveRoom,
                    onLeaveActiveRoom = onLeaveActiveRoom,
                )
            }
        }
    }
}

@Composable
private fun RoomsHeader(
    showRefresh: Boolean,
    refreshEnabled: Boolean,
    onRefresh: () -> Unit,
    headerMenu: @Composable () -> Unit,
) {
    val headerColor = MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .headerCurveBackground(headerColor),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                headerMenu()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.rooms_title),
                        style = MaterialTheme.typography.displaySmallEmphasized,
                        modifier = Modifier.weight(1f),
                    )
                    if (showRefresh) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = refreshEnabled,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.rooms_refresh),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedOutContent(
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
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
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.rooms_signed_out_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.rooms_signed_out_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onSignIn,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.rooms_sign_in),
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
            onClick = onRegister,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.rooms_create_account),
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ValidatingContent() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LoadingIndicator(modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.rooms_checking_session),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SignedInRoomsContent(
    state: RoomsUiState,
    roomPlayback: RoomPlaybackUiState,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onOpenRoom: (RoomSummary) -> Unit,
    onCopyRoomId: (String) -> Unit,
    onRenameRoom: (RoomSummary) -> Unit,
    onSetRoomPassword: (RoomSummary) -> Unit,
    onDeleteRoom: (RoomSummary) -> Unit,
    onReturnToActiveRoom: () -> Unit,
    onLeaveActiveRoom: () -> Unit,
) {
    val pullToRefreshState = rememberPullToRefreshState()
    val session = state.session ?: return
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullToRefreshState,
                isRefreshing = state.refreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
    ) {
        when {
            state.roomsLoading && !state.roomsLoaded -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LoadingIndicator(modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.rooms_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.roomsError != null && state.rooms.isEmpty() -> RoomsErrorState(
                error = state.roomsError,
                onRetry = onRefresh,
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 4.dp,
                    bottom = 128.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "account") {
                    AccountRow(user = session.user, onSignOut = onSignOut)
                }
                item(key = "actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onCreateRoom,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.rooms_create_room),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                            )
                        }
                        FilledTonalButton(
                            onClick = onJoinRoom,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.rooms_join_room),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                            )
                        }
                    }
                }
                val activeRoomId = roomPlayback.activeRoomId
                if (roomPlayback.isLiveRoomAttached && activeRoomId != null) {
                    item(key = "active_room") {
                        ActiveRoomCard(
                            roomId = activeRoomId,
                            roomName = roomPlayback.roomName ?: activeRoomId,
                            onReturn = onReturnToActiveRoom,
                            onLeave = onLeaveActiveRoom,
                        )
                    }
                }
                state.roomsError?.let { error ->
                    item(key = "inline_error") {
                        InlineRoomsError(error = error, onRetry = onRefresh)
                    }
                }
                if (state.rooms.isEmpty() && state.roomsLoaded) {
                    item(key = "empty") {
                        RoomsEmptyState()
                    }
                } else {
                    items(
                        items = state.rooms,
                        key = { it.id },
                    ) { room ->
                        RoomsRoomCard(
                            room = room,
                            onOpen = { onOpenRoom(room) },
                            onCopyRoomId = { onCopyRoomId(room.id) },
                            onRename = { onRenameRoom(room) },
                            onSetPassword = { onSetRoomPassword(room) },
                            onDelete = { onDeleteRoom(room) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(
    user: User,
    onSignOut: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.rooms_signed_in_as, user.username),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onSignOut,
                shape = CircleShape,
            ) {
                Text(
                    text = stringResource(R.string.rooms_sign_out),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

@Composable
private fun ActiveRoomCard(
    roomId: String,
    roomName: String,
    onReturn: () -> Unit,
    onLeave: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.rooms_active_room_title),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        text = roomName,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.rooms_id_subtitle, roomId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = onReturn,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.rooms_return_to_room),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
                FilledTonalButton(
                    onClick = onLeave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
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
private fun RoomsRoomCard(
    room: RoomSummary,
    onOpen: () -> Unit,
    onCopyRoomId: () -> Unit,
    onRename: () -> Unit,
    onSetPassword: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = room.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (room.hasPassword) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.rooms_password_protected),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = room.id,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(
                            onClick = onCopyRoomId,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.rooms_copy_id),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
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
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rooms_rename_room)) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (room.hasPassword) {
                                            R.string.rooms_remove_password
                                        } else {
                                            R.string.rooms_set_password
                                        },
                                    ),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onSetPassword()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rooms_delete_room)) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.rooms_queue_count,
                        room.queueCount,
                        room.queueCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (room.isLive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (room.isLive) {
                        pluralStringResource(
                            R.plurals.rooms_live_members,
                            room.liveMembers,
                            room.liveMembers,
                        )
                    } else {
                        stringResource(R.string.rooms_offline)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (room.isLive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (room.hasPassword) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.rooms_password_protected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomsEmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.rooms_empty_title),
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.rooms_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RoomsErrorState(
    error: ApiError,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(80.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.rooms_error_title),
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = apiErrorText(error).orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        FilledTonalButton(onClick = onRetry, shape = CircleShape) {
            Text(
                text = stringResource(R.string.action_retry),
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}

@Composable
private fun InlineRoomsError(
    error: ApiError,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = apiErrorText(error).orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onRetry, shape = CircleShape) {
                Text(
                    text = stringResource(R.string.action_retry),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 820, showBackground = true)
@Composable
private fun RoomsPreview() {
    val room = RoomSummary(
        id = "ABC123",
        name = "Chill room",
        ownerId = 1L,
        ownerUsername = "alice",
        hasPassword = true,
        queueCount = 3,
        createdAt = "2026-12-30T10:00:00Z",
        updatedAt = "2026-12-30T10:00:00Z",
        isLive = true,
        liveMembers = 2,
    )
    HarmonaTheme {
        RoomsContent(
            state = RoomsUiState(
                session = AuthSession("token", User(1L, "alice")),
                rooms = listOf(room),
                roomsLoaded = true,
            ),
            roomPlayback = RoomPlaybackUiState(),
            onRefresh = {},
            onSignIn = {},
            onRegister = {},
            onSignOut = {},
            onCreateRoom = {},
            onJoinRoom = {},
            onOpenRoom = {},
            onCopyRoomId = {},
            onRenameRoom = {},
            onSetRoomPassword = {},
            onDeleteRoom = {},
            onReturnToActiveRoom = {},
            onLeaveActiveRoom = {},
            headerMenu = {},
        )
    }
}

@Preview(widthDp = 390, heightDp = 820, showBackground = true)
@Composable
private fun RoomsSignedOutPreview() {
    HarmonaTheme {
        RoomsContent(
            state = RoomsUiState(),
            roomPlayback = RoomPlaybackUiState(),
            onRefresh = {},
            onSignIn = {},
            onRegister = {},
            onSignOut = {},
            onCreateRoom = {},
            onJoinRoom = {},
            onOpenRoom = {},
            onCopyRoomId = {},
            onRenameRoom = {},
            onSetRoomPassword = {},
            onDeleteRoom = {},
            onReturnToActiveRoom = {},
            onLeaveActiveRoom = {},
            headerMenu = {},
        )
    }
}
