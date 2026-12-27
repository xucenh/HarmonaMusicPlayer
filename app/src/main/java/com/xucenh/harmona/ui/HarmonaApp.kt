package com.xucenh.harmona.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import com.xucenh.harmona.R
import com.xucenh.harmona.data.MusicLibrary
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.data.SongDeleteResult
import com.xucenh.harmona.ui.components.ArtworkSize
import com.xucenh.harmona.ui.components.preloadArtwork
import com.xucenh.harmona.ui.library.AddToPlaylistDrawer
import com.xucenh.harmona.ui.library.DeleteSongDialog
import com.xucenh.harmona.ui.library.LibraryOpenRequest
import com.xucenh.harmona.ui.library.LibraryScreen
import com.xucenh.harmona.ui.library.SearchScreen
import com.xucenh.harmona.ui.library.SongMenuDrawer
import com.xucenh.harmona.ui.player.PlayerOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HarmonaApp(viewModel: HarmonaViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentSongIdState = viewModel.currentSongId.collectAsStateWithLifecycle()
    val libraryVisibleFraction = remember { mutableFloatStateOf(1f) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var libraryOpenRequest by remember { mutableStateOf<LibraryOpenRequest?>(null) }
    var menuTarget by remember { mutableStateOf<SongMenuTarget?>(null) }
    var playlistSongId by remember { mutableStateOf<Long?>(null) }
    var deleteSong by remember { mutableStateOf<Song?>(null) }
    val scope = rememberCoroutineScope()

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
    var pendingConsentDelete by remember { mutableStateOf<Song?>(null) }
    val deleteConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val song = pendingConsentDelete
        pendingConsentDelete = null
        if (result.resultCode == Activity.RESULT_OK && song != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // MediaStore performs the deletion itself after the user approves the request.
                viewModel.onSongDeleted(song)
            } else {
                scope.launch {
                    if (MusicLibrary.deleteSong(context, song) == SongDeleteResult.Deleted) {
                        viewModel.onSongDeleted(song)
                    }
                }
            }
        }
    }
    var pendingPermissionDelete by remember { mutableStateOf<Song?>(null) }
    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val song = pendingPermissionDelete
        pendingPermissionDelete = null
        if (granted && song != null) {
            scope.launch {
                if (MusicLibrary.deleteSong(context, song) == SongDeleteResult.Deleted) {
                    viewModel.onSongDeleted(song)
                }
            }
        }
    }
    val requestSongDelete: (Song) -> Unit = { song ->
        scope.launch {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val request = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, listOf(song.contentUri))
                    }.getOrNull()
                    if (request != null) {
                        pendingConsentDelete = song
                        deleteConsentLauncher.launch(
                            IntentSenderRequest.Builder(request.intentSender).build(),
                        )
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    when (val result = MusicLibrary.deleteSong(context, song)) {
                        SongDeleteResult.Deleted -> viewModel.onSongDeleted(song)
                        is SongDeleteResult.UserActionRequired -> {
                            pendingConsentDelete = song
                            deleteConsentLauncher.launch(
                                IntentSenderRequest.Builder(result.intentSender).build(),
                            )
                        }
                        SongDeleteResult.Failed -> Unit
                    }
                }
                else -> {
                    val permission = legacyWritePermission()
                    if (
                        ContextCompat.checkSelfPermission(context, permission) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        if (MusicLibrary.deleteSong(context, song) == SongDeleteResult.Deleted) {
                            viewModel.onSongDeleted(song)
                        }
                    } else {
                        pendingPermissionDelete = song
                        writePermissionLauncher.launch(permission)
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

    val motionScheme = MaterialTheme.motionScheme
    val searchBarShape = MaterialTheme.shapes.extraLarge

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
                    val searchBarModifier = Modifier
                        .sharedBounds(
                            sharedContentState = searchBarState,
                            animatedVisibilityScope = this@AnimatedContent,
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
                        animatedVisibilityScope = this@AnimatedContent,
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
                            onSongMenuClick = { songs, index ->
                                if (index in songs.indices) {
                                    menuTarget = SongMenuTarget(songs[index], songs, index)
                                }
                            },
                            onSortSelected = viewModel::selectSort,
                            onShufflePlay = viewModel::shufflePlay,
                            onSearchClick = { searchOpen = true },
                            onRequestPermission = { permissionLauncher.launch(audioPermission) },
                            onOpenSettings = { openAppSettings(context) },
                            onRefresh = viewModel::refreshLibrary,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onAddSongsToPlaylist = viewModel::addSongsToPlaylist,
                            openRequest = libraryOpenRequest,
                            onOpenRequestHandled = { libraryOpenRequest = null },
                            searchBarModifier = searchBarModifier,
                            searchIconModifier = searchIconModifier,
                        )
                    }
                }
            }

            PlayerHost(
                viewModel = viewModel,
                likedSongIds = uiState.likedSongIds,
                playerExpanded = playerExpanded,
                libraryVisibleFraction = libraryVisibleFraction,
                onExpand = { playerExpanded = true },
                onCollapse = { playerExpanded = false },
                onOpenAlbum = { songId ->
                    playerExpanded = false
                    searchOpen = false
                    libraryOpenRequest = LibraryOpenRequest.Album(songId)
                },
                onOpenArtist = { songId ->
                    playerExpanded = false
                    searchOpen = false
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
                        shareSong(context, song)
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
                        deleteSong = song
                    },
                    onPlaylist = {
                        menuTarget = null
                        playlistSongId = song.id
                    },
                )
            }

            playlistSongId?.let { songId ->
                AddToPlaylistDrawer(
                    songId = songId,
                    playlists = uiState.playlists,
                    onDismissRequest = { playlistSongId = null },
                    onCreatePlaylist = viewModel::createPlaylist,
                    onAddToPlaylists = { playlistIds ->
                        playlistSongId = null
                        viewModel.addSongToPlaylists(songId, playlistIds)
                    },
                )
            }

            deleteSong?.let { song ->
                DeleteSongDialog(
                    song = song,
                    onDismiss = { deleteSong = null },
                    onConfirm = {
                        deleteSong = null
                        requestSongDelete(song)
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
    libraryVisibleFraction: MutableFloatState,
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

    Box(modifier = modifier) {
        PlayerOverlay(
            visible = playerExpanded && currentSong != null,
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
}

private data class SongMenuTarget(
    val song: Song,
    val queue: List<Song>,
    val index: Int,
)

private fun shareSong(context: Context, song: Song) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/*"
        putExtra(Intent.EXTRA_STREAM, song.contentUri)
        putExtra(Intent.EXTRA_SUBJECT, song.title)
        clipData = ClipData.newUri(context.contentResolver, song.title, song.contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.action_share)))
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
