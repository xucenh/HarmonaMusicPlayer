package com.xucenh.harmona.rooms

data class User(
    val id: Long,
    val username: String,
)

data class AuthSession(
    val token: String,
    val user: User,
)

data class RoomSummary(
    val id: String,
    val name: String,
    val ownerId: Long,
    val ownerUsername: String,
    val hasPassword: Boolean,
    val queueCount: Int,
    val createdAt: String,
    val updatedAt: String,
    val isLive: Boolean,
    val liveMembers: Int,
)

data class RoomTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
)

data class RoomPlayback(
    val track: RoomTrack?,
    val positionMs: Long,
    val playing: Boolean,
)

data class RoomMember(
    val id: String,
    val name: String,
)

internal fun orderRoomMembers(
    members: List<RoomMember>,
    selfId: String?,
    ownerId: String?,
): List<RoomMember> = members.sortedWith(
    compareBy { member ->
        when {
            member.id == selfId -> 0
            member.id == ownerId -> 1
            else -> 2
        }
    },
)

data class RoomStateSnapshot(
    val type: String,
    val serverTime: Long,
    val playback: RoomPlayback?,
    val queue: List<RoomTrack>,
    val index: Int,
    val members: List<RoomMember>,
    val count: Int,
    val self: String?,
    val owner: String?,
    val closed: Boolean,
)

data class RemoteSearchResult(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Long,
    val thumbnailUrl: String,
)

data class RemoteTrackResult(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Long,
    val ytmId: String,
    val source: String,
    val expiresAt: String,
)

sealed interface RoomEvent {
    data object Play : RoomEvent
    data object Pause : RoomEvent
    data class Seek(val positionMs: Long) : RoomEvent
    data object Next : RoomEvent
    data object Prev : RoomEvent
    data class QueueJump(val index: Int) : RoomEvent
    data class QueueRemove(val index: Int) : RoomEvent
    data class QueueMove(val from: Int, val to: Int) : RoomEvent
    data class QueueAdd(val trackId: Long) : RoomEvent
    data object Leave : RoomEvent
}

sealed interface ValidationError {
    data object UsernameEmpty : ValidationError
    data object UsernameTooLong : ValidationError
    data object UsernameControlChars : ValidationError
    data object UsernameReserved : ValidationError
    data object PasswordEmpty : ValidationError
    data object PasswordTooShort : ValidationError
    data object PasswordTooLong : ValidationError
    data object RoomNameEmpty : ValidationError
    data object RoomNameTooLong : ValidationError
    data object RoomNameControlChars : ValidationError
    data object RoomPasswordOnlySpaces : ValidationError
    data object RoomPasswordTooShort : ValidationError
    data object RoomPasswordTooLong : ValidationError
    data object RoomIdEmpty : ValidationError
}

data class ApiError(
    val message: String? = null,
    val status: Int? = null,
    val retryAfterSeconds: Int? = null,
    val validation: ValidationError? = null,
    val isNetworkError: Boolean = false,
)

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

enum class RoomConnectionState {
    Idle,
    Connecting,
    Live,
    Reconnecting,
    Failed,
}

enum class RoomErrorKind {
    Unauthorized,
    Locked,
    NotFound,
    Closed,
    Network,
    Unknown,
}

data class RoomFailure(
    val kind: RoomErrorKind,
    val detail: String? = null,
)

data class RoomPlaybackUiState(
    val activeRoomId: String? = null,
    val roomName: String? = null,
    val connection: RoomConnectionState = RoomConnectionState.Idle,
    val failure: RoomFailure? = null,
    val reconnectAttempt: Int = 0,
    val snapshot: RoomStateSnapshot? = null,
    val skewMs: Long? = null,
    val ownsPlayer: Boolean = false,
) {
    val isLiveRoomAttached: Boolean
        get() = activeRoomId != null &&
            (connection == RoomConnectionState.Connecting ||
                connection == RoomConnectionState.Live ||
                connection == RoomConnectionState.Reconnecting)
}
