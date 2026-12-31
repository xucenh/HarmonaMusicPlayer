package com.xucenh.harmona.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile

/**
 * Media3 [DataSource] that reads a local `.part` file while [RoomTrackCache] keeps appending bytes
 * to it. Reads block on the track's monitor until the downloader reaches the requested byte,
 * fails, or completes; EOF is only reported once the download is complete.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class GrowingFileDataSource(
    private val handle: TrackHandle,
    private val onPrefetchUnderrun: (() -> Unit)? = null,
) : BaseDataSource(/* isNetwork= */ false) {
    private var randomAccess: RandomAccessFile? = null
    private var currentUri: Uri? = null
    private var readPosition: Long = 0L
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    @Volatile
    private var closed = false
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        if (opened) close()
        closed = false
        val state = handle.state
        val targetPosition = dataSpec.position
        var file: File? = null
        synchronized(state.lock) {
            while (true) {
                if (state.cancelled) throw IOException("Room track download cancelled")
                if (Thread.currentThread().isInterrupted) {
                    throw InterruptedIOException("Interrupted waiting for room track")
                }
                if (state.complete) {
                    val done = if (handle.completedFile.isFile) {
                        handle.completedFile
                    } else {
                        handle.partialFile
                    }
                    if (done.isFile) {
                        file = done
                        break
                    }
                }
                val failure = state.failure
                val part = handle.partialFile
                if (part.isFile && state.headersReceived) {
                    if (failure != null && targetPosition >= state.downloadedBytes) throw failure
                    file = part
                    break
                }
                if (failure != null) throw failure
                state.waitingReaders += 1
                try {
                    state.lock.wait(POLL_MS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("Interrupted waiting for room track")
                } finally {
                    state.waitingReaders -= 1
                }
            }
        }
        val raf = RandomAccessFile(file ?: throw IOException("Room track file unavailable"), "r")
        raf.seek(targetPosition)
        randomAccess = raf
        readPosition = targetPosition
        bytesRemaining = dataSpec.length
        currentUri = dataSpec.uri
        opened = true
        transferStarted(dataSpec)
        // Reporting the known total size lets the extractor build a seekable seek map even while
        // the download is still growing the file.
        return when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            state.complete -> (state.downloadedBytes - targetPosition).coerceAtLeast(0L)
            state.totalBytes > 0L -> (state.totalBytes - targetPosition).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (closed) return C.RESULT_END_OF_INPUT
        val raf = randomAccess ?: return C.RESULT_END_OF_INPUT
        val remaining = bytesRemaining
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val requested = if (remaining > 0L) {
            minOf(length.toLong(), remaining).toInt()
        } else {
            length
        }
        val state = handle.state
        var available = 0L
        while (true) {
            var notifyUnderrun = false
            synchronized(state.lock) {
                while (true) {
                    if (closed) return C.RESULT_END_OF_INPUT
                    if (state.cancelled) throw IOException("Room track download cancelled")
                    if (Thread.currentThread().isInterrupted) {
                        throw InterruptedIOException("Interrupted waiting for room track")
                    }
                    if (state.complete) {
                        val total = state.downloadedBytes
                        if (readPosition >= total) return C.RESULT_END_OF_INPUT
                        available = total - readPosition
                        break
                    }
                    if (readPosition < state.downloadedBytes) {
                        available = state.downloadedBytes - readPosition
                        break
                    }
                    val failure = state.failure
                    if (failure != null) throw failure
                    if (state.prefetchedPrefix && !state.underrunReported) {
                        state.underrunReported = true
                        notifyUnderrun = true
                        break
                    }
                    state.waitingReaders += 1
                    try {
                        state.lock.wait(POLL_MS)
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw InterruptedIOException("Interrupted waiting for room track")
                    } finally {
                        state.waitingReaders -= 1
                    }
                }
            }
            if (!notifyUnderrun) break
            onPrefetchUnderrun?.invoke()
        }
        val toRead = minOf(requested.toLong(), available).toInt()
        raf.seek(readPosition)
        val bytesRead = raf.read(buffer, offset, toRead)
        if (bytesRead < 0) return C.RESULT_END_OF_INPUT
        readPosition += bytesRead
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= bytesRead
        bytesTransferred(bytesRead)
        return bytesRead
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        closed = true
        runCatching { randomAccess?.close() }
        randomAccess = null
        synchronized(handle.state.lock) { handle.state.lock.notifyAll() }
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    internal class Factory(
        private val handle: TrackHandle,
        private val onPrefetchUnderrun: (() -> Unit)? = null,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            GrowingFileDataSource(handle, onPrefetchUnderrun)
    }

    private companion object {
        const val POLL_MS = 100L
    }
}
