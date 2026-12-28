package com.xucenh.harmona.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

enum class ArtworkSize(val pixels: Int) {
    Thumbnail(192),
    Large(768),
}

@Composable
fun AlbumArt(
    song: Song?,
    shape: Shape,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    size: ArtworkSize = ArtworkSize.Thumbnail,
    canLoad: () -> Boolean = { true },
) {
    val context = LocalContext.current
    val albumId = song?.albumId ?: 0L
    val currentCanLoad by rememberUpdatedState(canLoad)
    val artwork by produceState<ImageBitmap?>(
        initialValue = ArtworkCache.get(albumId, size)
            ?: if (size == ArtworkSize.Large) ArtworkCache.get(albumId, ArtworkSize.Thumbnail) else null,
        key1 = song?.id,
        key2 = size,
    ) {
        val current = song
        if (current == null) {
            value = null
            return@produceState
        }
        ArtworkCache.get(current.albumId, size)?.let {
            value = it
            return@produceState
        }
        if (ArtworkCache.isMissing(current)) return@produceState
        if (!currentCanLoad()) {
            snapshotFlow { currentCanLoad() }.first { it }
        }
        val loaded = withContext(Dispatchers.IO) {
            loadArtwork(context, current, size.pixels)?.also { bitmap ->
                ArtworkCache.put(current.albumId, size, bitmap)
            }
        }
        if (loaded != null) {
            value = loaded
        } else {
            ArtworkCache.markMissing(current)
        }
    }

    val bitmap = artwork
    Box(
        modifier = modifier
            .then(if (shape == RectangleShape) Modifier else Modifier.clip(shape))
            .then(
                if (bitmap == null) {
                    Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.album_art_description),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = stringResource(R.string.album_art_description),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private val artworkSemaphore = Semaphore(permits = 3)

private suspend fun loadArtwork(context: Context, song: Song, sizePx: Int): ImageBitmap? =
    artworkSemaphore.withPermit {
        song.artworkUri?.let { uri ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
                        ?.let { return@withPermit it.asImageBitmap() }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        decodeSampled(stream.readBytes(), sizePx)?.let { return@withPermit it.asImageBitmap() }
                    }
                }
            } catch (_: Exception) {
                // Fall through to embedded artwork.
            }
        }
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, song.contentUri)
            retriever.embeddedPicture
                ?.let { decodeSampled(it, sizePx) }
                ?.asImageBitmap()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

private fun decodeSampled(bytes: ByteArray, sizePx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= sizePx && bounds.outHeight / (sample * 2) >= sizePx) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

internal suspend fun loadArtworkForPalette(context: Context, song: Song): ImageBitmap? {
    ArtworkCache.get(song.albumId, ArtworkSize.Thumbnail)?.let { return it }
    ArtworkCache.get(song.albumId, ArtworkSize.Large)?.let { return it }
    return cachedArtwork(context, song, ArtworkSize.Thumbnail)
}

suspend fun preloadArtwork(context: Context, song: Song, size: ArtworkSize) {
    cachedArtwork(context, song, size)
}

private suspend fun cachedArtwork(
    context: Context,
    song: Song,
    size: ArtworkSize,
): ImageBitmap? {
    ArtworkCache.get(song.albumId, size)?.let { return it }
    if (ArtworkCache.isMissing(song)) return null
    val loaded = withContext(Dispatchers.IO) {
        loadArtwork(context, song, size.pixels)
    }
    if (loaded != null) {
        ArtworkCache.put(song.albumId, size, loaded)
    } else {
        ArtworkCache.markMissing(song)
    }
    return loaded
}

private object ArtworkCache {
    private val thumbnails = LruCache<Long, ImageBitmap>(40)
    private val large = LruCache<Long, ImageBitmap>(6)
    private val missingSongIds = mutableSetOf<Long>()

    @Synchronized
    fun get(albumId: Long, size: ArtworkSize): ImageBitmap? {
        if (albumId <= 0) return null
        return (if (size == ArtworkSize.Large) large else thumbnails).get(albumId)
    }

    @Synchronized
    fun put(albumId: Long, size: ArtworkSize, bitmap: ImageBitmap) {
        if (albumId > 0) (if (size == ArtworkSize.Large) large else thumbnails).put(albumId, bitmap)
    }

    @Synchronized
    fun isMissing(song: Song): Boolean = missingKey(song) in missingSongIds

    @Synchronized
    fun markMissing(song: Song) {
        if (missingSongIds.size < 512) missingSongIds += missingKey(song)
    }

    private fun missingKey(song: Song): Long =
        if (song.albumId > 0L) -song.albumId else song.id
}
