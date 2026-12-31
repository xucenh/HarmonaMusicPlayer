package com.xucenh.harmona.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.util.Size
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.PlaybackPendingIntentBuilder
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.xucenh.harmona.BuildConfig
import com.xucenh.harmona.HarmonaApplication
import com.xucenh.harmona.MainActivity
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AppSettingsRepository
import com.xucenh.harmona.diagnostics.AppLog
import com.xucenh.harmona.rooms.RoomEvent
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var bitmapLoader: ThumbnailBitmapLoader? = null
    private var notificationControllerRelease: (() -> Unit)? = null
    private lateinit var notificationManager: NotificationManager
    private lateinit var contentPendingIntent: PendingIntent
    private lateinit var startSelfIntent: Intent
    private val notificationExecutor: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor()
    private var notificationFuture: ScheduledFuture<*>? = null
    private val notificationGeneration = AtomicLong()
    private var notificationArtworkCache: LruCache<Uri, Bitmap>? = null
    private var pendingShuffleOrder: PendingShuffleOrder? = null
    private var consecutivePlaybackErrorSkips = 0
    @Volatile
    private var foregroundStarted = false
    private val settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val roomScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var exoPlayer: ExoPlayer
    private var roomPlaybackController: RoomPlaybackController? = null
    private val settingsRepository: AppSettingsRepository by lazy {
        (application as HarmonaApplication).settingsRepository
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        notificationArtworkCache = LruCache(4)
        createNotificationChannel()
        contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        startSelfIntent = Intent(this, PlaybackService::class.java)

        val initialSettings = settingsRepository.settings.value
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(initialSettings.pauseWhenHeadphonesDisconnect)
            .build()
        exoPlayer = player
        player.addListener(
            object : Player.Listener {
                override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                    applyPendingShuffleOrder(player)
                }

                override fun onPlayerError(error: PlaybackException) {
                    handlePlayerError(player, error)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) consecutivePlaybackErrorSkips = 0
                }
            },
        )
        val app = application as HarmonaApplication
        val roomTrackCache = RoomTrackCache(
            dir = File(filesDir, "room_tracks"),
            client = app.api.okHttpClient,
            scope = roomScope,
        )
        val roomController = RoomPlaybackController(
            player = player,
            store = app.roomPlaybackStore,
            authStore = app.authStore,
            baseUrl = BuildConfig.BASE_URL,
            okHttpClient = app.api.okHttpClient,
            scope = roomScope,
            trackCache = roomTrackCache,
            onPlayerUpdated = { mediaSession?.let(::updateNotification) },
        )
        roomPlaybackController = roomController
        val roomAwarePlayer = RoomAwarePlayer(player, roomController)
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val loader = ThumbnailBitmapLoader(this)
        bitmapLoader = loader
        mediaSession = MediaSession.Builder(this, roomAwarePlayer)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(loader)
            .setCallback(
                object : MediaSession.Callback {
                    override fun onConnect(
                        session: MediaSession,
                        controller: MediaSession.ControllerInfo,
                    ): MediaSession.ConnectionResult {
                        val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                        if (controller.connectionHints.getBoolean(
                                MEDIA_NOTIFICATION_CONTROLLER_HINT,
                                false,
                            )
                        ) {
                            return MediaSession.ConnectionResult.accept(
                                sessionCommands,
                                playerCommands.buildUpon()
                                    .remove(Player.COMMAND_GET_TIMELINE)
                                    .build(),
                            )
                        }
                        return MediaSession.ConnectionResult.accept(
                            sessionCommands.buildUpon()
                                .add(setShuffleOrderCommand())
                                .add(roomJoinCommand())
                                .add(roomLeaveCommand())
                                .add(roomEventCommand())
                                .build(),
                            playerCommands,
                        )
                    }

                    override fun onCustomCommand(
                        session: MediaSession,
                        controller: MediaSession.ControllerInfo,
                        customCommand: SessionCommand,
                        args: Bundle,
                    ): ListenableFuture<SessionResult> {
                        when (customCommand.customAction) {
                            ROOM_JOIN_ACTION -> {
                                val roomId = args.getString(ROOM_ID_KEY)
                                val roomName = args.getString(ROOM_NAME_KEY).orEmpty()
                                if (roomId.isNullOrEmpty()) {
                                    return Futures.immediateFuture(
                                        SessionResult(SessionError.ERROR_BAD_VALUE),
                                    )
                                }
                                roomPlaybackController?.join(roomId, roomName)
                                return Futures.immediateFuture(
                                    SessionResult(SessionResult.RESULT_SUCCESS),
                                )
                            }
                            ROOM_LEAVE_ACTION -> {
                                roomPlaybackController?.leave()
                                return Futures.immediateFuture(
                                    SessionResult(SessionResult.RESULT_SUCCESS),
                                )
                            }
                            ROOM_EVENT_ACTION -> {
                                val event = roomEventFromArgs(args)
                                if (event == null) {
                                    return Futures.immediateFuture(
                                        SessionResult(SessionError.ERROR_BAD_VALUE),
                                    )
                                }
                                if (event is RoomEvent.Leave) {
                                    roomPlaybackController?.leave()
                                } else {
                                    roomPlaybackController?.sendEvent(event)
                                }
                                return Futures.immediateFuture(
                                    SessionResult(SessionResult.RESULT_SUCCESS),
                                )
                            }
                            SET_SHUFFLE_ORDER_ACTION -> Unit
                            else -> return Futures.immediateFuture(
                                SessionResult(SessionError.ERROR_NOT_SUPPORTED),
                            )
                        }
                        val player = exoPlayer
                        val order = args.getIntArray(SHUFFLE_ORDER_KEY)?.toList()
                            ?: run {
                                AppLog.warn("Shuffle", "Rejected shuffle order: missing order data")
                                return Futures.immediateFuture(
                                    SessionResult(SessionError.ERROR_BAD_VALUE),
                                )
                            }
                        val fingerprint = args.getLong(
                            SHUFFLE_FINGERPRINT_KEY,
                            Long.MIN_VALUE,
                        )
                        if (
                            order.isEmpty() ||
                            !isValidShuffleOrder(order, order.size) ||
                            fingerprint == Long.MIN_VALUE
                        ) {
                            AppLog.warn(
                                "Shuffle",
                                "Rejected shuffle order: invalid payload " +
                                    "(orderSize=${order.size}, fingerprint=$fingerprint)",
                            )
                            return Futures.immediateFuture(
                                SessionResult(SessionError.ERROR_BAD_VALUE),
                            )
                        }
                        when {
                            player.mediaItemCount == order.size -> {
                                if (playerQueueFingerprint(player) != fingerprint) {
                                    AppLog.warn(
                                        "Shuffle",
                                        "Rejected shuffle order: queue fingerprint mismatch " +
                                            "(queueSize=${player.mediaItemCount}, " +
                                            "orderSize=${order.size})",
                                    )
                                    return Futures.immediateFuture(
                                        SessionResult(SessionError.ERROR_BAD_VALUE),
                                    )
                                }
                                if (!applyShuffleOrder(player, order)) {
                                    return Futures.immediateFuture(
                                        SessionResult(SessionError.ERROR_INVALID_STATE),
                                    )
                                }
                            }
                            player.mediaItemCount == 0 &&
                                player.playbackState == Player.STATE_IDLE -> {
                                pendingShuffleOrder = PendingShuffleOrder(order, fingerprint)
                            }
                            else -> {
                                AppLog.warn(
                                    "Shuffle",
                                    "Rejected shuffle order: queue not ready " +
                                        "(queueSize=${player.mediaItemCount}, " +
                                        "queueState=${player.playbackState}, orderSize=${order.size})",
                                )
                                return Futures.immediateFuture(
                                    SessionResult(SessionError.ERROR_BAD_VALUE),
                                )
                            }
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                },
            )
            .build()
        val controllerFuture = MediaController.Builder(
            this,
            SessionToken(this, ComponentName(this, PlaybackService::class.java)),
        )
            .setConnectionHints(
                Bundle().apply { putBoolean(MEDIA_NOTIFICATION_CONTROLLER_HINT, true) },
            )
            .buildAsync()
        notificationControllerRelease = { MediaController.releaseFuture(controllerFuture) }
        settingsScope.launch {
            settingsRepository.settings.collect { settings ->
                exoPlayer.setSkipSilenceEnabled(settings.skipSilence)
                exoPlayer.setHandleAudioBecomingNoisy(settings.pauseWhenHeadphonesDisconnect)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    private fun applyPendingShuffleOrder(player: Player) {
        val pending = pendingShuffleOrder ?: return
        if (player.mediaItemCount == 0) return
        pendingShuffleOrder = null
        if (pending.order.isEmpty() || !isValidShuffleOrder(pending.order, pending.order.size)) {
            AppLog.warn(
                "Shuffle",
                "Dropped invalid pending shuffle order (orderSize=${pending.order.size})",
            )
            return
        }
        if (player.mediaItemCount != pending.order.size) return
        if (playerQueueFingerprint(player) != pending.fingerprint) return
        if (!applyShuffleOrder(player, pending.order)) {
            AppLog.warn(
                "Shuffle",
                "Pending shuffle order could not be applied (queueSize=${player.mediaItemCount})",
            )
        }
    }

    private fun applyShuffleOrder(player: Player, order: List<Int>): Boolean {
        val exoPlayer = player as? ExoPlayer
            ?: run {
                AppLog.warn("Shuffle", "Cannot apply shuffle order: player is not an ExoPlayer")
                return false
            }
        return try {
            exoPlayer.setShuffleOrder(
                ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), System.nanoTime()),
            )
            true
        } catch (e: Exception) {
            AppLog.error(
                "Shuffle",
                "Failed to apply shuffle order " +
                    "(queueSize=${player.mediaItemCount}, orderSize=${order.size})",
                e,
            )
            false
        }
    }

    private fun handlePlayerError(player: Player, error: PlaybackException) {
        val item = player.currentMediaItem
        val resumePlayback = player.playWhenReady || player.isPlaying
        AppLog.error(
            "Playback",
            "Playback error: code=${error.errorCodeName} (${error.errorCode}), " +
                "mediaId=${item?.mediaId}, title=${item?.mediaMetadata?.title}, " +
                "uri=${item?.localConfiguration?.uri}, " +
                "index=${player.currentMediaItemIndex}, queueSize=${player.mediaItemCount}, " +
                "shuffle=${player.shuffleModeEnabled}, repeat=${player.repeatMode}, " +
                "state=${player.playbackState}, playWhenReady=${player.playWhenReady}, " +
                "failedTrackSkips=$consecutivePlaybackErrorSkips",
            error,
        )
        if (roomPlaybackController?.isRoomModeActive() == true) {
            AppLog.warn(
                "Room",
                "Ignoring local playback error while in room mode " +
                    "(code=${error.errorCodeName})",
            )
            return
        }
        if (consecutivePlaybackErrorSkips >= MAX_CONSECUTIVE_SKIPS) {
            AppLog.error(
                "Playback",
                "Stopping playback after $consecutivePlaybackErrorSkips failed tracks",
            )
            pauseAfterPlaybackError(player)
            return
        }
        if (!player.hasNextMediaItem()) {
            AppLog.error("Playback", "No next track available after playback error")
            pauseAfterPlaybackError(player)
            return
        }
        consecutivePlaybackErrorSkips += 1
        try {
            player.seekToNextMediaItem()
            player.prepare()
            if (resumePlayback) player.play()
            AppLog.warn(
                "Playback",
                "Skipped an unplayable track and " +
                    (if (resumePlayback) "continued" else "stayed paused") +
                    " (${consecutivePlaybackErrorSkips}/$MAX_CONSECUTIVE_SKIPS)",
            )
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to skip the unplayable track", e)
            pauseAfterPlaybackError(player)
        }
    }

    private fun pauseAfterPlaybackError(player: Player) {
        consecutivePlaybackErrorSkips = 0
        try {
            player.pause()
        } catch (e: Exception) {
            AppLog.error("Playback", "Failed to pause after playback error", e)
        }
    }

    private fun playerQueueFingerprint(player: Player): Long =
        queueFingerprint(player.mediaItemCount) { index ->
            player.getMediaItemAt(index).mediaId.toLongOrNull()
        }

    @Deprecated("Deprecated in Media3; handled by our background notification updater.")
    override fun onUpdateNotification(session: MediaSession) {
        updateNotification(session)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        createNotificationChannel()
        mediaSession?.let(::updateNotification)
    }

    private fun updateNotification(session: MediaSession) {
        val player = session.player
        val state = player.playbackState
        val hasMedia = player.mediaItemCount > 0 && player.currentMediaItem != null
        if (!hasMedia || state == Player.STATE_IDLE) {
            removeNotificationAsync()
            return
        }
        val metadata = player.mediaMetadata
        val snapshot = NotificationSnapshot(
            sessionId = session.id,
            token = session.platformToken,
            title = metadata.title?.toString() ?: getString(R.string.app_name),
            artist = metadata.artist?.toString().orEmpty(),
            artworkUri = metadata.artworkUri,
            playing = player.playWhenReady && state != Player.STATE_ENDED,
        )
        val generation = notificationGeneration.incrementAndGet()
        notificationFuture?.cancel(false)
        val delayMs = if (foregroundStarted) NOTIFICATION_DEBOUNCE_MS else 0L
        notificationFuture = notificationExecutor.schedule(
            {
                if (generation != notificationGeneration.get()) return@schedule
                try {
                    val notification = buildNotification(snapshot) ?: return@schedule
                    if (!foregroundStarted) {
                        foregroundStarted = true
                        ContextCompat.startForegroundService(this, startSelfIntent)
                        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                        } else {
                            0
                        }
                        ServiceCompat.startForeground(
                            this,
                            NOTIFICATION_ID,
                            notification,
                            foregroundType,
                        )
                    } else {
                        notificationManager.notify(NOTIFICATION_ID, notification)
                    }
                } catch (e: Exception) {
                    AppLog.error("Notification", "Failed to post playback notification", e)
                }
            },
            delayMs,
            TimeUnit.MILLISECONDS,
        )
    }

    private fun removeNotificationAsync() {
        val generation = notificationGeneration.incrementAndGet()
        notificationFuture?.cancel(false)
        notificationFuture = notificationExecutor.schedule(
            {
                if (generation != notificationGeneration.get()) return@schedule
                try {
                    if (foregroundStarted) {
                        foregroundStarted = false
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    }
                    notificationManager.cancel(NOTIFICATION_ID)
                } catch (e: Exception) {
                    AppLog.error("Notification", "Failed to remove playback notification", e)
                }
            },
            0L,
            TimeUnit.MILLISECONDS,
        )
    }

    private fun buildNotification(snapshot: NotificationSnapshot): Notification? {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        builder
            .setSmallIcon(R.drawable.ic_stat_music)
            .setContentTitle(snapshot.title)
            .setContentText(snapshot.artist)
            .setContentIntent(contentPendingIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(snapshot.playing)
        loadNotificationArtwork(snapshot.artworkUri)?.let(builder::setLargeIcon)
        builder.addAction(
            mediaAction(
                android.R.drawable.ic_media_previous,
                getString(R.string.action_previous),
                mediaActionIntent(
                    snapshot.sessionId,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    startForeground = false,
                ),
            ),
        )
        builder.addAction(
            mediaAction(
                if (snapshot.playing) {
                    android.R.drawable.ic_media_pause
                } else {
                    android.R.drawable.ic_media_play
                },
                getString(if (snapshot.playing) R.string.action_pause else R.string.action_play),
                mediaActionIntent(
                    snapshot.sessionId,
                    Player.COMMAND_PLAY_PAUSE,
                    startForeground = !snapshot.playing,
                ),
            ),
        )
        builder.addAction(
            mediaAction(
                android.R.drawable.ic_media_next,
                getString(R.string.action_next),
                mediaActionIntent(
                    snapshot.sessionId,
                    Player.COMMAND_SEEK_TO_NEXT,
                    startForeground = false,
                ),
            ),
        )
        builder.setStyle(
            Notification.MediaStyle()
                .setMediaSession(snapshot.token)
                .setShowActionsInCompactView(0, 1, 2),
        )
        return builder.build()
    }

    private fun mediaAction(icon: Int, title: String, intent: PendingIntent): Notification.Action =
        Notification.Action.Builder(Icon.createWithResource(this, icon), title, intent).build()

    private fun mediaActionIntent(
        sessionId: String,
        command: Int,
        startForeground: Boolean,
    ): PendingIntent = PlaybackPendingIntentBuilder(this, command, PlaybackService::class.java)
        .setStartAsForegroundService(startForeground)
        .setSessionId(sessionId)
        .build()

    private fun loadNotificationArtwork(uri: Uri?): Bitmap? {
        if (uri == null) return null
        val cache = notificationArtworkCache ?: return null
        cache.get(uri)?.let { return it }
        val bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentResolver.loadThumbnail(uri, Size(256, 256), null)
            } else {
                contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            }
        }.getOrNull() ?: return null
        cache.put(uri, bitmap)
        return bitmap
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (roomPlaybackController?.isRoomModeActive() == true) {
            return
        }
        val player = exoPlayer
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
            super.onTaskRemoved(rootIntent)
        }
        // While playback is active, do not delegate to MediaSessionService.onTaskRemoved: it
        // stops and pauses the player unless Media3's own notification manager owns the
        // foreground notification, which this service bypasses for its custom notification.
    }

    override fun onDestroy() {
        roomPlaybackController?.close()
        roomPlaybackController = null
        roomScope.cancel()
        settingsScope.cancel()
        notificationControllerRelease?.invoke()
        notificationControllerRelease = null
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        bitmapLoader?.shutdown()
        bitmapLoader = null
        notificationGeneration.incrementAndGet()
        notificationFuture?.cancel(false)
        notificationFuture = null
        notificationExecutor.execute {
            try {
                if (foregroundStarted) {
                    foregroundStarted = false
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                }
                notificationManager.cancel(NOTIFICATION_ID)
            } catch (e: Exception) {
                AppLog.error("Notification", "Failed to clean up playback notification", e)
            }
        }
        notificationExecutor.shutdown()
        super.onDestroy()
    }

    private data class NotificationSnapshot(
        val sessionId: String,
        val token: android.media.session.MediaSession.Token,
        val title: String,
        val artist: String,
        val artworkUri: Uri?,
        val playing: Boolean,
    )

    private data class PendingShuffleOrder(
        val order: List<Int>,
        val fingerprint: Long,
    )

    private companion object {
        const val CHANNEL_ID = "harmona_playback"
        const val NOTIFICATION_ID = 1001
        const val NOTIFICATION_DEBOUNCE_MS = 120L
        const val MAX_CONSECUTIVE_SKIPS = 5
        const val MEDIA_NOTIFICATION_CONTROLLER_HINT =
            "androidx.media3.session.MediaNotificationManager"
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private class ThumbnailBitmapLoader(context: Context) : BitmapLoader {
    private val appContext = context.applicationContext
    private val cache = LruCache<Uri, Bitmap>(8)
    private val failedUris = ConcurrentHashMap.newKeySet<Uri>()
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val placeholder: Bitmap by lazy {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    }

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = submit {
        BitmapFactory.decodeByteArray(data, 0, data.size) ?: placeholder
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = submit {
        cache.get(uri)?.let { return@submit it }
        if (uri in failedUris) return@submit placeholder
        try {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appContext.contentResolver.loadThumbnail(uri, Size(256, 256), null)
            } else {
                appContext.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            }
            if (bitmap != null) {
                cache.put(uri, bitmap)
                bitmap
            } else {
                failedUris += uri
                placeholder
            }
        } catch (_: Exception) {
            failedUris += uri
            placeholder
        }
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap> {
        metadata.artworkUri?.let { return loadBitmap(it) }
        metadata.artworkData?.let { return decodeBitmap(it) }
        return Futures.immediateFuture(placeholder)
    }

    private fun submit(block: () -> Bitmap): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        executor.execute {
            try {
                future.set(block())
            } catch (_: Throwable) {
                future.set(placeholder)
            }
        }
        return future
    }

    fun shutdown() {
        cache.evictAll()
        failedUris.clear()
        executor.shutdownNow()
    }
}
