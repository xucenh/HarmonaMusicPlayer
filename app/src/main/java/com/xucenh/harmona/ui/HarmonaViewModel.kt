package com.xucenh.harmona.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.xucenh.harmona.HarmonaApplication
import com.xucenh.harmona.data.AppSettings
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.LibraryPreferencesRepository
import com.xucenh.harmona.data.LibrarySort
import com.xucenh.harmona.data.LibraryTab
import com.xucenh.harmona.data.LikedSongsDatabase
import com.xucenh.harmona.data.LikedSongsRepository
import com.xucenh.harmona.data.MusicLibrary
import com.xucenh.harmona.data.PlaybackSnapshot
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.PlaylistRepository
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SortField
import com.xucenh.harmona.data.isVisibleInLibrary
import com.xucenh.harmona.data.toFolders
import com.xucenh.harmona.diagnostics.AppLog
import com.xucenh.harmona.playback.PlaybackService
import com.xucenh.harmona.playback.RepeatMode
import com.xucenh.harmona.playback.SHUFFLE_FINGERPRINT_KEY
import com.xucenh.harmona.playback.SHUFFLE_ORDER_KEY
import com.xucenh.harmona.playback.collectAdjacentWindowItems
import com.xucenh.harmona.playback.freshShuffleOrder
import com.xucenh.harmona.playback.pickShuffleStartIndex
import com.xucenh.harmona.playback.queueFingerprint
import com.xucenh.harmona.playback.remappedCurrentIndex
import com.xucenh.harmona.playback.roomEventCommand
import com.xucenh.harmona.playback.roomEventArgs
import com.xucenh.harmona.playback.roomJoinArgs
import com.xucenh.harmona.playback.roomJoinCommand
import com.xucenh.harmona.playback.roomLeaveCommand
import com.xucenh.harmona.playback.setShuffleOrderCommand
import com.xucenh.harmona.playback.shuffledWindowOrder
import com.xucenh.harmona.rooms.RoomEvent
import com.xucenh.harmona.rooms.RoomPlaybackUiState
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
    data class Ready(
        val songs: List<Song>,
        val isRefreshing: Boolean = false,
        val hasHiddenSongs: Boolean = false,
    ) : LibraryUiState
    data object Error : LibraryUiState
}

internal fun LibraryUiState.beginRefresh(): LibraryUiState = when (this) {
    is LibraryUiState.Ready -> copy(isRefreshing = true)
    else -> LibraryUiState.Loading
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

data class QueueTrack(
    val mediaIndex: Int,
    val song: Song,
)

data class QueueUiState(
    val tracks: List<QueueTrack> = emptyList(),
    val currentMediaIndex: Int = -1,
)

private data class RestoredQueue(
    val songs: List<Song>,
    val currentIndex: Int,
)

data class HarmonaUiState(
    val library: LibraryUiState = LibraryUiState.Loading,
    val sorts: Map<LibraryTab, LibrarySort> = emptyMap(),
    val likedSongIds: Set<Long> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val folders: List<FolderCollection> = emptyList(),
)

class HarmonaViewModel(application: Application) : AndroidViewModel(application) {
    private val roomStore = (application as HarmonaApplication).roomPlaybackStore
    val roomPlayback: StateFlow<RoomPlaybackUiState> = roomStore.state

    private val _uiState = MutableStateFlow(HarmonaUiState())
    val uiState: StateFlow<HarmonaUiState> = _uiState.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackUiState())
    val playback: StateFlow<PlaybackUiState> = _playback.asStateFlow()

    private val _queue = MutableStateFlow(QueueUiState())
    val queue: StateFlow<QueueUiState> = _queue.asStateFlow()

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
    private var controller: MediaController? = null
    private var connectJob: Job? = null
    private var pendingPlay: Pair<List<Song>, Int>? = null
    private var pendingShufflePlay: List<Song>? = null
    private val pendingAddedSongs = mutableListOf<Song>()
    private val pendingPlayNextSongs = mutableListOf<Song>()
    private var libraryJob: Job? = null
    private var loadedLocale: Locale? = null
    private var savedQueueIds: List<Long> = emptyList()
    private var loadedPlaybackSnapshot: PlaybackSnapshot? = null
    private var playbackSnapshotLoaded = false
    private var restoreJob: Job? = null
    private var pendingShuffleOrder: Pair<List<Long>, List<Int>>? = null
    private var cachedShuffleOrder: List<Int> = emptyList()
    private var initialAttachHandled = false
    private var lastPersistedPlayback: PlaybackSnapshot? = null
    private var lastPlaybackPersistAtMs = 0L
    private var cachedAdjacentSongId: Long? = null
    private var cachedAdjacentShuffle: Boolean? = null
    private var cachedAdjacentRepeat: Int? = null
    private var cachedPreviousSongs: List<Song> = emptyList()
    private var cachedNextSongs: List<Song> = emptyList()
    private val database = LikedSongsDatabase.getInstance(application)
    private val likedSongsRepository = LikedSongsRepository(database.likedSongsDao())
    private val playlistRepository = PlaylistRepository(database.playlistDao())
    private val libraryPreferencesRepository =
        LibraryPreferencesRepository(database.libraryPreferencesDao())
    private val settingsRepository = (application as HarmonaApplication).settingsRepository
    private var currentSettings: AppSettings = settingsRepository.settings.value
    private var allSongs: List<Song> = emptyList()
    private var fullPlaylists: List<Playlist> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player is MediaController && !player.isConnected) return
            if (roomStore.current.ownsPlayer) return
            try {
                updatePlaybackState(
                    player,
                    refreshQueue = events.contains(Player.EVENT_TIMELINE_CHANGED),
                    forcePersist = true,
                )
            } catch (e: Exception) {
                AppLog.error("Playback", "Failed to update playback state after player event", e)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val player = controller ?: return
            try {
                val item = player.currentMediaItem
                val report = "MediaController received playback error: " +
                    "errorCode=${error.errorCodeName} (${error.errorCode}), " +
                    "mediaId=${item?.mediaId}, " +
                    "title=${item?.mediaMetadata?.title}, " +
                    "index=${player.currentMediaItemIndex}, " +
                    "queueSize=${player.mediaItemCount}, " +
                    "shuffle=${player.shuffleModeEnabled}, " +
                    "shuffleOrderSize=${cachedShuffleOrder.size}, " +
                    "repeat=${RepeatMode.fromPlayerMode(player.repeatMode)}, " +
                    "state=${player.playbackState}, " +
                    "playWhenReady=${player.playWhenReady}"
                AppLog.error("Playback", report, error)
            } catch (e: Exception) {
                AppLog.error("Playback", "Failed to record playback error details", e)
            }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            if (this@HarmonaViewModel.controller !== controller) return
            this@HarmonaViewModel.controller = null
            controller.removeListener(playerListener)
            controller.release()
            AppLog.warn("Playback", "Media controller disconnected; reconnecting")
            ensurePlaybackConnection()
        }
    }

    init {
        ensurePlaybackConnection()
        refreshLibrary()
        launchGuarded("observe settings") {
            settingsRepository.settings.collect { settings ->
                currentSettings = settings
                rebuildLibraryState()
            }
        }
        launchGuarded("load sort preferences") {
            val savedSorts = libraryPreferencesRepository.loadSorts()
            if (savedSorts.isNotEmpty()) {
                _uiState.update { state -> state.copy(sorts = savedSorts + state.sorts) }
            }
        }
        launchGuarded("load playback snapshot") {
            loadedPlaybackSnapshot = libraryPreferencesRepository.loadPlaybackSnapshot()
            playbackSnapshotLoaded = true
            maybeRestorePlayback()
        }
        launchGuarded("observe liked songs") {
            likedSongsRepository.likedSongIds.collect { likedIds ->
                _uiState.update { it.copy(likedSongIds = likedIds) }
            }
        }
        launchGuarded("observe playlists") {
            playlistRepository.playlists.collect { playlists ->
                fullPlaylists = playlists
                rebuildLibraryState()
            }
        }
        launchGuarded("poll playback position") {
            while (isActive) {
                controller?.takeIf { it.isConnected }?.let {
                    if (it.isPlaying && !roomStore.current.ownsPlayer) {
                        try {
                            updatePlaybackState(it, refreshQueue = false)
                        } catch (e: Exception) {
                            AppLog.error("Playback", "Failed while polling playback state", e)
                        }
                    }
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
        val currentLocale = currentLocale()
        if (
            !hasAudioPermission() ||
            _uiState.value.library is LibraryUiState.PermissionRequired ||
            (loadedLocale != null && loadedLocale != currentLocale)
        ) {
            refreshLibrary()
        }
    }

    private fun currentLocale(): Locale =
        getApplication<Application>().resources.configuration.locales[0]

    fun refreshLibrary() {
        if (!hasAudioPermission()) {
            allSongs = emptyList()
            _uiState.update { it.copy(library = LibraryUiState.PermissionRequired) }
            rebuildLibraryState()
            return
        }
        libraryJob?.cancel()
        _uiState.update { state ->
            state.copy(library = state.library.beginRefresh())
        }
        libraryJob = launchGuarded("refresh library") {
            val app = getApplication<Application>()
            val locale = app.resources.configuration.locales[0]
            val result = try {
                Result.success(MusicLibrary.load(app))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.error("Library", "Failed to load the music library", e)
                Result.failure(e)
            }
            result.fold(
                onSuccess = { songs ->
                    songsById.clear()
                    songs.forEach { songsById[it.id] = it }
                    loadedLocale = locale
                    allSongs = songs
                    rebuildLibraryState(becomeReady = true)
                    maybeRestorePlayback()
                    controller?.takeIf { it.isConnected }?.let(::updatePlaybackState)
                },
                onFailure = {
                    _uiState.update { it.copy(library = LibraryUiState.Error) }
                },
            )
        }
    }

    private fun rebuildLibraryState(becomeReady: Boolean = false) {
        val visible = allSongs.filter { it.isVisibleInLibrary(currentSettings) }
        val visibleIds = visible.mapTo(HashSet(visible.size)) { it.id }
        val folders = allSongs.toFolders().sortedBy { it.sortKey }
        val playlists = fullPlaylists.map { playlist ->
            playlist.copy(songIds = playlist.songIds.filter { it in visibleIds })
        }
        _uiState.update { state ->
            val currentLibrary = state.library
            val library = when {
                becomeReady -> LibraryUiState.Ready(
                    songs = visible,
                    hasHiddenSongs = visible.size < allSongs.size,
                )
                currentLibrary is LibraryUiState.Ready -> currentLibrary.copy(
                    songs = visible,
                    hasHiddenSongs = visible.size < allSongs.size,
                )
                else -> currentLibrary
            }
            state.copy(library = library, playlists = playlists, folders = folders)
        }
    }

    fun resetLibrarySorts() {
        _uiState.update { state -> state.copy(sorts = emptyMap()) }
        launchGuarded("clear sort preferences") {
            libraryPreferencesRepository.clearSorts()
        }
    }

    fun selectSort(tab: LibraryTab, field: SortField) {
        val current = _uiState.value.sorts[tab] ?: LibrarySort()
        val next = current.select(field)
        _uiState.update { state -> state.copy(sorts = state.sorts + (tab to next)) }
        launchGuarded("save sort preference") {
            libraryPreferencesRepository.saveSort(tab, next)
        }
    }

    fun play(songs: List<Song>, index: Int) {
        if (roomStore.current.ownsPlayer) return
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
        cancelPendingRestore()
        _currentSongId.value = songs[index].id
        val queueIds = songs.map { it.id }
        try {
            if (savedQueueIds == queueIds && player.mediaItemCount == songs.size) {
                player.seekTo(index, 0L)
                if (player.playbackState == Player.STATE_IDLE) player.prepare()
                player.play()
                return
            }
            savedQueueIds = queueIds
            player.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
            player.prepare()
            player.play()
        } catch (e: Exception) {
            AppLog.error(
                "Playback",
                "Failed to start playback (songs=${songs.size}, index=$index, songId=${songs[index].id})",
                e,
            )
        }
    }

    fun shufflePlay(songs: List<Song>) {
        if (roomStore.current.ownsPlayer) return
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
        cancelPendingRestore()
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val queueIds = songs.map { it.id }
        val index = pickShuffleStartIndex(queueIds, currentId) ?: run {
            AppLog.warn(
                "Shuffle",
                "Cannot start shuffle playback for an empty queue (currentId=$currentId)",
            )
            return
        }
        try {
            player.shuffleModeEnabled = true
            savedQueueIds = queueIds
            player.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
            player.seekTo(index, 0L)
            player.prepare()
            player.play()
        } catch (e: Exception) {
            AppLog.error(
                "Shuffle",
                "Failed to start shuffle playback (songs=${songs.size}, currentId=$currentId, " +
                    "startIndex=$index, queueState=${player.playbackState}, " +
                    "shuffle=${player.shuffleModeEnabled})",
                e,
            )
        }
    }

    fun addToQueue(song: Song) = addToQueue(listOf(song))

    fun addToQueue(songs: List<Song>) {
        if (roomStore.current.ownsPlayer) return
        if (songs.isEmpty()) return
        val player = activeController()
        if (player == null) {
            pendingAddedSongs += songs
            return
        }
        addToQueueNow(player, songs)
    }

    private fun addToQueueNow(player: Player, songs: List<Song>) {
        if (songs.isEmpty()) return
        val wasEmpty = player.mediaItemCount == 0
        try {
            songs.forEach { song -> player.addMediaItem(song.toMediaItem()) }
            if (wasEmpty) {
                player.prepare()
            }
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to add ${songs.size} songs to the queue", e)
        }
    }

    fun playNext(song: Song) = playNext(listOf(song))

    fun playNext(songs: List<Song>) {
        if (roomStore.current.ownsPlayer) return
        if (songs.isEmpty()) return
        val player = activeController()
        if (player == null) {
            pendingPlayNextSongs += songs
            return
        }
        playNextNow(player, songs)
    }

    private fun playNextNow(player: Player, songs: List<Song>) {
        if (songs.isEmpty()) return
        val wasEmpty = player.mediaItemCount == 0
        try {
            var insertIndex = if (wasEmpty) {
                0
            } else {
                (player.currentMediaItemIndex + 1).coerceIn(0, player.mediaItemCount)
            }
            songs.forEach { song ->
                player.addMediaItem(insertIndex, song.toMediaItem())
                insertIndex += 1
            }
            if (wasEmpty) {
                player.prepare()
            }
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to insert ${songs.size} songs as play next", e)
        }
    }

    fun togglePlayPause() {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            when {
                player.playbackState == Player.STATE_ENDED -> {
                    player.seekTo(0L)
                    player.prepare()
                    player.play()
                }
                player.isPlaying || player.playWhenReady -> player.pause()
                else -> {
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                }
            }
        } catch (e: Exception) {
            AppLog.error(
                "Playback",
                "Failed to toggle play/pause (state=${player.playbackState}, " +
                    "playWhenReady=${player.playWhenReady})",
                e,
            )
        }
    }

    fun toggleShuffle() {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            val enabled = !player.shuffleModeEnabled
            player.shuffleModeEnabled = enabled
            if (enabled) {
                val queueIds = queueIdsOf(player)
                if (queueIds.isNotEmpty()) {
                    launchGuarded("generate shuffle order") {
                        refreshShuffleOrder(player, queueIds, "shuffle toggled on")
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.error("Shuffle", "Failed to toggle shuffle mode", e)
        }
    }

    fun cycleRepeatMode() {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            player.repeatMode = RepeatMode.fromPlayerMode(player.repeatMode).next().toPlayerMode()
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to cycle repeat mode", e)
        }
    }

    fun enterRoom(roomId: String, roomName: String) {
        cancelPendingRestore()
        pendingPlay = null
        pendingShufflePlay = null
        launchGuarded("join room $roomId") {
            sendRoomSessionCommand(roomJoinCommand(), roomJoinArgs(roomId, roomName))
        }
    }

    fun leaveRoom() {
        launchGuarded("leave room") {
            sendRoomSessionCommand(roomLeaveCommand(), Bundle.EMPTY)
        }
    }

    fun sendRoomEvent(event: RoomEvent) {
        launchGuarded("send room event") {
            sendRoomSessionCommand(roomEventCommand(), roomEventArgs(event))
        }
    }

    private suspend fun sendRoomSessionCommand(command: SessionCommand, args: Bundle) {
        var player = controller?.takeIf { it.isConnected }
        if (player == null) {
            ensurePlaybackConnection(immediate = true)
            connectJob?.join()
            player = controller?.takeIf { it.isConnected }
        }
        if (player == null) {
            AppLog.warn("Room", "No playback controller for ${command.customAction}")
            return
        }
        val future = try {
            player.sendCustomCommand(command, args)
        } catch (e: Exception) {
            AppLog.error("Room", "Failed to send ${command.customAction}", e)
            return
        }
        val result = suspendCancellableCoroutine<SessionResult?> { continuation ->
            future.addListener(
                {
                    val value = try {
                        future.get()
                    } catch (e: Exception) {
                        if (continuation.isActive) {
                            AppLog.warn("Room", "Room command ${command.customAction} failed", e)
                        }
                        null
                    }
                    if (continuation.isActive) continuation.resume(value)
                },
                ContextCompat.getMainExecutor(getApplication()),
            )
        }
        if (result != null && result.resultCode != SessionResult.RESULT_SUCCESS) {
            AppLog.warn(
                "Room",
                "Playback service rejected ${command.customAction} (code=${result.resultCode})",
            )
        }
    }

    fun toggleLike(songId: Long) {
        launchGuarded("toggle liked song $songId") {
            likedSongsRepository.toggle(songId)
        }
    }

    fun onSongsDeleted(songs: List<Song>) {
        if (songs.isEmpty()) return
        val deletedIds = songs.mapTo(HashSet()) { it.id }
        deletedIds.forEach(songsById::remove)
        allSongs = allSongs.filterNot { it.id in deletedIds }
        rebuildLibraryState()
        controller?.takeIf { it.isConnected && !roomStore.current.ownsPlayer }?.let { player ->
            try {
                if (player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
                    for (index in player.mediaItemCount - 1 downTo 0) {
                        val mediaId = player.getMediaItemAt(index).mediaId.toLongOrNull()
                        if (mediaId in deletedIds) {
                            player.removeMediaItem(index)
                        }
                    }
                }
            } catch (e: Exception) {
                AppLog.error("Playback", "Failed to remove ${deletedIds.size} deleted songs from queue", e)
            }
        }
        pendingAddedSongs.removeAll { it.id in deletedIds }
        pendingPlayNextSongs.removeAll { it.id in deletedIds }
        savedQueueIds = savedQueueIds.filterNot { it in deletedIds }
        if (savedQueueIds.isEmpty()) {
            clearSavedPlaybackSnapshot()
        }
        launchGuarded("delete liked and playlist references") {
            deletedIds.forEach { songId ->
                likedSongsRepository.remove(songId)
                playlistRepository.removeSong(songId)
            }
        }
        refreshLibrary()
    }

    fun createPlaylist(name: String, onCreated: (Long) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        launchGuarded("create playlist") {
            val id = playlistRepository.create(trimmed)
            onCreated(id)
        }
    }

    fun addSongsToPlaylist(playlistKey: String, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        val playlist = playlistForKey(playlistKey) ?: return
        launchGuarded("add songs to playlist ${playlist.id}") {
            playlistRepository.addSongs(playlist.id, songIds)
        }
    }

    fun removeSongsFromPlaylist(playlistKey: String, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        val playlist = playlistForKey(playlistKey) ?: return
        launchGuarded("remove songs from playlist ${playlist.id}") {
            playlistRepository.removeSongsFromPlaylist(playlist.id, songIds)
        }
    }

    fun moveSongInPlaylist(playlistKey: String, fromSongId: Long, toSongId: Long) {
        if (fromSongId == toSongId) return
        val playlist = playlistForKey(playlistKey) ?: return
        launchGuarded("reorder song in playlist ${playlist.id}") {
            playlistRepository.moveSong(playlist.id, fromSongId, toSongId)
        }
    }

    fun addSongsToPlaylists(songIds: List<Long>, playlistKeys: List<String>) {
        if (songIds.isEmpty() || playlistKeys.isEmpty()) return
        val targets = playlistKeys.distinct().mapNotNull(::playlistForKey)
        if (targets.isEmpty()) return
        launchGuarded("add songs to playlists") {
            targets.forEach { playlist ->
                playlistRepository.addSongs(playlist.id, songIds)
            }
        }
    }

    fun deletePlaylists(playlists: List<Playlist>) {
        val ids = playlists.map { it.id }.distinct()
        if (ids.isEmpty()) return
        launchGuarded("delete playlists") {
            playlistRepository.deletePlaylists(ids)
        }
    }

    private fun playlistForKey(key: String): Playlist? =
        fullPlaylists.firstOrNull { it.key == key }
            ?: key.toLongOrNull()?.let { id ->
                Playlist(id = id, name = "", dateAddedSeconds = 0L)
            }

    fun next() {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            if (player.hasNextMediaItem()) player.seekToNextMediaItem()
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to skip to the next track", e)
        }
    }

    fun previous() {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            if (player.currentPosition > RESTART_THRESHOLD_MS || !player.hasPreviousMediaItem()) {
                player.seekTo(0L)
            } else {
                player.seekToPreviousMediaItem()
            }
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to skip to the previous track", e)
        }
    }

    fun previousTrack() {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to restart the previous track", e)
        }
    }

    fun seekTo(positionMs: Long) {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        try {
            player.seekTo(positionMs.coerceAtLeast(0L))
            updatePlaybackState(player, forcePersist = true)
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to seek to ${positionMs.coerceAtLeast(0L)} ms", e)
        }
    }

    fun moveQueueTrack(fromMediaIndex: Int, toMediaIndex: Int) {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        if (!player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) return
        if (fromMediaIndex == toMediaIndex) return
        val itemCount = player.mediaItemCount
        if (fromMediaIndex !in 0 until itemCount || toMediaIndex !in 0 until itemCount) return
        val queue = _queue.value
        val tracks = queue.tracks
        val fromPosition = tracks.indexOfFirst { it.mediaIndex == fromMediaIndex }
        val toPosition = tracks.indexOfFirst { it.mediaIndex == toMediaIndex }
        if (fromPosition < 0 || toPosition < 0) return
        val reordered = tracks.toMutableList().apply {
            add(toPosition, removeAt(fromPosition))
        }.map { track ->
            track.copy(mediaIndex = shiftedMediaIndex(track.mediaIndex, fromMediaIndex, toMediaIndex))
        }
        val newCurrentMediaIndex = if (queue.currentMediaIndex < 0) {
            -1
        } else {
            shiftedMediaIndex(queue.currentMediaIndex, fromMediaIndex, toMediaIndex)
        }
        val nextQueue = QueueUiState(
            tracks = reordered,
            currentMediaIndex = newCurrentMediaIndex,
        )
        if (_queue.value != nextQueue) _queue.value = nextQueue
        try {
            player.moveMediaItem(fromMediaIndex, toMediaIndex)
        } catch (e: Exception) {
            AppLog.error(
                "Playback",
                "Failed to move queue item from $fromMediaIndex to $toMediaIndex",
                e,
            )
            resyncQueueAfterError(player)
        }
    }

    fun removeQueueTrack(mediaIndex: Int) {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        if (!player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) return
        val itemCount = player.mediaItemCount
        if (mediaIndex !in 0 until itemCount) return
        val previousCurrentIndex = player.currentMediaItemIndex
        val removingCurrent = mediaIndex == previousCurrentIndex
        val queue = _queue.value
        if (queue.tracks.any { it.mediaIndex == mediaIndex }) {
            val remaining = queue.tracks
                .filterNot { it.mediaIndex == mediaIndex }
                .map { track ->
                    if (track.mediaIndex > mediaIndex) {
                        track.copy(mediaIndex = track.mediaIndex - 1)
                    } else {
                        track
                    }
                }
            val newCurrentMediaIndex = when {
                previousCurrentIndex < 0 -> -1
                mediaIndex < previousCurrentIndex -> previousCurrentIndex - 1
                removingCurrent -> if (remaining.isEmpty()) {
                    -1
                } else {
                    minOf(previousCurrentIndex, remaining.size - 1)
                }
                else -> previousCurrentIndex
            }
            val nextQueue = QueueUiState(
                tracks = remaining,
                currentMediaIndex = newCurrentMediaIndex,
            )
            if (_queue.value != nextQueue) _queue.value = nextQueue
        }
        try {
            player.removeMediaItem(mediaIndex)
            if (itemCount <= 1) {
                clearSavedPlaybackSnapshot()
            }
            if (removingCurrent && itemCount > 1) {
                // Removing the current item moves the player onto the following item; make sure
                // that item starts playing even if the removed track was paused.
                player.play()
            }
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to remove queue item $mediaIndex", e)
            resyncQueueAfterError(player)
        }
    }

    fun playQueueTrack(mediaIndex: Int) {
        if (roomStore.current.ownsPlayer) return
        val player = activeController() ?: return
        val itemCount = player.mediaItemCount
        if (mediaIndex !in 0 until itemCount) return
        cancelPendingRestore()
        val queue = _queue.value
        if (queue.currentMediaIndex != mediaIndex) {
            _queue.value = queue.copy(currentMediaIndex = mediaIndex)
        }
        try {
            player.seekTo(mediaIndex, 0L)
            player.play()
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to play queue item $mediaIndex", e)
            resyncQueueAfterError(player)
        }
    }

    private fun resyncQueueAfterError(player: Player) {
        try {
            refreshQueueState(player)
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to resync queue state after player error", e)
        }
    }

    private fun shiftedMediaIndex(index: Int, from: Int, to: Int): Int = when {
        index == from -> to
        from < to && index in (from + 1)..to -> index - 1
        from > to && index in to until from -> index + 1
        else -> index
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
        connectJob = launchGuarded("connect to playback service") {
            var retryDelayMs = INITIAL_RECONNECT_DELAY_MS
            while (isActive) {
                val connected = try {
                    connectToPlaybackOnce()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLog.error("Playback", "Playback service connection attempt failed", e)
                    null
                }
                if (connected != null) {
                    try {
                        attachController(connected)
                        return@launchGuarded
                    } catch (e: Exception) {
                        AppLog.error("Playback", "Failed to attach the playback controller", e)
                        try {
                            connected.release()
                        } catch (_: Exception) {
                            // Release is best-effort after a failed attach.
                        }
                    }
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
                    if (!continuation.isActive) return@addListener
                    val connected = try {
                        future.get()
                    } catch (e: Exception) {
                        AppLog.warn("Playback", "Could not connect to the playback service", e)
                        null
                    }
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
        if (connected.mediaItemCount > 0 && savedQueueIds.isEmpty()) {
            savedQueueIds = (0 until connected.mediaItemCount).mapNotNull { index ->
                connected.getMediaItemAt(index).mediaId.toLongOrNull()
            }
        }
        pendingPlay?.let { (songs, index) ->
            pendingPlay = null
            playNow(connected, songs, index)
        }
        pendingShufflePlay?.let { songs ->
            pendingShufflePlay = null
            startShufflePlay(connected, songs)
        }
        if (pendingAddedSongs.isNotEmpty()) {
            val songs = pendingAddedSongs.toList()
            pendingAddedSongs.clear()
            addToQueueNow(connected, songs)
        }
        if (pendingPlayNextSongs.isNotEmpty()) {
            val songs = pendingPlayNextSongs.toList()
            pendingPlayNextSongs.clear()
            playNextNow(connected, songs)
        }
        try {
            if (!initialAttachHandled) {
                initialAttachHandled = true
                if (connected.shuffleModeEnabled) {
                    val queueIds = queueIdsOf(connected)
                    if (queueIds.isNotEmpty()) {
                        launchGuarded("generate shuffle order on app open") {
                            refreshShuffleOrder(connected, queueIds, "app opened")
                        }
                    }
                }
            }
            maybeRestorePlayback()
            updatePlaybackState(connected, refreshQueue = true)
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to sync playback state after connecting", e)
        }
    }

    private fun maybeRestorePlayback() {
        if (roomStore.current.ownsPlayer) return
        val player = controller?.takeIf { it.isConnected } ?: return
        if (restoreJob?.isActive == true) return
        if (player.mediaItemCount > 0 || player.playbackState != Player.STATE_IDLE) return
        if (!playbackSnapshotLoaded) return
        val snapshot = lastPersistedPlayback ?: loadedPlaybackSnapshot ?: return
        if (_uiState.value.library !is LibraryUiState.Ready) return
        val restored = resolveRestoredQueue(snapshot)
        if (restored == null) {
            clearSavedPlaybackSnapshot()
            return
        }
        restoreJob = launchGuarded("restore saved playback") {
            if (!player.isConnected || controller !== player) return@launchGuarded
            if (player.mediaItemCount > 0 || player.playbackState != Player.STATE_IDLE) {
                return@launchGuarded
            }
            try {
                val queueIds = restored.songs.map { it.id }
                savedQueueIds = queueIds
                player.repeatMode = snapshot.repeatMode
                player.shuffleModeEnabled = snapshot.shuffleEnabled
                player.setMediaItems(
                    restored.songs.map { it.toMediaItem() },
                    restored.currentIndex,
                    snapshot.positionMs.coerceAtLeast(0L),
                )
                if (snapshot.shuffleEnabled) {
                    refreshShuffleOrder(player, queueIds, "app opened")
                }
                if (!player.isConnected || controller !== player) return@launchGuarded
                player.prepare()
                updatePlaybackState(player, refreshQueue = true, forcePersist = true)
            } catch (e: Exception) {
                AppLog.error(
                    "Playback",
                    "Failed to restore the saved playback queue " +
                        "(queueSize=${snapshot.queueIds.size}, currentIndex=${snapshot.currentIndex}, " +
                        "shuffle=${snapshot.shuffleEnabled}, repeat=${snapshot.repeatMode})",
                    e,
                )
            }
        }
    }

    private fun resolveRestoredQueue(snapshot: PlaybackSnapshot): RestoredQueue? {
        val queueIds = snapshot.queueIds
        val oldToNew = IntArray(queueIds.size) { -1 }
        val songs = ArrayList<Song>(queueIds.size)
        queueIds.forEachIndexed { oldIndex, id ->
            val song = songsById[id] ?: return@forEachIndexed
            oldToNew[oldIndex] = songs.size
            songs += song
        }
        if (songs.isEmpty()) return null
        val currentIndex = remappedCurrentIndex(
            savedIndex = snapshot.currentIndex,
            currentSongId = snapshot.currentSongId,
            queueIds = queueIds,
            oldToNew = oldToNew,
        ) ?: return null
        return RestoredQueue(
            songs = songs,
            currentIndex = currentIndex,
        )
    }

    private suspend fun refreshShuffleOrder(
        player: MediaController,
        queueIds: List<Long>,
        reason: String,
    ) {
        if (queueIds.isEmpty()) return
        val order = freshShuffleOrder(queueIds.size)
        cachedShuffleOrder = order
        pendingShuffleOrder = queueIds to order
        val applied = applyShuffleOrder(player, queueIds, order)
        if (!applied) {
            AppLog.warn(
                "Shuffle",
                "Could not apply fresh shuffle order ($reason, queueSize=${queueIds.size})",
            )
            if (pendingShuffleOrder?.second == order) {
                pendingShuffleOrder = null
                cachedShuffleOrder = emptyList()
            }
            return
        }
        val orderPreview = if (order.size <= SHUFFLE_LOG_LIMIT) {
            order.joinToString(",")
        } else {
            order.take(SHUFFLE_LOG_LIMIT).joinToString(",") + ",...(${order.size})"
        }
        AppLog.info(
            "Shuffle",
            "Generated new shuffle order ($reason, queueSize=${queueIds.size}, order=$orderPreview)",
        )
    }

    private fun queueIdsOf(player: Player): List<Long> {
        val size = player.mediaItemCount
        val ids = ArrayList<Long>(size)
        for (index in 0 until size) {
            val id = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: return emptyList()
            ids += id
        }
        return ids
    }

    private suspend fun applyShuffleOrder(
        player: MediaController,
        queueIds: List<Long>,
        order: List<Int>,
    ): Boolean {
        val command = setShuffleOrderCommand()
        if (!player.isSessionCommandAvailable(command)) {
            AppLog.warn(
                "Shuffle",
                "Playback service does not support saved shuffle orders " +
                    "(queueSize=${queueIds.size})",
            )
            return false
        }
        val args = Bundle().apply {
            putIntArray(SHUFFLE_ORDER_KEY, order.toIntArray())
            putLong(SHUFFLE_FINGERPRINT_KEY, queueFingerprint(queueIds))
        }
        val future = try {
            player.sendCustomCommand(command, args)
        } catch (e: Exception) {
            AppLog.error(
                "Shuffle",
                "Failed to send saved shuffle order to the playback service " +
                    "(queueSize=${queueIds.size}, orderSize=${order.size})",
                e,
            )
            return false
        }
        return suspendCancellableCoroutine { continuation ->
            future.addListener(
                {
                    val result = try {
                        future.get()
                    } catch (e: Exception) {
                        if (continuation.isActive) {
                            AppLog.warn(
                                "Shuffle",
                                "Saved shuffle order command failed " +
                                    "(queueSize=${queueIds.size}, orderSize=${order.size})",
                                e,
                            )
                        }
                        null
                    }
                    if (continuation.isActive) {
                        if (result != null && result.resultCode != SessionResult.RESULT_SUCCESS) {
                            AppLog.warn(
                                "Shuffle",
                                "Playback service rejected saved shuffle order " +
                                    "(queueSize=${queueIds.size}, orderSize=${order.size}, " +
                                    "resultCode=${result.resultCode})",
                            )
                        }
                        continuation.resume(
                            result?.resultCode == SessionResult.RESULT_SUCCESS,
                        )
                    }
                },
                ContextCompat.getMainExecutor(getApplication()),
            )
        }
    }

    private fun cancelPendingRestore() {
        restoreJob?.cancel()
        restoreJob = null
        pendingShuffleOrder = null
    }

    private fun clearSavedPlaybackSnapshot() {
        restoreJob?.cancel()
        restoreJob = null
        pendingShuffleOrder = null
        loadedPlaybackSnapshot = null
        lastPersistedPlayback = null
        launchGuarded("clear playback snapshot") {
            libraryPreferencesRepository.clearPlaybackSnapshot()
        }
    }

    private fun persistPlaybackSnapshot(player: Player, force: Boolean) {
        if (roomStore.current.ownsPlayer) return
        val currentMediaId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val queueIds = savedQueueIds
        val currentIndex = player.currentMediaItemIndex
        if (queueIds.isEmpty() || currentIndex !in queueIds.indices) return
        val candidate = PlaybackSnapshot(
            queueIds = queueIds,
            currentSongId = currentMediaId,
            currentIndex = currentIndex,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
        )
        val previous = lastPersistedPlayback
        if (previous == candidate) return
        val structuralChanged = previous == null ||
            previous.queueIds != candidate.queueIds ||
            previous.currentSongId != candidate.currentSongId ||
            previous.currentIndex != candidate.currentIndex ||
            previous.shuffleEnabled != candidate.shuffleEnabled ||
            previous.repeatMode != candidate.repeatMode
        val isPlaying = player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE
        val now = SystemClock.elapsedRealtime()
        val shouldSave = structuralChanged ||
            force ||
            !isPlaying ||
            now - lastPlaybackPersistAtMs >= PLAYBACK_SAVE_INTERVAL_MS
        if (!shouldSave) return
        lastPersistedPlayback = candidate
        lastPlaybackPersistAtMs = now
        launchGuarded("persist playback snapshot") {
            libraryPreferencesRepository.savePlaybackSnapshot(candidate)
        }
    }

    private fun updatePlaybackState(
        player: Player,
        refreshQueue: Boolean = false,
        forcePersist: Boolean = false,
    ) {
        if (roomStore.current.ownsPlayer) return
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
        if (refreshQueue) {
            refreshQueueState(player)
        } else {
            syncQueueCurrentIndex(player)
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
        persistPlaybackSnapshot(player, forcePersist)
    }

    private fun syncQueueCurrentIndex(player: Player) {
        val queue = _queue.value
        if (queue.tracks.isEmpty()) return
        val currentIndex = player.currentMediaItemIndex
        if (queue.currentMediaIndex != currentIndex) {
            _queue.value = queue.copy(currentMediaIndex = currentIndex)
        }
    }

    private fun refreshQueueState(player: Player) {
        val itemCount = player.mediaItemCount
        val currentIndex = player.currentMediaItemIndex
        val queueIds = ArrayList<Long>(itemCount)
        val tracks = ArrayList<QueueTrack>(itemCount)
        for (index in 0 until itemCount) {
            val id = player.getMediaItemAt(index).mediaId.toLongOrNull()
            if (id != null) queueIds += id
            val song = id?.let(songsById::get)
            if (song != null) tracks += QueueTrack(index, song)
        }
        val pendingOrder = pendingShuffleOrder
        if (pendingOrder != null && pendingOrder.first != queueIds) {
            // Ignore a stale timeline from before the restored queue reached the controller.
            cachedShuffleOrder = pendingOrder.second
            return
        }
        savedQueueIds = queueIds
        val timelineOrder = player.currentTimeline.shuffledWindowOrder()
        val shuffleOrder = if (pendingOrder != null) {
            if (timelineOrder == pendingOrder.second) {
                pendingShuffleOrder = null
                timelineOrder
            } else {
                pendingOrder.second
            }
        } else {
            timelineOrder
        }
        cachedShuffleOrder = shuffleOrder
        val queue = QueueUiState(tracks = tracks, currentMediaIndex = currentIndex)
        if (_queue.value != queue) _queue.value = queue
    }

    private fun adjacentSongs(player: Player): Pair<List<Song>, List<Song>> {
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
            ?: return emptyList<Song>() to emptyList()
        return collectAdjacentWindowItems(
            timeline = player.currentTimeline,
            currentWindowIndex = player.currentMediaItemIndex,
            currentId = currentId,
            mediaItemCount = player.mediaItemCount,
            repeatMode = player.repeatMode,
            shuffleModeEnabled = player.shuffleModeEnabled,
            lookahead = ADJACENT_LOOKAHEAD,
            scanLimit = ADJACENT_SCAN_LIMIT,
            mediaIdAt = { index -> player.getMediaItemAt(index).mediaId.toLongOrNull() },
            lookup = { mediaId -> songsById[mediaId] },
        )
    }

    private fun launchGuarded(
        operation: String,
        block: suspend CoroutineScope.() -> Unit,
    ): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.error("ViewModel", "Unexpected failure while attempting to $operation", e)
        }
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
        const val SHUFFLE_LOG_LIMIT = 32
        const val INITIAL_RECONNECT_DELAY_MS = 250L
        const val MAX_RECONNECT_DELAY_MS = 5_000L
        const val PLAYBACK_SAVE_INTERVAL_MS = 1_000L
    }
}
