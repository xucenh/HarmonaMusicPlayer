package com.xucenh.harmona.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.components.loadArtworkForPalette
import com.xucenh.harmona.ui.theme.rememberAlbumColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot

@Composable
internal fun AlbumColorTheme(
    song: Song?,
    content: @Composable () -> Unit,
) {
    val baseScheme = MaterialTheme.colorScheme
    val seed = rememberAlbumMaterialColor(song)
    val colorScheme = rememberAlbumColorScheme(seed, baseScheme)
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
internal fun rememberAlbumMaterialColor(song: Song?): Int? {
    val context = LocalContext.current
    var seed by remember { mutableStateOf(AlbumMaterialColorCache.cached(song)) }
    LaunchedEffect(song?.id, song?.albumId) {
        val current = song
        if (current == null) {
            seed = null
            return@LaunchedEffect
        }
        val cached = AlbumMaterialColorCache.cached(current)
        if (cached != null) {
            seed = cached
            return@LaunchedEffect
        }
        if (AlbumMaterialColorCache.isMissing(current)) {
            seed = null
            return@LaunchedEffect
        }
        // Keep the previous color while the new track's artwork is analyzed.
        seed = AlbumMaterialColorCache.load(context, current)
    }
    return seed
}

private object AlbumMaterialColorCache {
    private val colors = LruCache<Long, Int>(32)
    private val missing = mutableSetOf<Long>()

    @Synchronized
    fun cached(song: Song?): Int? {
        if (song == null) return null
        return colors.get(key(song))
    }

    @Synchronized
    fun isMissing(song: Song): Boolean = key(song) in missing

    suspend fun load(context: Context, song: Song): Int? {
        val cacheKey = key(song)
        synchronized(this) {
            colors.get(cacheKey)?.let { return it }
            if (cacheKey in missing) return null
        }
        val artwork = loadArtworkForPalette(context, song)
        if (artwork == null) {
            synchronized(this) { markMissing(cacheKey) }
            return null
        }
        val seed = withContext(Dispatchers.Default) {
            runCatching {
                extractMaterialSeed(artwork.asAndroidBitmap())
            }.getOrNull()
        }
        synchronized(this) {
            if (seed != null) {
                colors.put(cacheKey, seed)
            } else {
                markMissing(cacheKey)
            }
        }
        return seed
    }

    private fun markMissing(cacheKey: Long) {
        if (missing.size < MAX_MISSING_CACHE) missing += cacheKey
    }

    private fun key(song: Song): Long =
        if (song.albumId > 0L) song.albumId else -song.id

    private const val MAX_MISSING_CACHE = 512
}

private fun extractMaterialSeed(bitmap: Bitmap): Int? {
    val readableBitmap = if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        bitmap.config == Bitmap.Config.HARDWARE
    ) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        bitmap
    }
    val palette = Palette.from(readableBitmap)
        .maximumColorCount(PALETTE_COLOR_COUNT)
        .generate()
    return selectMaterialSeed(palette)
}

private fun selectMaterialSeed(palette: Palette): Int? {
    val swatches = palette.swatches
    if (swatches.isEmpty()) return null
    // Weight colorfulness by how much of the artwork each swatch covers. Small accent details
    // then lose to a dominant album color instead of hijacking the whole player theme.
    var best = palette.dominantSwatch ?: swatches.first()
    var bestScore = 0.0
    val lab = DoubleArray(3)
    for (swatch in swatches) {
        ColorUtils.colorToLAB(swatch.rgb, lab)
        val chroma = hypot(lab[1], lab[2])
        if (chroma < MIN_SEED_CHROMA) continue
        val score = swatch.population * chroma
        if (score > bestScore) {
            bestScore = score
            best = swatch
        }
    }
    return best.rgb
}

private const val PALETTE_COLOR_COUNT = 24
private const val MIN_SEED_CHROMA = 4.0
