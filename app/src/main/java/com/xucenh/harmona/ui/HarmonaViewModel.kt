package com.xucenh.harmona.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.LikedSongsDatabase
import com.xucenh.harmona.data.LikedSongsRepository
import com.xucenh.harmona.data.MusicLibrary
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.PlaylistRepository
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.sortFor
import com.xucenh.harmona.playback.PlaybackService
import com.xucenh.harmona.playback.RepeatMode
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data object PermissionRequired : LibraryUiState
    data class Ready(val songs: List<Song>) : LibraryUiState
    data object Error : LibraryUiState
}

data class PlaybackUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val previousSongs: List<Song> = emptyList(),
    val nextSongs: List<Song> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.Off,
) {
    val previousSong: Song? get() = previousSongs.firstOrNull()
    val nextSong: Song? get() = nextSongs.firstOrNull()
}

data class TrackWindowState(
    val currentSong: Song? = null,
    val previousSongs: List<Song> = emptyList(),
    val nextSongs: List<Song> = emptyList(),
)

data class HarmonaUiState(
    val library: LibraryUiState = LibraryUiState.Loading,
    val sort: LibrarySort = LibrarySort(),
    val likedSongIds: Set<Long> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
)

class HarmonaViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(HarmonaUiState())
    val uiState: StateFlow<HarmonaUiState> = _uiState.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackUiState())
    val playback: StateFlow<PlaybackUiState> = _playback.asStateFlow()

    val trackWindow: StateFlow<TrackWindowState> = _playback
        .map { TrackWindowState(it.currentSong, it.previousSongs, it.nextSongs) }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            TrackWindowState(
                _playback.value.currentSong,
                _playback.value.previousSongs,
                _playback.value.nextSongs,
            ),
        )

    val isPlaying: StateFlow<Boolean> = _playback
        .map { it.isPlaying }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _playback.value.isPlaying)

    private val _currentSongId = MutableStateFlow<Long?>(null)
    val currentSongId: StateFlow<Long?> = _currentSongId.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val songsById = mutableMapOf<Long, Song>()
    private var allSongs: List<Song> = emptyList()
    private var controller: MediaController? = null
    private var connectJob: Job? = null
    private var pendingPlay: Pair<List<Song>, Int>? = null
    private var pendingShufflePlay: List<Song>? = null
    private var libraryJob: Job? = null
    private var cachedAdjacentSongId: Long? = null
    private var cachedAdjacentShuffle: Boolean? = null
    private var cachedAdjacentRepeat: Int? = null
    private var cachedPreviousSongs: List<Song> = emptyList()
    private var cachedNextSongs: List<Song> = emptyList()
    private val database = LikedSongsDatabase.getInstance(application)
    private val likedSongsRepository = LikedSongsRepository(database.likedSongsDao())
    private val playlistRepository = PlaylistRepository(database.playlistDao())

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player is MediaController && !player.isConnected) return
            updatePlaybackState(player)
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            if (this@HarmonaViewModel.controller !== controller) return
            this@HarmonaViewModel.controller = null
            controller.removeListener(playerListener)
            controller.release()
            ensurePlaybackConnection()
        }
    }

    init {
        ensurePlaybackConnection()
        refreshLibrary()
        viewModelScope.launch {
            likedSongsRepository.likedSongIds.collect { likedIds ->
                _uiState.update { it.copy(likedSongIds = likedIds) }
            }
        }
        viewModelScope.launch {
            playlistRepository.playlists.collect { playlists ->
                _uiState.update { it.copy(playlists = playlists) }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                controller?.takeIf { it.isConnected }?.let {
                    if (it.isPlaying) updatePlaybackState(it, refreshQueue = false)
                }
                delay(POSITION_POLL_MS)
            }
        }
    }

    fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(getApplication(), permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun onResume() {
        ensurePlaybackConnection()
        if (!hasAudioPermission() || _uiState.value.library is LibraryUiState.PermissionRequired) {
            refreshLibrary()
        }
    }

    fun refreshLibrary() {
        if (!hasAudioPermission()) {
            _uiState.update { it.copy(library = LibraryUiState.PermissionRequired) }
            return
        }
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            if (_uiState.value.library !is LibraryUiState.Ready) {
                _uiState.update { it.copy(library = LibraryUiState.Loading) }
            }
            val result = try {
                Result.success(MusicLibrary.load(getApplication()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            result.fold(
                onSuccess = { songs ->
                    allSongs = songs
                    songsById.clear()
                    songs.forEach { songsById[it.id] = it }
                    _uiState.update { state ->
                        state.copy(library = LibraryUiState.Ready(songs.sortFor(state.sort)))
                    }
                    controller?.takeIf { it.isConnected }?.let(::updatePlaybackState)
                },
                onFailure = {
                    _uiState.update { it.copy(library = LibraryUiState.Error) }
                },
            )
        }
    }

    fun selectSort(field: SortField) {
        _uiState.update { state ->
            val sort = state.sort.select(field)
            val library = (state.library as? LibraryUiState.Ready)
                ?.let { it.copy(songs = allSongs.sortFor(sort)) }
                ?: state.library
            state.copy(sort = sort, library = library)
        }
    }

    fun play(songs: List<Song>, index: Int) {
        if (index !in songs.indices) return
        val player = activeController()
        if (player == null) {
            pendingShufflePlay = null
            pendingPlay = songs to index
            return
        }
        playNow(player, songs, index)
    }

    private fun playNow(player: Player, songs: List<Song>, index: Int) {
        player.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
        player.prepare()
        player.play()
    }

    fun shufflePlay(songs: List<Song>) {
        if (songs.isEmpty()) return
        val player = activeController()
        if (player == null) {
            pendingPlay = null
            pendingShufflePlay = songs
            return
        }
        startShufflePlay(player, songs)
    }

    private fun startShufflePlay(player: Player, songs: List<Song>) {
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val candidates = if (songs.size > 1 && currentId != null) {
            songs.filter { it.id != currentId }
        } else {
            songs
        }
        val index = songs.indexOf(candidates.random())
        player.shuffleModeEnabled = true
        player.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
        player.seekTo(index, 0L)
        player.prepare()
        player.play()
    }

    fun togglePlayPause() {
        val player = activeController() ?: return
        when {
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0L)
                player.play()
            }
            player.isPlaying || player.playWhenReady -> player.pause()
            else -> player.play()
        }
    }

    fun toggleShuffle() {
        val player = activeController() ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val player = activeController() ?: return
        player.repeatMode = RepeatMode.fromPlayerMode(player.repeatMode).next().toPlayerMode()
    }

    fun toggleLike(songId: Long) {
        viewModelScope.launch {
            likedSongsRepository.toggle(songId)
        }
    }

    fun createPlaylist(name: String, onCreated: (Long) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = playlistRepository.create(trimmed)
            onCreated(id)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch {
            playlistRepository.addSongs(playlistId, songIds)
        }
    }

    fun next() {
        val player = activeController() ?: return
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun previous() {
        val player = activeController() ?: return
        if (player.currentPosition > RESTART_THRESHOLD_MS || !player.hasPreviousMediaItem()) {
            player.seekTo(0L)
        } else {
            player.seekToPreviousMediaItem()
        }
    }

    fun previousTrack() {
        val player = activeController() ?: return
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        val player = activeController() ?: return
        player.seekTo(positionMs.coerceAtLeast(0L))
        updatePlaybackState(player)
    }

    private fun activeController(): MediaController? {
        val current = controller
        if (current != null && current.isConnected) return current
        if (current != null) {
            controller = null
            current.removeListener(playerListener)
            current.release()
        }
        ensurePlaybackConnection(immediate = true)
        return null
    }

    private fun ensurePlaybackConnection(immediate: Boolean = false) {
        val current = controller
        if (current != null && current.isConnected) return
        val running = connectJob
        if (running != null && running.isActive) {
            if (!immediate) return
            running.cancel()
        }
        connectJob = viewModelScope.launch {
            var retryDelayMs = INITIAL_RECONNECT_DELAY_MS
            while (isActive) {
                val connected = connectToPlaybackOnce()
                if (connected != null) {
                    attachController(connected)
                    return@launch
                }
                delay(retryDelayMs)
                retryDelayMs = (retryDelayMs * 2).coerceAtMost(MAX_RECONNECT_DELAY_MS)
            }
        }
    }

    private suspend fun connectToPlaybackOnce(): MediaController? {
        val app = getApplication<Application>()
        return suspendCancellableCoroutine { continuation ->
            val sessionToken = SessionToken(app, ComponentName(app, PlaybackService::class.java))
            val future = MediaController.Builder(app, sessionToken)
                .setListener(controllerListener)
                .buildAsync()
            continuation.invokeOnCancellation { MediaController.releaseFuture(future) }
            future.addListener(
                {
                    val connected = runCatching { future.get() }.getOrNull()
                    if (continuation.isActive) continuation.resume(connected)
                },
                ContextCompat.getMainExecutor(app),
            )
        }
    }

    private fun attachController(connected: MediaController) {
        val existing = controller
        if (existing != null && existing !== connected) {
            existing.removeListener(playerListener)
            existing.release()
        }
        controller = connected
        connected.addListener(playerListener)
        pendingPlay?.let { (songs, index) ->
            pendingPlay = null
            playNow(connected, songs, index)
        }
        pendingShufflePlay?.let { songs ->
            pendingShufflePlay = null
            startShufflePlay(connected, songs)
        }
        updatePlaybackState(connected)
    }

    private fun updatePlaybackState(player: Player, refreshQueue: Boolean = true) {
        val mediaId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val previousPlayback = _playback.value
        val currentSong = mediaId?.let(songsById::get)
            ?: previousPlayback.currentSong?.takeIf { it.id == mediaId }
        val isPlaying = player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE
        val durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: currentSong?.durationMs
            ?: 0L
        val positionMs = player.currentPosition.coerceIn(0L, durationMs)
        if (_positionMs.value != positionMs) _positionMs.value = positionMs
        val currentId = currentSong?.id
        val shuffleEnabled = player.shuffleModeEnabled
        val repeatMode = player.repeatMode
        if (
            refreshQueue ||
            currentId != cachedAdjacentSongId ||
            shuffleEnabled != cachedAdjacentShuffle ||
            repeatMode != cachedAdjacentRepeat
        ) {
            val adjacent = adjacentSongs(player)
            cachedPreviousSongs = adjacent.first
            cachedNextSongs = adjacent.second
            cachedAdjacentSongId = currentId
            cachedAdjacentShuffle = shuffleEnabled
            cachedAdjacentRepeat = repeatMode
        }
        val playback = PlaybackUiState(
            currentSong = currentSong,
            isPlaying = isPlaying,
            durationMs = durationMs,
            hasNext = player.hasNextMediaItem(),
            hasPrevious = player.hasPreviousMediaItem(),
            previousSongs = cachedPreviousSongs,
            nextSongs = cachedNextSongs,
            shuffleEnabled = shuffleEnabled,
            repeatMode = RepeatMode.fromPlayerMode(repeatMode),
        )
        if (_playback.value != playback) _playback.value = playback
        if (_currentSongId.value != currentSong?.id) _currentSongId.value = currentSong?.id
    }

    private fun adjacentSongs(player: Player): Pair<List<Song>, List<Song>> {
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
            ?: return emptyList<Song>() to emptyList()
        val timeline = player.currentTimeline
        if (timeline.isEmpty || player.mediaItemCount == 0) {
            return emptyList<Song>() to emptyList()
        }
        return collectAdjacent(player, timeline, currentId, forward = false) to
            collectAdjacent(player, timeline, currentId, forward = true)
    }

    private fun collectAdjacent(
        player: Player,
        timeline: Timeline,
        currentId: Long,
        forward: Boolean,
    ): List<Song> {
        val result = ArrayList<Song>(ADJACENT_LOOKAHEAD)
        var windowIndex = player.currentMediaItemIndex
        val maxSteps = player.mediaItemCount.coerceAtMost(ADJACENT_SCAN_LIMIT)
        for (step in 0 until maxSteps) {
            if (result.size >= ADJACENT_LOOKAHEAD) break
            windowIndex = if (forward) {
                timeline.getNextWindowIndex(windowIndex, player.repeatMode, player.shuffleModeEnabled)
            } else {
                timeline.getPreviousWindowIndex(
                    windowIndex,
                    player.repeatMode,
                    player.shuffleModeEnabled,
                )
            }
            if (windowIndex == C.INDEX_UNSET || windowIndex !in 0 until player.mediaItemCount) {
                break
            }
            val mediaId = player.getMediaItemAt(windowIndex).mediaId.toLongOrNull() ?: break
            if (mediaId == currentId || result.any { it.id == mediaId }) break
            val song = songsById[mediaId] ?: break
            result += song
        }
        return result
    }

    override fun onCleared() {
        connectJob?.cancel()
        connectJob = null
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply { artworkUri?.let(::setArtworkUri) }
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private companion object {
        const val POSITION_POLL_MS = 250L
        const val RESTART_THRESHOLD_MS = 3_000L
        const val ADJACENT_LOOKAHEAD = 3
        const val ADJACENT_SCAN_LIMIT = 16
        const val INITIAL_RECONNECT_DELAY_MS = 250L
        const val MAX_RECONNECT_DELAY_MS = 5_000L
    }
}
