package com.xucenh.harmona.rooms

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xucenh.harmona.HarmonaApplication
import com.xucenh.harmona.diagnostics.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LiveRoomTarget(
    val summary: RoomSummary,
    val isOwner: Boolean,
)

data class RoomsUiState(
    val session: AuthSession? = null,
    val validating: Boolean = false,
    val roomsLoading: Boolean = false,
    val refreshing: Boolean = false,
    val rooms: List<RoomSummary> = emptyList(),
    val roomsLoaded: Boolean = false,
    val roomsError: ApiError? = null,
    val liveRoom: LiveRoomTarget? = null,
    val liveRoomVisible: Boolean = false,
)

class RoomsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HarmonaApplication
    private val api = app.api
    private val authStore = app.authStore
    private val _state = MutableStateFlow(RoomsUiState(session = authStore.session.value))
    val state: StateFlow<RoomsUiState> = _state.asStateFlow()
    private var roomsJob: Job? = null

    init {
        launchGuarded {
            authStore.session.collect { session ->
                if (session == null) {
                    _state.update {
                        RoomsUiState(session = null)
                    }
                } else {
                    _state.update { it.copy(session = session) }
                }
            }
        }
        authStore.session.value?.let(::validateSession)
    }

    fun refreshRooms() {
        val session = _state.value.session ?: return
        roomsJob?.cancel()
        roomsJob = launchGuarded {
            val hasData = _state.value.roomsLoaded
            _state.update {
                it.copy(
                    roomsLoading = !hasData,
                    refreshing = hasData,
                    roomsError = null,
                )
            }
            when (val result = api.listRooms(session.token)) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        val rooms = result.value
                        val live = state.liveRoom?.let { target ->
                            rooms.firstOrNull { it.id == target.summary.id }
                                ?.let { target.copy(summary = it) }
                                ?: target
                        }
                        state.copy(
                            rooms = rooms,
                            roomsLoaded = true,
                            roomsLoading = false,
                            refreshing = false,
                            roomsError = null,
                            liveRoom = live,
                        )
                    }
                }
                is ApiResult.Failure -> {
                    if (result.error.status == 401) {
                        handleUnauthorized(session.token)
                    } else {
                        _state.update {
                            it.copy(
                                roomsLoading = false,
                                refreshing = false,
                                roomsError = result.error,
                            )
                        }
                    }
                }
            }
        }
    }

    fun login(username: String, password: String, onResult: (ApiError?) -> Unit) {
        RoomValidation.validateLogin(username, password)?.let { error ->
            onResult(ApiError(validation = error))
            return
        }
        launchGuarded {
            onResult(completeAuth(api.login(username, password)))
        }
    }

    fun register(username: String, password: String, onResult: (ApiError?) -> Unit) {
        RoomValidation.validateRegistration(username, password)?.let { error ->
            onResult(ApiError(validation = error))
            return
        }
        launchGuarded {
            onResult(completeAuth(api.register(username, password)))
        }
    }

    private suspend fun completeAuth(result: ApiResult<AuthSession>): ApiError? = when (result) {
        is ApiResult.Success -> {
            val session = result.value
            authStore.save(session)
            _state.update {
                it.copy(
                    session = session,
                    liveRoom = null,
                    liveRoomVisible = false,
                )
            }
            refreshRooms()
            null
        }
        is ApiResult.Failure -> result.error
    }

    fun logout() {
        val session = _state.value.session
        authStore.clear()
        _state.value = RoomsUiState()
        roomsJob?.cancel()
        if (session != null) {
            launchGuarded {
                api.logout(session.token)
            }
        }
    }

    fun createRoom(
        name: String,
        password: String,
        onResult: (RoomSummary?, ApiError?) -> Unit,
    ) {
        val session = _state.value.session ?: return onResult(null, sessionError())
        val trimmed = name.trim()
        RoomValidation.validateRoomName(trimmed)?.let {
            onResult(null, ApiError(validation = it))
            return
        }
        RoomValidation.validateRoomPassword(password)?.let {
            onResult(null, ApiError(validation = it))
            return
        }
        launchGuarded {
            when (val result = api.createRoom(session.token, trimmed, password)) {
                is ApiResult.Success -> {
                    val room = result.value
                    _state.update { state ->
                        state.copy(
                            rooms = listOf(room) + state.rooms.filterNot { it.id == room.id },
                            roomsLoaded = true,
                            roomsError = null,
                        )
                    }
                    onResult(room, null)
                }
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(null, result.error)
                }
            }
        }
    }

    fun lookupRoom(roomId: String, onResult: (RoomSummary?, ApiError?) -> Unit) {
        val session = _state.value.session ?: return onResult(null, sessionError())
        val id = roomId.trim()
        RoomValidation.validateRoomId(id)?.let {
            onResult(null, ApiError(validation = it))
            return
        }
        launchGuarded {
            when (val result = api.getRoom(session.token, id)) {
                is ApiResult.Success -> onResult(result.value, null)
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(null, result.error)
                }
            }
        }
    }

    fun unlockRoom(roomId: String, password: String, onResult: (ApiError?) -> Unit) {
        val session = _state.value.session ?: return onResult(sessionError())
        launchGuarded {
            when (val result = api.unlockRoom(session.token, roomId, password)) {
                is ApiResult.Success -> onResult(null)
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(result.error)
                }
            }
        }
    }

    fun renameRoom(
        roomId: String,
        name: String,
        onResult: (RoomSummary?, ApiError?) -> Unit,
    ) {
        val session = _state.value.session ?: return onResult(null, sessionError())
        val trimmed = name.trim()
        RoomValidation.validateRoomName(trimmed)?.let {
            onResult(null, ApiError(validation = it))
            return
        }
        launchGuarded {
            when (val result = api.renameRoom(session.token, roomId, trimmed)) {
                is ApiResult.Success -> {
                    applyRoomSummary(result.value)
                    onResult(result.value, null)
                }
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(null, result.error)
                }
            }
        }
    }

    fun setRoomPassword(
        roomId: String,
        password: String,
        onResult: (RoomSummary?, ApiError?) -> Unit,
    ) {
        val session = _state.value.session ?: return onResult(null, sessionError())
        RoomValidation.validateRoomPassword(password)?.let {
            onResult(null, ApiError(validation = it))
            return
        }
        launchGuarded {
            when (val result = api.setRoomPassword(session.token, roomId, password)) {
                is ApiResult.Success -> {
                    applyRoomSummary(result.value)
                    onResult(result.value, null)
                }
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(null, result.error)
                }
            }
        }
    }

    fun deleteRoom(roomId: String, onResult: (ApiError?) -> Unit) {
        val session = _state.value.session ?: return onResult(sessionError())
        launchGuarded {
            when (val result = api.deleteRoom(session.token, roomId)) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        state.copy(
                            rooms = state.rooms.filterNot { it.id == roomId },
                            liveRoom = state.liveRoom?.takeIf { it.summary.id != roomId },
                            liveRoomVisible = state.liveRoomVisible &&
                                state.liveRoom?.summary?.id != roomId,
                        )
                    }
                    onResult(null)
                }
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(result.error)
                }
            }
        }
    }

    fun searchRemote(
        query: String,
        onResult: (List<RemoteSearchResult>?, ApiError?) -> Unit,
    ) {
        val session = _state.value.session ?: return onResult(null, sessionError())
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            onResult(emptyList(), null)
            return
        }
        launchGuarded {
            when (val result = api.searchRemote(session.token, trimmed, limit = 10)) {
                is ApiResult.Success -> onResult(result.value, null)
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(null, result.error)
                }
            }
        }
    }

    fun importRemote(videoId: String, onResult: (RemoteTrackResult?, ApiError?) -> Unit) {
        val session = _state.value.session ?: return onResult(null, sessionError())
        launchGuarded {
            when (val result = api.importRemote(session.token, videoId)) {
                is ApiResult.Success -> onResult(result.value, null)
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onResult(null, result.error)
                }
            }
        }
    }

    fun openRoom(summary: RoomSummary) {
        val session = _state.value.session ?: return
        _state.update {
            it.copy(
                liveRoom = LiveRoomTarget(
                    summary = summary,
                    isOwner = summary.ownerId == session.user.id,
                ),
                liveRoomVisible = true,
            )
        }
    }

    fun showLiveRoom() {
        _state.update { state ->
            if (state.liveRoom != null) state.copy(liveRoomVisible = true) else state
        }
    }

    fun hideLiveRoom() {
        _state.update { it.copy(liveRoomVisible = false) }
    }

    fun closeLiveRoom() {
        _state.update { it.copy(liveRoom = null, liveRoomVisible = false) }
    }

    fun returnToActiveRoom(roomId: String, onError: (ApiError?) -> Unit = {}) {
        val existing = _state.value.liveRoom?.takeIf { it.summary.id == roomId }
        if (existing != null) {
            showLiveRoom()
            return
        }
        val own = _state.value.rooms.firstOrNull { it.id == roomId }
        if (own != null) {
            openRoom(own)
            return
        }
        val session = _state.value.session ?: return
        launchGuarded {
            when (val result = api.getRoom(session.token, roomId)) {
                is ApiResult.Success -> {
                    val summary = result.value
                    _state.update {
                        it.copy(
                            liveRoom = LiveRoomTarget(
                                summary = summary,
                                isOwner = summary.ownerId == session.user.id,
                            ),
                            liveRoomVisible = true,
                        )
                    }
                }
                is ApiResult.Failure -> {
                    handleAuthFailure(session.token, result.error)
                    onError(result.error)
                }
            }
        }
    }

    fun clearLiveAfterClosed() {
        _state.update { it.copy(liveRoom = null, liveRoomVisible = false) }
    }

    private fun applyRoomSummary(summary: RoomSummary) {
        _state.update { state ->
            val rooms = if (state.rooms.any { it.id == summary.id }) {
                state.rooms.map { if (it.id == summary.id) summary else it }
            } else {
                state.rooms
            }
            val live = state.liveRoom?.let { target ->
                if (target.summary.id == summary.id) target.copy(summary = summary) else target
            }
            state.copy(rooms = rooms, liveRoom = live)
        }
    }

    private fun validateSession(session: AuthSession) {
        _state.update { it.copy(validating = true) }
        launchGuarded {
            when (val result = api.me(session.token)) {
                is ApiResult.Success -> {
                    authStore.updateUser(result.value)
                    _state.update { it.copy(validating = false) }
                    refreshRooms()
                }
                is ApiResult.Failure -> {
                    if (result.error.status == 401) {
                        handleUnauthorized(session.token)
                    } else {
                        _state.update { it.copy(validating = false) }
                        refreshRooms()
                    }
                }
            }
        }
    }

    private fun handleAuthFailure(token: String, error: ApiError) {
        if (error.status == 401) {
            handleUnauthorized(token)
        }
    }

    private fun handleUnauthorized(token: String) {
        if (authStore.session.value?.token != token) return
        authStore.clear()
        _state.value = RoomsUiState()
        roomsJob?.cancel()
    }

    private fun sessionError(): ApiError = ApiError(status = 401)

    private fun launchGuarded(block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.error("Rooms", "Unexpected rooms failure", e)
        }
    }
}
