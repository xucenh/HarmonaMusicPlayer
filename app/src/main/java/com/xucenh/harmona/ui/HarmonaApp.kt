package com.xucenh.harmona.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xucenh.harmona.ui.library.LibraryScreen
import com.xucenh.harmona.ui.library.SearchScreen
import com.xucenh.harmona.ui.player.MiniPlayerBar
import com.xucenh.harmona.ui.player.PlayerOverlay

@Composable
fun HarmonaApp(viewModel: HarmonaViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }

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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
    }

    val currentSong = uiState.playback.currentSong
    LaunchedEffect(currentSong?.id) {
        if (currentSong == null) playerExpanded = false
    }

    val readyLibrary = uiState.library as? LibraryUiState.Ready

    LaunchedEffect(readyLibrary == null) {
        if (readyLibrary == null) searchOpen = false
    }

    val motionScheme = MaterialTheme.motionScheme
    val searchBarShape = MaterialTheme.shapes.extraLarge

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(modifier = Modifier.fillMaxSize()) {
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                val searchBarState = rememberSharedContentState(key = "librarySearchBar")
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
                            boundsTransform = BoundsTransform { _, _ ->
                                motionScheme.defaultSpatialSpec()
                            },
                            zIndexInOverlay = 1f,
                        )
                        .clip(searchBarShape)
                    if (showSearch) {
                        SearchScreen(
                            songs = readyLibrary?.songs.orEmpty(),
                            currentSongId = currentSong?.id,
                            onSongClick = { resultSongs, index ->
                                viewModel.play(resultSongs, index)
                            },
                            onBack = { searchOpen = false },
                            searchBarModifier = searchBarModifier,
                        )
                    } else {
                        LibraryScreen(
                            state = uiState.library,
                            sort = uiState.sort,
                            currentSongId = currentSong?.id,
                            likedSongIds = uiState.likedSongIds,
                            playlists = uiState.playlists,
                            permissionDenied = permissionDenied,
                            onSongClick = viewModel::play,
                            onSortSelected = viewModel::selectSort,
                            onShufflePlay = viewModel::shufflePlay,
                            onSearchClick = { searchOpen = true },
                            onRequestPermission = { permissionLauncher.launch(audioPermission) },
                            onOpenSettings = { openAppSettings(context) },
                            onRefresh = viewModel::refreshLibrary,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onAddSongsToPlaylist = viewModel::addSongsToPlaylist,
                            searchBarModifier = searchBarModifier,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = currentSong != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                currentSong?.let { song ->
                    MiniPlayerBar(
                        song = song,
                        previousSong = uiState.playback.previousSong,
                        nextSong = uiState.playback.nextSong,
                        isPlaying = uiState.playback.isPlaying,
                        onTogglePlay = viewModel::togglePlayPause,
                        onExpand = { playerExpanded = true },
                        onNext = viewModel::next,
                        onPrevious = viewModel::previousTrack,
                    )
                }
            }

            PlayerOverlay(
                visible = playerExpanded && currentSong != null,
                song = currentSong,
                playback = uiState.playback,
                positionMs = viewModel.positionMs,
                liked = currentSong?.id?.let { it in uiState.likedSongIds } == true,
                onTogglePlay = viewModel::togglePlayPause,
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onPreviousTrack = viewModel::previousTrack,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleLike = { currentSong?.let { viewModel.toggleLike(it.id) } },
                onSeek = viewModel::seekTo,
                onCollapse = { playerExpanded = false },
            )
        }
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )
    context.startActivity(intent)
}
