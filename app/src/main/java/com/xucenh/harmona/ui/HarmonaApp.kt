package com.xucenh.harmona.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.RemeasureToBounds
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AppSettings
import com.xucenh.harmona.data.MusicLibrary
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.diagnostics.AppLog
import com.xucenh.harmona.diagnostics.LogSharing
import com.xucenh.harmona.data.SongDeleteResult
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.LocalScrollbarBottomInset
import com.xucenh.harmona.ui.components.preloadArtwork
import com.xucenh.harmona.ui.diagnostics.LogSharePromptDialog
import com.xucenh.harmona.ui.library.AddToPlaylistDrawer
import com.xucenh.harmona.ui.library.DeletePlaylistsDialog
import com.xucenh.harmona.ui.library.DeleteSongsDialog
import com.xucenh.harmona.ui.library.LibraryOpenRequest
import com.xucenh.harmona.ui.library.LibraryScreen
import com.xucenh.harmona.ui.library.SearchScreen
import com.xucenh.harmona.ui.library.SongMenuDrawer
import com.xucenh.harmona.ui.player.AlbumColorTheme
import com.xucenh.harmona.ui.player.MiniPlayerBarHeight
import com.xucenh.harmona.ui.player.MiniPlayerBarMarginVertical
import com.xucenh.harmona.ui.player.PlayerOverlay
import com.xucenh.harmona.ui.rooms.RoomsScreen
import com.xucenh.harmona.rooms.RoomsViewModel
import com.xucenh.harmona.ui.settings.SettingsScreen
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HarmonaApp(
    viewModel: HarmonaViewModel = viewModel(),
    roomsViewModel: RoomsViewModel = viewModel(),
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onResetSettings: () -> Unit,
) {
    val context = LocalContext.current
    val roomPlaybackState by viewModel.roomPlayback.collectAsStateWithLifecycle()
    val appVersion = remember(context) { appVersionName(context) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentSongIdState = viewModel.currentSongId.collectAsStateWithLifecycle()
    val pendingLogShare by AppLog.pendingShare.collectAsStateWithLifecycle()
    val libraryVisibleFraction = remember { mutableFloatStateOf(1f) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var destination by rememberSaveable { mutableStateOf(AppDestination.Library) }
    var selectionActive by remember { mutableStateOf(false) }
    var libraryOpenRequest by remember { mutableStateOf<LibraryOpenRequest?>(null) }
    var menuTarget by remember { mutableStateOf<SongMenuTarget?>(null) }
    var playlistSongIds by remember { mutableStateOf<List<Long>?>(null) }
    var deleteSongs by remember { mutableStateOf<List<Song>?>(null) }
    var deletePlaylists by remember { mutableStateOf<List<Playlist>?>(null) }
    val scope = rememberCoroutineScope()
    val navigateTo: (AppDestination) -> Unit = { target ->
        if (target != destination) {
            if (destination == AppDestination.Library && target != AppDestination.Library) {
                searchOpen = false
                selectionActive = false
                libraryOpenRequest = null
            }
            destination = target
        }
    }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) viewModel.refreshLibrary()
    }
    var pendingDeleteConsent by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    val deleteConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        pendingDeleteConsent?.complete(result.resultCode == Activity.RESULT_OK)
        pendingDeleteConsent = null
    }
    var pendingWritePermission by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        pendingWritePermission?.complete(granted)
        pendingWritePermission = null
    }
    val awaitDeleteConsent: suspend (IntentSender) -> Boolean = { intentSender ->
        val result = CompletableDeferred<Boolean>()
        pendingDeleteConsent = result
        deleteConsentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
        result.await()
    }
    val awaitWritePermission: suspend (String) -> Boolean = { permission ->
        val result = CompletableDeferred<Boolean>()
        pendingWritePermission = result
        writePermissionLauncher.launch(permission)
        result.await()
    }
    val requestSongsDelete: (List<Song>) -> Unit = { songs ->
        if (songs.isNotEmpty()) scope.launch {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val request = try {
                        MediaStore.createDeleteRequest(
                            context.contentResolver,
                            songs.map { it.contentUri },
                        )
                    } catch (e: Exception) {
                        AppLog.error(
                            "Library",
                            "Failed to create delete request for ${songs.size} songs",
                            e,
                        )
                        null
                    }
                    if (request != null && awaitDeleteConsent(request.intentSender)) {
                        // MediaStore performs the deletion itself after the user approves.
                        viewModel.onSongsDeleted(songs)
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    val deleted = ArrayList<Song>()
                    for (song in songs) {
                        var result = MusicLibrary.deleteSong(context, song)
                        val userAction = result as? SongDeleteResult.UserActionRequired
                        if (userAction != null) {
                            if (awaitDeleteConsent(userAction.intentSender)) {
                                result = MusicLibrary.deleteSong(context, song)
                            } else {
                                break
                            }
                        }
                        if (result == SongDeleteResult.Deleted) deleted += song
                    }
                    if (deleted.isNotEmpty()) viewModel.onSongsDeleted(deleted)
                }
                else -> {
                    val permission = legacyWritePermission()
                    val granted =
                        ContextCompat.checkSelfPermission(context, permission) ==
                        PackageManager.PERMISSION_GRANTED ||
                            awaitWritePermission(permission)
                    if (granted) {
                        val deleted = ArrayList<Song>()
                        for (song in songs) {
                            if (MusicLibrary.deleteSong(context, song) == SongDeleteResult.Deleted) {
                                deleted += song
                            }
                        }
                        if (deleted.isNotEmpty()) viewModel.onSongsDeleted(deleted)
                    }
                }
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
    }

    val readyLibrary = uiState.library as? LibraryUiState.Ready

    LaunchedEffect(readyLibrary == null) {
        if (readyLibrary == null) searchOpen = false
    }

    val roomOwnsPlayer = roomPlaybackState.ownsPlayer
    LaunchedEffect(roomOwnsPlayer) {
        if (roomOwnsPlayer) playerExpanded = false
    }

    val motionScheme = MaterialTheme.motionScheme
    val searchBarShape = MaterialTheme.shapes.extraLarge
    val density = LocalDensity.current
    val navigationBarBottom = with(density) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val imeBottom = WindowInsets.ime.getBottom(density)
    val miniPlayerShown = currentSongIdState.value != null &&
        !selectionActive &&
        !playerExpanded &&
        imeBottom == 0 &&
        !roomOwnsPlayer
    val scrollbarBottomInset by animateDpAsState(
        targetValue = if (miniPlayerShown) {
            MiniPlayerBarHeight + MiniPlayerBarMarginVertical + navigationBarBottom
        } else {
            0.dp
        },
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "scrollbarBottomInset",
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(modifier = Modifier.fillMaxSize()) {
            SharedTransitionLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val fraction = libraryVisibleFraction.floatValue
                        when {
                            fraction >= 1f -> drawContent()
                            fraction <= 0f -> Unit
                            else -> clipRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height * fraction,
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    },
            ) {
                CompositionLocalProvider(
                    LocalScrollbarBottomInset provides scrollbarBottomInset,
                ) {
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                            fadeOut(motionScheme.defaultEffectsSpec())
                    },
                    label = "appDestination",
                    modifier = Modifier.fillMaxSize(),
                ) { currentDestination ->
                    when (currentDestination) {
                        AppDestination.Library -> {
                            val searchBarState = rememberSharedContentState(key = "librarySearchBar")
                            val searchIconState = rememberSharedContentState(key = "librarySearchIcon")
                            AnimatedContent(
                                targetState = searchOpen && readyLibrary != null,
                                transitionSpec = {
                                    fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                                        fadeOut(motionScheme.defaultEffectsSpec())
                                },
                                label = "librarySearch",
                                modifier = Modifier.fillMaxSize(),
                            ) { showSearch ->
                                val searchScope = this
                                val searchBarModifier = Modifier
                                    .sharedBounds(
                                        sharedContentState = searchBarState,
                                        animatedVisibilityScope = searchScope,
                                        enter = fadeIn(motionScheme.defaultEffectsSpec()),
                                        exit = fadeOut(motionScheme.defaultEffectsSpec()),
                                        boundsTransform = BoundsTransform { _, _ ->
                                            motionScheme.defaultEffectsSpec()
                                        },
                                        resizeMode = RemeasureToBounds,
                                        zIndexInOverlay = 1f,
                                    )
                                    .clip(searchBarShape)
                                val searchIconModifier = Modifier.sharedElement(
                                    sharedContentState = searchIconState,
                                    animatedVisibilityScope = searchScope,
                                    boundsTransform = BoundsTransform { _, _ ->
                                        motionScheme.defaultEffectsSpec()
                                    },
                                    zIndexInOverlay = 2f,
                                )
                                if (showSearch) {
                                    SearchScreen(
                                        songs = readyLibrary?.songs.orEmpty(),
                                        playlists = uiState.playlists,
                                        currentSongId = { currentSongIdState.value },
                                        onSongClick = { resultSongs, index ->
                                            viewModel.play(resultSongs, index)
                                        },
                                        onSongMenuClick = { songs, index ->
                                            if (index in songs.indices) {
                                                menuTarget = SongMenuTarget(songs[index], songs, index)
                                            }
                                        },
                                        onPlayCollection = { resultSongs ->
                                            viewModel.play(resultSongs, 0)
                                        },
                                        onShufflePlay = viewModel::shufflePlay,
                                        onAddToQueue = { songs -> viewModel.addToQueue(songs) },
                                        onPlayNext = { songs -> viewModel.playNext(songs) },
                                        onAddToPlaylist = { songs ->
                                            playlistSongIds = songs.map { it.id }
                                        },
                                        onShareSongs = { songs -> shareSongs(context, songs) },
                                        onDeleteSongs = { songs -> deleteSongs = songs },
                                        onDeletePlaylists = { playlists -> deletePlaylists = playlists },
                                        onSelectionActiveChange = { selectionActive = it },
                                        onBack = { searchOpen = false },
                                        searchBarModifier = searchBarModifier,
                                        searchIconModifier = searchIconModifier,
                                    )
                                } else {
                                    LibraryScreen(
                                        state = uiState.library,
                                        sorts = uiState.sorts,
                                        currentSongId = { currentSongIdState.value },
                                        likedSongIds = uiState.likedSongIds,
                                        playlists = uiState.playlists,
                                        permissionDenied = permissionDenied,
                                        onSongClick = viewModel::play,
                                        onSongMenuClick = { songs, index, playlist ->
                                            if (index in songs.indices) {
                                                menuTarget = SongMenuTarget(
                                                    songs[index],
                                                    songs,
                                                    index,
                                                    playlist,
                                                )
                                            }
                                        },
                                        onSortSelected = viewModel::selectSort,
                                        onShufflePlay = viewModel::shufflePlay,
                                        onAddToQueue = { songs -> viewModel.addToQueue(songs) },
                                        onPlayNext = { songs -> viewModel.playNext(songs) },
                                        onAddToPlaylist = { songs ->
                                            playlistSongIds = songs.map { it.id }
                                        },
                                        onShareSongs = { songs -> shareSongs(context, songs) },
                                        onDeleteSongs = { songs -> deleteSongs = songs },
                                        onDeletePlaylists = { playlists -> deletePlaylists = playlists },
                                        onSearchClick = { searchOpen = true },
                                        onRequestPermission = { permissionLauncher.launch(audioPermission) },
                                        onOpenSettings = { openAppSettings(context) },
                                        onOpenLibrarySettings = { navigateTo(AppDestination.Settings) },
                                        onRefresh = viewModel::refreshLibrary,
                                        onShareLogs = {
                                            if (LogSharing.share(context)) {
                                                AppLog.clearPendingShare(context)
                                            }
                                        },
                                        onCreatePlaylist = viewModel::createPlaylist,
                                        onAddSongsToPlaylist = viewModel::addSongsToPlaylist,
                                        onRemoveSongsFromPlaylist =
                                            viewModel::removeSongsFromPlaylist,
                                        onMoveSongInPlaylist = viewModel::moveSongInPlaylist,
                                        onSelectionActiveChange = { selectionActive = it },
                                        headerMenu = {
                                            AppDestinationMenu(
                                                currentDestination = currentDestination,
                                                onDestinationSelected = navigateTo,
                                            )
                                        },
                                        openRequest = libraryOpenRequest,
                                        onOpenRequestHandled = { libraryOpenRequest = null },
                                        searchBarModifier = searchBarModifier,
                                        searchIconModifier = searchIconModifier,
                                    )
                                }
                            }
                        }

                        AppDestination.Rooms -> {
                            RoomsScreen(
                                viewModel = roomsViewModel,
                                roomPlayback = roomPlaybackState,
                                onEnterRoom = viewModel::enterRoom,
                                onLeaveRoom = viewModel::leaveRoom,
                                onSendRoomEvent = viewModel::sendRoomEvent,
                                headerMenu = {
                                    AppDestinationMenu(
                                        currentDestination = currentDestination,
                                        onDestinationSelected = navigateTo,
                                    )
                                },
                                onBack = { navigateTo(AppDestination.Library) },
                            )
                        }

                        AppDestination.Settings -> {
                            SettingsScreen(
                                settings = settings,
                                folders = uiState.folders,
                                appVersion = appVersion,
                                dynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                onSettingsChange = onSettingsChange,
                                onShareLogs = {
                                    if (LogSharing.share(context)) {
                                        AppLog.clearPendingShare(context)
                                    }
                                },
                                onOpenSystemSettings = { openAppSettings(context) },
                                onOpenUrl = { url -> openUrl(context, url) },
                                onResetSettings = onResetSettings,
                                onBack = { navigateTo(AppDestination.Library) },
                                headerMenu = {
                                    AppDestinationMenu(
                                        currentDestination = currentDestination,
                                        onDestinationSelected = navigateTo,
                                    )
                                },
                            )
                        }
                    }
                }
                }
            }

            PlayerHost(
                viewModel = viewModel,
                likedSongIds = uiState.likedSongIds,
                playerExpanded = playerExpanded,
                miniPlayerVisible = !selectionActive && !roomOwnsPlayer,
                roomActive = roomOwnsPlayer,
                libraryVisibleFraction = libraryVisibleFraction,
                albumArtColors = settings.albumArtColors,
                onExpand = { playerExpanded = true },
                onCollapse = { playerExpanded = false },
                onOpenAlbum = { songId ->
                    playerExpanded = false
                    destination = AppDestination.Library
                    searchOpen = false
                    selectionActive = false
                    libraryOpenRequest = LibraryOpenRequest.Album(songId)
                },
                onOpenArtist = { songId ->
                    playerExpanded = false
                    destination = AppDestination.Library
                    searchOpen = false
                    selectionActive = false
                    libraryOpenRequest = LibraryOpenRequest.Artist(songId)
                },
                modifier = Modifier.fillMaxSize(),
            )

            menuTarget?.let { target ->
                val song = target.song
                SongMenuDrawer(
                    song = song,
                    liked = song.id in uiState.likedSongIds,
                    onDismissRequest = { menuTarget = null },
                    onPlay = {
                        menuTarget = null
                        viewModel.play(target.queue, target.index)
                    },
                    onToggleLike = { viewModel.toggleLike(song.id) },
                    onShare = {
                        menuTarget = null
                        shareSongs(context, listOf(song))
                    },
                    onAddToQueue = {
                        menuTarget = null
                        viewModel.addToQueue(song)
                    },
                    onPlayNext = {
                        menuTarget = null
                        viewModel.playNext(song)
                    },
                    onDelete = {
                        menuTarget = null
                        deleteSongs = listOf(song)
                    },
                    onPlaylist = {
                        menuTarget = null
                        playlistSongIds = listOf(song.id)
                    },
                    onRemoveFromPlaylist = target.playlist?.let { playlist ->
                        {
                            menuTarget = null
                            viewModel.removeSongsFromPlaylist(
                                playlist.key,
                                listOf(song.id),
                            )
                        }
                    },
                )
            }

            playlistSongIds?.let { songIds ->
                AddToPlaylistDrawer(
                    songIds = songIds,
                    playlists = uiState.playlists,
                    onDismissRequest = { playlistSongIds = null },
                    onCreatePlaylist = viewModel::createPlaylist,
                    onAddToPlaylists = { playlistKeys ->
                        playlistSongIds = null
                        viewModel.addSongsToPlaylists(songIds, playlistKeys)
                    },
                )
            }

            deleteSongs?.let { songs ->
                DeleteSongsDialog(
                    songs = songs,
                    onDismiss = { deleteSongs = null },
                    onConfirm = {
                        deleteSongs = null
                        requestSongsDelete(songs)
                    },
                )
            }

            deletePlaylists?.let { playlists ->
                DeletePlaylistsDialog(
                    playlists = playlists,
                    onDismiss = { deletePlaylists = null },
                    onConfirm = {
                        deletePlaylists = null
                        viewModel.deletePlaylists(playlists)
                    },
                )
            }

            LaunchedEffect(pendingLogShare, settings.promptLogShare) {
                if (pendingLogShare && !settings.promptLogShare) {
                    AppLog.clearPendingShare(context)
                }
            }
            if (pendingLogShare && settings.promptLogShare) {
                LogSharePromptDialog(
                    onDismiss = { AppLog.clearPendingShare(context) },
                    onShare = {
                        if (LogSharing.share(context)) {
                            AppLog.clearPendingShare(context)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PlayerHost(
    viewModel: HarmonaViewModel,
    likedSongIds: Set<Long>,
    playerExpanded: Boolean,
    miniPlayerVisible: Boolean,
    roomActive: Boolean,
    libraryVisibleFraction: MutableFloatState,
    albumArtColors: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackWindow by viewModel.trackWindow.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val currentSong = trackWindow.currentSong
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(currentSong?.id) {
        if (currentSong == null) onCollapse()
    }
    LaunchedEffect(trackWindow, playerExpanded) {
        val song = trackWindow.currentSong ?: return@LaunchedEffect
        if (!playerExpanded) {
            preloadArtwork(context, song, ArtworkSize.Large)
            delay(300)
            trackWindow.previousSongs.firstOrNull()?.let {
                preloadArtwork(context, it, ArtworkSize.Large)
            }
            trackWindow.nextSongs.firstOrNull()?.let {
                preloadArtwork(context, it, ArtworkSize.Large)
            }
        } else {
            delay(400)
            trackWindow.previousSongs.getOrNull(1)?.let {
                preloadArtwork(context, it, ArtworkSize.Large)
            }
            trackWindow.nextSongs.getOrNull(1)?.let {
                preloadArtwork(context, it, ArtworkSize.Large)
            }
        }
    }

    val playerContent: @Composable () -> Unit = {
        PlayerOverlay(
            visible = playerExpanded && currentSong != null && !roomActive,
            miniPlayerVisible = miniPlayerVisible,
            song = currentSong,
            previousSongs = trackWindow.previousSongs,
            nextSongs = trackWindow.nextSongs,
            queueTracks = queue.tracks,
            currentQueueMediaIndex = queue.currentMediaIndex,
            onMoveQueueTrack = viewModel::moveQueueTrack,
            onRemoveQueueTrack = viewModel::removeQueueTrack,
            onPlayQueueTrack = viewModel::playQueueTrack,
            isPlaying = isPlaying,
            playbackFlow = viewModel.playback,
            positionMs = viewModel.positionMs,
            liked = currentSong?.id?.let { it in likedSongIds } == true,
            onExpand = onExpand,
            onTogglePlay = viewModel::togglePlayPause,
            onNext = viewModel::next,
            onPrevious = viewModel::previous,
            onPreviousTrack = viewModel::previousTrack,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeatMode,
            onToggleLike = { currentSong?.let { viewModel.toggleLike(it.id) } },
            onSeek = viewModel::seekTo,
            onCollapse = onCollapse,
            onTitleClick = { currentSong?.let { onOpenAlbum(it.id) } },
            onArtistClick = { currentSong?.let { onOpenArtist(it.id) } },
            libraryVisibleFraction = libraryVisibleFraction,
        )
    }
    Box(modifier = modifier) {
        if (albumArtColors) {
            AlbumColorTheme(song = currentSong) { playerContent() }
        } else {
            playerContent()
        }
    }
}

private data class SongMenuTarget(
    val song: Song,
    val queue: List<Song>,
    val index: Int,
    val playlist: Playlist? = null,
)

private fun shareSongs(context: Context, songs: List<Song>) {
    if (songs.isEmpty()) return
    val uris = ArrayList(songs.map { it.contentUri })
    val sendIntent = if (songs.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
            putExtra(Intent.EXTRA_SUBJECT, songs.first().title)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "audio/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, songs.first().title)
        }
    }
    val clipData = ClipData.newUri(context.contentResolver, songs.first().title, uris.first())
    uris.drop(1).forEach { uri -> clipData.addItem(ClipData.Item(uri)) }
    sendIntent.clipData = clipData
    sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.action_share)))
    } catch (e: Exception) {
        AppLog.error("Share", "Failed to open share sheet for ${songs.size} songs", e)
    }
}

@Suppress("DEPRECATION")
private fun legacyWritePermission(): String = Manifest.permission.WRITE_EXTERNAL_STORAGE

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )
    context.startActivity(intent)
}

@Suppress("DEPRECATION")
private fun appVersionName(context: Context): String =
    runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        AppLog.warn("Settings", "No activity available to open $url", e)
    }
}
