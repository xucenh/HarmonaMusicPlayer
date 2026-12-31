package com.xucenh.harmona.playback

import androidx.media3.common.C
import com.xucenh.harmona.diagnostics.AppLog
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

internal data class ContentRangeInfo(
    val start: Long,
    val end: Long,
    val total: Long?,
)

internal fun parseContentRange(header: String?): ContentRangeInfo? {
    val value = header?.trim() ?: return null
    if (!value.startsWith("bytes ", ignoreCase = true)) return null
    val rest = value.substring(6).trim()
    val slash = rest.indexOf('/')
    if (slash < 0) return null
    val rangePart = rest.substring(0, slash).trim()
    val totalPart = rest.substring(slash + 1).trim()
    val total = if (totalPart == "*") null else (totalPart.toLongOrNull() ?: return null)
    if (rangePart == "*") return ContentRangeInfo(-1L, -1L, total)
    val dash = rangePart.indexOf('-')
    if (dash < 0) return null
    val start = rangePart.substring(0, dash).trim().toLongOrNull() ?: return null
    val end = rangePart.substring(dash + 1).trim().toLongOrNull() ?: return null
    return ContentRangeInfo(start, end, total)
}

internal class TrackState(val trackId: Long, initialBytes: Long) {
    val lock = Object()
    var downloadedBytes: Long = initialBytes
    var totalBytes: Long = C.LENGTH_UNSET.toLong()
    var complete: Boolean = false
    var headersReceived: Boolean = false
    var cancelled: Boolean = false
    var failure: IOException? = null
    var prefetchedPrefix: Boolean = initialBytes > 0L
    var underrunReported: Boolean = false
    var waitingReaders: Int = 0
}

internal class TrackHandle(
    val trackId: Long,
    val state: TrackState,
    val partialFile: File,
    val completedFile: File,
    val completed: Boolean,
) {
    val playbackFile: File
        get() = if (completed) completedFile else partialFile
}

/**
 * Persistent, bounded cache of downloaded room tracks plus the downloader that feeds
 * [GrowingFileDataSource] while the file is still being written.
 *
 * Files live in [dir] as `<trackId>.mp3` (completed) and `<trackId>.part` (in progress or
 * prefetched prefix). One network operation runs per track at a time: a full download started by
 * [preparePlayback] resumes from any existing `.part` byte offset with `Range: bytes=N-`, and
 * [prefetch] fills the first N bytes of the up-next track with `Range: bytes=0-(N-1)`.
 */
internal class RoomTrackCache(
    private val dir: File,
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    initialPrefetchBytes: Long = DEFAULT_PREFETCH_BYTES,
    private val maxPrefetchBytes: Long = MAX_PREFETCH_BYTES,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private enum class TrackKind { DOWNLOAD, PREFETCH }

    private class TrackJob(
        val trackId: Long,
        val kind: TrackKind,
        val job: Job,
        val state: TrackState?,
        val partFile: File,
    ) {
        @Volatile
        var deletePartialOnCancel: Boolean = false
    }

    private val lock = Any()
    private val trackJobs = HashMap<Long, TrackJob>()
    private val states = HashMap<Long, TrackState>()
    private var activeTrackId: Long? = null
    private var prefetchTrackId: Long? = null

    @Volatile
    var prefetchTargetBytes: Long = initialPrefetchBytes
        private set

    init {
        if (!dir.exists()) dir.mkdirs()
        cleanStalePartials()
        evictCompleted()
    }

    fun completedFile(trackId: Long): File = File(dir, "$trackId.mp3")

    fun partialFile(trackId: Long): File = File(dir, "$trackId.part")

    /**
     * Prepares local playback for [trackId]: returns the completed cache file when available,
     * otherwise starts (or joins) a single full download and returns a growing-file handle.
     */
    fun preparePlayback(trackId: Long, url: String): TrackHandle {
        synchronized(lock) {
            activeTrackId = trackId
            val completed = completedFile(trackId)
            if (completed.isFile && completed.length() > 0L) {
                touch(completed)
                trackJobs.remove(trackId)?.let { cancelJob(it, deletePartial = false) }
                val length = completed.length()
                val state = TrackState(trackId, length).apply {
                    downloadedBytes = length
                    totalBytes = length
                    complete = true
                }
                val handle = TrackHandle(
                    trackId = trackId,
                    state = state,
                    partialFile = partialFile(trackId),
                    completedFile = completed,
                    completed = true,
                )
                evictCompletedLocked()
                return handle
            }

            // A room plays one track at a time: drop other in-flight downloads and their partials.
            val others = trackJobs.entries
                .filter { it.value.kind == TrackKind.DOWNLOAD && it.key != trackId }
                .map { it.value }
            for (job in others) {
                trackJobs.remove(job.trackId)
                cancelJob(job, deletePartial = true)
            }

            val existing = trackJobs[trackId]
            if (existing?.kind == TrackKind.DOWNLOAD && existing.job.isActive && existing.state != null) {
                return TrackHandle(
                    trackId = trackId,
                    state = existing.state,
                    partialFile = partialFile(trackId),
                    completedFile = completed,
                    completed = false,
                )
            }

            var previousJob: Job? = null
            var hadPrefetch = false
            if (existing != null) {
                trackJobs.remove(trackId)
                if (existing.kind == TrackKind.PREFETCH) {
                    hadPrefetch = true
                    // Keep the prefetched prefix so the full download resumes from it.
                    cancelJob(existing, deletePartial = false)
                    previousJob = existing.job
                } else {
                    cancelJob(existing, deletePartial = true)
                }
            }
            states.remove(trackId)?.let { old ->
                synchronized(old.lock) {
                    old.cancelled = true
                    old.lock.notifyAll()
                }
            }

            val part = partialFile(trackId)
            val initial = if (part.isFile) part.length() else 0L
            val state = TrackState(trackId, initial).apply {
                prefetchedPrefix = initial > 0L || hadPrefetch
            }
            states[trackId] = state
            val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                downloadTrack(trackId, url, state, previousJob)
            }
            val trackJob = TrackJob(trackId, TrackKind.DOWNLOAD, job, state, part)
            trackJobs[trackId] = trackJob
            job.invokeOnCompletion {
                if (trackJob.deletePartialOnCancel) part.delete()
                synchronized(lock) {
                    if (trackJobs[trackId] === trackJob) trackJobs.remove(trackId)
                    states.remove(trackId, state)
                }
            }
            job.start()
            return TrackHandle(
                trackId = trackId,
                state = state,
                partialFile = part,
                completedFile = completed,
                completed = false,
            )
        }
    }

    /**
     * Prefetches the first [prefetchTargetBytes] (adaptive) of [trackId] into its `.part` file.
     * Skips when the track is already complete, already downloading, or has enough prefix.
     */
    fun prefetch(trackId: Long, url: String) {
        synchronized(lock) {
            prefetchTrackId = trackId
            val stale = trackJobs.entries
                .filter { it.value.kind == TrackKind.PREFETCH && it.key != trackId }
                .map { it.value }
            for (job in stale) {
                trackJobs.remove(job.trackId)
                cancelJob(job, deletePartial = true)
            }
            val completed = completedFile(trackId)
            if (completed.isFile && completed.length() > 0L) {
                touch(completed)
                return
            }
            val existing = trackJobs[trackId]
            if (existing?.kind == TrackKind.DOWNLOAD) return
            if (existing?.kind == TrackKind.PREFETCH && existing.job.isActive) return
            val part = partialFile(trackId)
            val current = if (part.isFile) part.length() else 0L
            val target = prefetchTargetBytes
            if (current >= target) return
            if (existing != null) {
                trackJobs.remove(trackId)
                cancelJob(existing, deletePartial = false)
            }
            val previousJob = existing?.job
            val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                prefetchTrack(trackId, url, target, previousJob)
            }
            val trackJob = TrackJob(trackId, TrackKind.PREFETCH, job, null, part)
            trackJobs[trackId] = trackJob
            job.invokeOnCompletion {
                if (trackJob.deletePartialOnCancel) part.delete()
                synchronized(lock) {
                    if (trackJobs[trackId] === trackJob) trackJobs.remove(trackId)
                }
            }
            job.start()
        }
    }

    fun cancelPrefetch(deletePartials: Boolean = true) {
        synchronized(lock) {
            val jobs = trackJobs.values.filter { it.kind == TrackKind.PREFETCH }
            for (job in jobs) {
                trackJobs.remove(job.trackId)
                cancelJob(job, deletePartial = deletePartials)
            }
            prefetchTrackId = null
        }
    }

    fun cancelAll(deletePartials: Boolean = true) {
        synchronized(lock) {
            val jobs = trackJobs.values.toList()
            trackJobs.clear()
            for (job in jobs) cancelJob(job, deletePartial = deletePartials)
            for (state in states.values) {
                synchronized(state.lock) {
                    state.cancelled = true
                    state.lock.notifyAll()
                }
            }
            states.clear()
            activeTrackId = null
            prefetchTrackId = null
        }
    }

    /** Called by [GrowingFileDataSource] when playback catches up with a prefetched prefix. */
    fun onPrefetchUnderrun(trackId: Long) {
        val bumped: Long
        synchronized(lock) {
            val current = prefetchTargetBytes
            if (current >= maxPrefetchBytes) return
            bumped = minOf(current * 2L, maxPrefetchBytes)
            prefetchTargetBytes = bumped
        }
        AppLog.info(
            "Room",
            "Prefetch was too small for track $trackId; raising prefetch target to " +
                "${bumped / 1024} KB",
        )
    }

    internal fun touch(file: File) {
        file.setLastModified(clock())
    }

    internal fun cleanStalePartials(now: Long = clock()) {
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (!file.isFile || !file.name.endsWith(".part")) continue
            val trackId = file.nameWithoutExtension.toLongOrNull()
            val hasCompleted = trackId != null && completedFile(trackId).isFile
            val stale = trackId == null ||
                hasCompleted ||
                now - file.lastModified() > STALE_PART_AGE_MS
            if (stale && file.delete()) {
                AppLog.info("Room", "Removed stale room track partial ${file.name}")
            }
        }
    }

    internal fun evictCompleted(protectedTrackIds: Set<Long> = currentProtectedLocked()) {
        synchronized(lock) { evictCompletedLocked(protectedTrackIds) }
    }

    private fun currentProtectedLocked(): Set<Long> = buildSet {
        activeTrackId?.let(::add)
        prefetchTrackId?.let(::add)
        for (job in trackJobs.values) {
            if (job.kind == TrackKind.DOWNLOAD) add(job.trackId)
        }
    }

    private fun evictCompletedLocked(protectedTrackIds: Set<Long> = currentProtectedLocked()) {
        val files = dir.listFiles { file -> file.isFile && file.name.endsWith(".mp3") }?.toList()
            ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        val candidates = files
            .filter { it.nameWithoutExtension.toLongOrNull() !in protectedTrackIds }
            .sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
        for (file in candidates) {
            if (total <= maxBytes) break
            val length = file.length()
            if (file.delete()) {
                total -= length
                AppLog.info(
                    "Room",
                    "Evicted cached room track ${file.nameWithoutExtension} (${length / 1024} KB)",
                )
            }
        }
    }

    private fun cancelJob(job: TrackJob, deletePartial: Boolean) {
        job.deletePartialOnCancel = deletePartial
        job.state?.let { state ->
            synchronized(state.lock) {
                state.cancelled = true
                state.lock.notifyAll()
            }
        }
        job.job.cancel()
    }

    private suspend fun downloadTrack(
        trackId: Long,
        url: String,
        state: TrackState,
        previousJob: Job?,
    ) {
        val part = partialFile(trackId)
        val completed = completedFile(trackId)
        try {
            previousJob?.cancel()
            previousJob?.join()
            currentCoroutineContext().ensureActive()
            if (completed.isFile && completed.length() > 0L) {
                val length = completed.length()
                synchronized(state.lock) {
                    state.downloadedBytes = length
                    state.totalBytes = length
                    state.complete = true
                    state.lock.notifyAll()
                }
                return
            }
            if (!dir.exists()) dir.mkdirs()
            val offset = if (part.isFile) part.length() else 0L
            synchronized(state.lock) {
                if (state.cancelled) return
                state.downloadedBytes = offset
                state.lock.notifyAll()
            }
            val request = Request.Builder()
                .url(url)
                .apply { if (offset > 0L) header("Range", "bytes=$offset-") }
                .build()
            val call = client.newCall(request)
            val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
            try {
                call.execute().use { response ->
                    if (response.code == 416 && offset > 0L) {
                        val total = parseContentRange(response.header("Content-Range"))?.total
                        if (total != null && total > 0L && offset >= total) {
                            finishDownload(trackId, state, part, completed, total)
                            return
                        }
                        throw IOException("HTTP 416 for track $trackId at offset $offset")
                    }
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code} for track $trackId")
                    }
                    val body = response.body ?: throw IOException("Empty body for track $trackId")
                    var writeFrom = 0L
                    var expectedTotal = C.LENGTH_UNSET.toLong()
                    if (response.code == 206) {
                        val range = parseContentRange(response.header("Content-Range"))
                            ?: throw IOException("Missing Content-Range for track $trackId")
                        if (range.start < 0L) {
                            throw IOException("Invalid Content-Range for track $trackId")
                        }
                        expectedTotal = range.total ?: C.LENGTH_UNSET.toLong()
                        writeFrom = when (range.start) {
                            offset -> offset
                            0L -> 0L
                            else -> throw IOException(
                                "Unexpected Content-Range start ${range.start} for track $trackId",
                            )
                        }
                    } else {
                        if (offset > 0L) {
                            AppLog.info(
                                "Room",
                                "Server ignored Range for track $trackId; restarting from byte 0",
                            )
                        }
                        expectedTotal = body.contentLength().let {
                            if (it >= 0L) it else C.LENGTH_UNSET.toLong()
                        }
                    }
                    synchronized(state.lock) {
                        if (state.cancelled) throw CancellationException("Download cancelled")
                        state.downloadedBytes = writeFrom
                        state.totalBytes = expectedTotal
                        state.headersReceived = true
                        state.lock.notifyAll()
                    }
                    var written = writeFrom
                    FileOutputStream(part, writeFrom > 0L).use { out ->
                        val input = body.byteStream()
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            written += read
                            synchronized(state.lock) {
                                if (state.cancelled) throw CancellationException("Download cancelled")
                                state.downloadedBytes = written
                                state.lock.notifyAll()
                            }
                        }
                        out.flush()
                    }
                    currentCoroutineContext().ensureActive()
                    if (expectedTotal > 0L && written < expectedTotal) {
                        throw IOException(
                            "Incomplete download for track $trackId: $written/$expectedTotal",
                        )
                    }
                    finishDownload(trackId, state, part, completed, written)
                }
            } finally {
                cancelHandle?.dispose()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (currentCoroutineContext().isActive) {
                val failure = e as? IOException
                    ?: IOException("Download failed for track $trackId", e)
                AppLog.warn("Room", "Failed to download room track $trackId", failure)
                synchronized(state.lock) {
                    state.failure = failure
                    state.lock.notifyAll()
                }
            } else {
                throw CancellationException("Download cancelled")
            }
        }
    }

    private fun finishDownload(
        trackId: Long,
        state: TrackState,
        part: File,
        completed: File,
        length: Long,
    ) {
        synchronized(state.lock) {
            if (state.cancelled) throw CancellationException("Download cancelled")
            if (!part.renameTo(completed)) {
                if (!(completed.isFile && completed.length() == length)) {
                    throw IOException("Failed to finalize downloaded room track $trackId")
                }
            }
            state.totalBytes = length
            state.downloadedBytes = length
            state.complete = true
            state.lock.notifyAll()
        }
        touch(completed)
        synchronized(lock) { evictCompletedLocked() }
        AppLog.info("Room", "Cached room track $trackId ($length bytes)")
    }

    private suspend fun prefetchTrack(
        trackId: Long,
        url: String,
        requestedTarget: Long,
        previousJob: Job?,
    ) {
        previousJob?.cancel()
        previousJob?.join()
        currentCoroutineContext().ensureActive()
        val completed = completedFile(trackId)
        if (completed.isFile && completed.length() > 0L) {
            touch(completed)
            return
        }
        val part = partialFile(trackId)
        val existing = if (part.isFile) part.length() else 0L
        val target = maxOf(requestedTarget, prefetchTargetBytes)
        if (existing >= target) return
        if (!dir.exists()) dir.mkdirs()
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=$existing-${target - 1}")
            .build()
        val call = client.newCall(request)
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }
        try {
            call.execute().use { response ->
                if (response.code == 416) return
                if (!response.isSuccessful) {
                    throw IOException("Prefetch HTTP ${response.code} for track $trackId")
                }
                val body = response.body ?: return
                var writeFrom: Long
                var truncate = false
                var expectedTotal = C.LENGTH_UNSET.toLong()
                if (response.code == 206) {
                    val range = parseContentRange(response.header("Content-Range"))
                    if (range != null && range.start == existing) {
                        writeFrom = existing
                        expectedTotal = range.total ?: C.LENGTH_UNSET.toLong()
                    } else {
                        writeFrom = 0L
                        truncate = true
                    }
                } else {
                    // Server ignored Range: keep at most the target prefix from byte 0.
                    writeFrom = 0L
                    truncate = true
                    expectedTotal = body.contentLength().let {
                        if (it >= 0L) it else C.LENGTH_UNSET.toLong()
                    }
                }
                var written = writeFrom
                var sawEof = false
                FileOutputStream(part, !truncate).use { out ->
                    val input = body.byteStream()
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val remaining = target - written
                        if (remaining <= 0L) break
                        val chunk = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (chunk == -1) {
                            sawEof = true
                            break
                        }
                        out.write(buffer, 0, chunk)
                        written += chunk
                    }
                    out.flush()
                }
                val complete = (expectedTotal > 0L && written >= expectedTotal) ||
                    (expectedTotal <= 0L && sawEof && writeFrom == 0L)
                if (complete) {
                    currentCoroutineContext().ensureActive()
                    if (part.renameTo(completed)) {
                        touch(completed)
                        synchronized(lock) { evictCompletedLocked() }
                        AppLog.info("Room", "Prefetched full room track $trackId ($written bytes)")
                    } else {
                        AppLog.warn("Room", "Failed to finalize prefetched room track $trackId")
                    }
                } else {
                    part.setLastModified(clock())
                }
                if (!complete) runCatching { call.cancel() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (currentCoroutineContext().isActive) {
                AppLog.warn("Room", "Prefetch failed for track $trackId", e)
            } else {
                throw CancellationException("Prefetch cancelled")
            }
        } finally {
            cancelHandle?.dispose()
        }
    }

    private companion object {
        const val DEFAULT_MAX_BYTES = 200L * 1024L * 1024L
        const val DEFAULT_PREFETCH_BYTES = 500L * 1024L
        const val MAX_PREFETCH_BYTES = 4L * 1024L * 1024L
        const val STALE_PART_AGE_MS = 24L * 60L * 60L * 1000L
        const val DOWNLOAD_BUFFER_BYTES = 64 * 1024
    }
}
