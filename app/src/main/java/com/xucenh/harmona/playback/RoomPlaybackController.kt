package com.xucenh.harmona.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.xucenh.harmona.diagnostics.AppLog
import com.xucenh.harmona.rooms.AuthSessionStore
import com.xucenh.harmona.rooms.HarmonaApi
import com.xucenh.harmona.rooms.RoomConnectionState
import com.xucenh.harmona.rooms.RoomErrorKind
import com.xucenh.harmona.rooms.RoomEvent
import com.xucenh.harmona.rooms.RoomFailure
import com.xucenh.harmona.rooms.RoomJson
import com.xucenh.harmona.rooms.RoomPlaybackUiState
import com.xucenh.harmona.rooms.RoomStateSnapshot
import com.xucenh.harmona.rooms.RoomSyncState
import com.xucenh.harmona.rooms.RoomTrack
import com.xucenh.harmona.rooms.applyRoomSnapshot
import com.xucenh.harmona.rooms.driftSettleUntilMs
import com.xucenh.harmona.rooms.planRoomApply
import com.xucenh.harmona.rooms.shouldCorrectDrift
import com.xucenh.harmona.rooms.targetPositionMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

private data class LocalPlaybackState(
    val items: List<MediaItem>,
    val currentIndex: Int,
    val positionMs: Long,
    val repeatMode: Int,
    val shuffleModeEnabled: Boolean,
)

@androidx.annotation.OptIn(UnstableApi::class)
internal class RoomPlaybackController(
    private val player: ExoPlayer,
    private val store: RoomPlaybackStore,
    private val authStore: AuthSessionStore,
    baseUrl: String,
    private val okHttpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val trackCache: RoomTrackCache,
    private val onPlayerUpdated: () -> Unit,
) {
    private val api = HarmonaApi(baseUrl, okHttpClient)
    private var syncState = RoomSyncState()
    private var activeRoomId: String? = null
    private var activeRoomName: String? = null
    private var webSocket: WebSocket? = null
    private var connectGeneration = 0L
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var monitorJob: Job? = null
    private var savedLocal: LocalPlaybackState? = null
    private var previousPlaying: Boolean? = null
    private var roomToken: String? = null
    private var monitorSettleUntilMs = 0L
    @Volatile
    private var roomMode = false

    fun isRoomModeActive(): Boolean = roomMode

    fun join(roomId: String, roomName: String) {
        val attached = activeRoomId == roomId && roomMode &&
            store.current.connection in ACTIVE_CONNECTIONS
        if (attached) {
            if (activeRoomName != roomName) {
                activeRoomName = roomName
                val current = store.current
                store.set(current.copy(roomName = roomName))
            }
            return
        }
        AppLog.info("Room", "Joining room $roomId ($roomName)")
        val switchingActiveRoom = roomMode
        if (activeRoomId != null) {
            cleanupConnection(sendLeave = switchingActiveRoom || activeRoomId != roomId)
            if (!switchingActiveRoom && savedLocal != null) {
                restoreLocal()
            }
        }
        activeRoomId = roomId
        activeRoomName = roomName
        syncState = RoomSyncState()
        monitorSettleUntilMs = 0L
        previousPlaying = null
        reconnectAttempt = 0
        val token = authStore.session.value?.token
        roomToken = token
        if (token.isNullOrEmpty()) {
            if (roomMode) restoreLocal()
            activeRoomId = null
            activeRoomName = null
            store.set(RoomPlaybackUiState())
            AppLog.warn("Room", "Cannot join room $roomId without a signed-in session")
            return
        }
        if (!roomMode) {
            captureLocal()
            roomMode = true
        }
        try {
            player.repeatMode = Player.REPEAT_MODE_OFF
            player.shuffleModeEnabled = false
            player.stop()
            player.clearMediaItems()
            player.pause()
        } catch (e: Exception) {
            AppLog.error("Room", "Failed to clear local audio before joining room $roomId", e)
        }
        publish(RoomConnectionState.Connecting, snapshot = null, attempt = 0)
        startMonitor()
        connectSocket(token)
    }

    fun leave() {
        val hadRoom = activeRoomId != null || roomMode || savedLocal != null
        cleanupConnection(sendLeave = hadRoom && roomMode)
        if (roomMode || savedLocal != null) restoreLocal()
        activeRoomId = null
        activeRoomName = null
        roomToken = null
        syncState = RoomSyncState()
        monitorSettleUntilMs = 0L
        previousPlaying = null
        reconnectAttempt = 0
        if (hadRoom) {
            AppLog.info("Room", "Left room")
        }
        store.set(RoomPlaybackUiState())
    }

    fun sendEvent(event: RoomEvent) {
        val socket = webSocket
        if (socket == null) {
            AppLog.warn("Room", "Dropped ${event.javaClass.simpleName}: socket not connected")
            return
        }
        if (!socket.send(RoomJson.eventBody(event))) {
            AppLog.warn("Room", "Failed to send ${event.javaClass.simpleName} to room socket")
        }
    }

    fun close() {
        cleanupConnection(sendLeave = activeRoomId != null && roomMode)
        roomMode = false
        savedLocal = null
        activeRoomId = null
        activeRoomName = null
        roomToken = null
        syncState = RoomSyncState()
        previousPlaying = null
        reconnectAttempt = 0
        store.set(RoomPlaybackUiState())
    }

    private fun captureLocal() {
        if (savedLocal != null) return
        val count = player.mediaItemCount
        val items = ArrayList<MediaItem>(count)
        for (index in 0 until count) {
            items += player.getMediaItemAt(index)
        }
        savedLocal = LocalPlaybackState(
            items = items,
            currentIndex = player.currentMediaItemIndex,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            repeatMode = player.repeatMode,
            shuffleModeEnabled = player.shuffleModeEnabled,
        )
    }

    private fun restoreLocal() {
        val wasRoomMode = roomMode
        roomMode = false
        val saved = savedLocal
        savedLocal = null
        if (!wasRoomMode && saved == null) return
        previousPlaying = null
        try {
            if (saved != null && saved.items.isNotEmpty() && saved.currentIndex in saved.items.indices) {
                player.repeatMode = saved.repeatMode
                player.shuffleModeEnabled = saved.shuffleModeEnabled
                player.setMediaItems(
                    saved.items,
                    saved.currentIndex,
                    saved.positionMs.coerceAtLeast(0L),
                )
                player.prepare()
                player.pause()
            } else {
                player.stop()
                player.clearMediaItems()
            }
        } catch (e: Exception) {
            AppLog.error("Room", "Failed to restore local playback", e)
        }
        onPlayerUpdated()
    }

    private fun connectSocket(token: String) {
        val roomId = activeRoomId ?: return
        val generation = ++connectGeneration
        val request = api.roomWebSocketRequest(roomId, token)
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    if (isCurrent(generation)) {
                        AppLog.info("Room", "Room socket connected for $roomId")
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    if (isCurrent(generation)) handleMessage(text)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    if (isCurrent(generation)) handleSocketClosed(code, reason)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val status = response?.code
                runCatching { response?.close() }
                scope.launch {
                    if (isCurrent(generation)) handleSocketFailure(status, t)
                }
            }
        }
        webSocket = okHttpClient.newWebSocket(request, listener)
        publish(
            connection = if (reconnectAttempt > 0) {
                RoomConnectionState.Reconnecting
            } else {
                RoomConnectionState.Connecting
            },
            snapshot = syncState.snapshot,
            attempt = reconnectAttempt,
        )
    }

    private fun isCurrent(generation: Long): Boolean =
        generation == connectGeneration && roomMode && activeRoomId != null

    private fun handleMessage(text: String) {
        val snapshot = RoomJson.parseSyncSnapshot(text) ?: return
        if (snapshot.closed) {
            AppLog.info("Room", "Room ${activeRoomId ?: "?"} closed by server")
            failTerminal(RoomErrorKind.Closed)
            return
        }
        val now = System.currentTimeMillis()
        syncState = applyRoomSnapshot(syncState, snapshot, now)
        reconnectAttempt = 0
        try {
            applySnapshot(snapshot, now)
        } catch (e: Exception) {
            AppLog.error("Room", "Failed to apply room snapshot", e)
        }
        publish(
            connection = RoomConnectionState.Live,
            snapshot = syncState.snapshot,
            attempt = 0,
        )
    }

    private fun applySnapshot(snapshot: RoomStateSnapshot, nowMs: Long) {
        val currentTrackId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val currentPosition = if (player.currentMediaItem != null) {
            player.currentPosition.coerceAtLeast(0L)
        } else {
            0L
        }
        val plan = planRoomApply(
            currentTrackId = currentTrackId,
            currentPositionMs = currentPosition,
            previousPlaying = previousPlaying,
            snapshot = snapshot,
            localNowMs = nowMs,
            skewMs = syncState.skewMs,
        )
        val track = plan.track
        if (track == null) {
            trackCache.cancelAll(deletePartials = true)
            if (player.mediaItemCount > 0 || player.playbackState != Player.STATE_IDLE) {
                player.stop()
                player.clearMediaItems()
            }
            previousPlaying = false
            onPlayerUpdated()
            return
        }
        val targetPosition = plan.targetPositionMs.coerceAtLeast(0L)
        val sameTrack = player.currentMediaItem?.mediaId == track.id.toString()
        var restartedPlayback = false
        if (!sameTrack) {
            player.setMediaSource(roomMediaSource(track), targetPosition)
            player.prepare()
            if (plan.playing) player.play() else player.pause()
            restartedPlayback = true
        } else {
            when (player.playbackState) {
                Player.STATE_IDLE -> {
                    player.seekTo(targetPosition)
                    player.prepare()
                    restartedPlayback = true
                }
                Player.STATE_ENDED -> {
                    if (plan.seekRequired || plan.playing) player.seekTo(targetPosition)
                    player.prepare()
                    restartedPlayback = true
                }
                else -> {
                    if (plan.seekRequired) {
                        player.seekTo(targetPosition)
                        restartedPlayback = true
                    }
                }
            }
            if (plan.playing) player.play() else player.pause()
        }
        if (restartedPlayback) monitorSettleUntilMs = driftSettleUntilMs(nowMs)
        prefetchUpNext(snapshot, track.id)
        previousPlaying = plan.playing
        onPlayerUpdated()
    }

    private fun roomMediaSource(track: RoomTrack): MediaSource {
        val handle = trackCache.preparePlayback(track.id, api.audioUrl(track.id))
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .build()
        val item = MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.fromFile(handle.playbackFile))
            .setMediaMetadata(metadata)
            .build()
        val dataSourceFactory = GrowingFileDataSource.Factory(handle) {
            trackCache.onPrefetchUnderrun(track.id)
        }
        return ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
    }

    private fun prefetchUpNext(snapshot: RoomStateSnapshot, currentTrackId: Long) {
        val next = snapshot.queue.getOrNull(snapshot.index + 1)
        if (next != null && next.id != currentTrackId) {
            trackCache.prefetch(next.id, api.audioUrl(next.id))
        } else {
            trackCache.cancelPrefetch(deletePartials = true)
        }
    }

    private fun startMonitor() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive && roomMode) {
                delay(DRIFT_TICK_MS)
                if (!roomMode) break
                val snapshot = syncState.snapshot ?: continue
                val playback = snapshot.playback ?: continue
                val track = playback.track ?: continue
                if (player.currentMediaItem?.mediaId != track.id.toString()) continue
                val now = System.currentTimeMillis()
                val target = targetPositionMs(snapshot, now, syncState.skewMs)
                try {
                    when (player.playbackState) {
                        Player.STATE_IDLE, Player.STATE_ENDED -> {
                            if (player.playbackState == Player.STATE_ENDED || playback.playing) {
                                player.seekTo(target)
                            }
                            player.prepare()
                            if (playback.playing) player.play() else player.pause()
                            monitorSettleUntilMs = driftSettleUntilMs(now)
                        }
                        else -> {
                            if (shouldCorrectDrift(
                                    currentPositionMs = player.currentPosition,
                                    targetPositionMs = target,
                                    nowMs = now,
                                    settleUntilMs = monitorSettleUntilMs,
                                )
                            ) {
                                AppLog.info(
                                    "Room",
                                    "Correcting room drift: local=${player.currentPosition}ms " +
                                        "target=${target}ms",
                                )
                                player.seekTo(target)
                                monitorSettleUntilMs = driftSettleUntilMs(now)
                            }
                        }
                    }
                } catch (e: Exception) {
                    AppLog.error("Room", "Failed to correct room playback drift", e)
                }
            }
        }
    }

    private fun handleSocketFailure(status: Int?, throwable: Throwable?) {
        webSocket = null
        connectGeneration += 1
        when {
            status == 401 -> {
                AppLog.warn("Room", "Room socket unauthorized", throwable)
                handleUnauthorized()
            }
            status == 403 -> {
                AppLog.warn("Room", "Room socket locked", throwable)
                failTerminal(RoomErrorKind.Locked, "HTTP 403")
            }
            status == 404 -> {
                AppLog.warn("Room", "Room socket room not found", throwable)
                failTerminal(RoomErrorKind.NotFound, "HTTP 404")
            }
            status == 409 -> {
                AppLog.warn("Room", "Room socket room closed", throwable)
                failTerminal(RoomErrorKind.Closed, "HTTP 409")
            }
            status != null && status !in 500..599 -> {
                AppLog.warn("Room", "Room socket rejected with HTTP $status", throwable)
                failTerminal(RoomErrorKind.Unknown, "HTTP $status")
            }
            else -> {
                AppLog.warn("Room", "Room socket disconnected", throwable)
                scheduleReconnect()
            }
        }
    }

    private fun handleSocketClosed(code: Int, reason: String) {
        webSocket = null
        connectGeneration += 1
        if (reason.contains("room closed", ignoreCase = true)) {
            AppLog.info("Room", "Room $activeRoomId closed by server (code=$code)")
            failTerminal(RoomErrorKind.Closed)
        } else {
            AppLog.warn("Room", "Room socket closed (code=$code, reason=$reason)")
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        if (!roomMode || activeRoomId == null) return
        reconnectAttempt += 1
        val exponent = (reconnectAttempt - 1).coerceIn(0, 4)
        val delayMs = minOf(RECONNECT_BASE_DELAY_MS shl exponent, RECONNECT_MAX_DELAY_MS)
        AppLog.info(
            "Room",
            "Reconnecting to room $activeRoomId in ${delayMs}ms (attempt=$reconnectAttempt)",
        )
        publish(
            connection = RoomConnectionState.Reconnecting,
            snapshot = syncState.snapshot,
            attempt = reconnectAttempt,
        )
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!roomMode || activeRoomId == null) return@launch
            val token = authStore.session.value?.token
            if (token.isNullOrEmpty()) {
                handleUnauthorized()
            } else {
                roomToken = token
                connectSocket(token)
            }
        }
    }

    private fun handleUnauthorized() {
        val token = roomToken
        if (token != null) authStore.clearIfToken(token) else authStore.clear()
        cleanupConnection(sendLeave = false)
        restoreLocal()
        activeRoomId = null
        activeRoomName = null
        roomToken = null
        syncState = RoomSyncState()
        previousPlaying = null
        reconnectAttempt = 0
        store.set(RoomPlaybackUiState())
    }

    private fun failTerminal(kind: RoomErrorKind, detail: String? = null) {
        cleanupConnection(sendLeave = false)
        val roomId = activeRoomId
        val roomName = activeRoomName
        restoreLocal()
        syncState = RoomSyncState()
        previousPlaying = null
        reconnectAttempt = 0
        roomToken = null
        store.set(
            RoomPlaybackUiState(
                activeRoomId = roomId,
                roomName = roomName,
                connection = RoomConnectionState.Failed,
                failure = RoomFailure(kind, detail),
                ownsPlayer = false,
            ),
        )
    }

    private fun cleanupConnection(sendLeave: Boolean) {
        reconnectJob?.cancel()
        reconnectJob = null
        monitorJob?.cancel()
        monitorJob = null
        connectGeneration += 1
        val socket = webSocket
        webSocket = null
        if (socket != null) {
            runCatching {
                if (sendLeave) socket.send(RoomJson.eventBody(RoomEvent.Leave))
            }
            runCatching {
                socket.close(1000, if (sendLeave) "left room" else null)
            }
        }
        trackCache.cancelAll(deletePartials = true)
    }

    private fun publish(
        connection: RoomConnectionState,
        snapshot: RoomStateSnapshot?,
        failure: RoomFailure? = null,
        attempt: Int = reconnectAttempt,
    ) {
        store.set(
            RoomPlaybackUiState(
                activeRoomId = activeRoomId,
                roomName = activeRoomName,
                connection = connection,
                failure = failure,
                reconnectAttempt = attempt,
                snapshot = snapshot,
                skewMs = syncState.skewMs,
                ownsPlayer = roomMode,
            ),
        )
    }

    private companion object {
        const val DRIFT_TICK_MS = 1_000L
        const val RECONNECT_BASE_DELAY_MS = 1_000L
        const val RECONNECT_MAX_DELAY_MS = 15_000L
        val ACTIVE_CONNECTIONS = setOf(
            RoomConnectionState.Connecting,
            RoomConnectionState.Live,
            RoomConnectionState.Reconnecting,
        )
    }
}
