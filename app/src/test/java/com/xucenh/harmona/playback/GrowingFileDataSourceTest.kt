package com.xucenh.harmona.playback

import android.net.TestUri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class GrowingFileDataSourceTest {
    private lateinit var dir: File
    private lateinit var part: File
    private lateinit var completed: File
    private lateinit var state: TrackState
    private lateinit var handle: TrackHandle
    private val executor = Executors.newSingleThreadExecutor()

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("growing-source").toFile()
        part = File(dir, "1.part")
        completed = File(dir, "1.mp3")
        state = TrackState(1L, 0L)
        handle = TrackHandle(1L, state, part, completed, completed = false)
    }

    @After
    fun tearDown() {
        executor.shutdownNow()
        dir.deleteRecursively()
    }

    private fun openAt(position: Long = 0L, length: Long = C.LENGTH_UNSET.toLong()) =
        DataSpec(TestUri, position, length)

    private fun append(bytes: ByteArray) {
        RandomAccessFile(part, "rw").use { raf ->
            raf.seek(raf.length())
            raf.write(bytes)
        }
        synchronized(state.lock) {
            state.downloadedBytes = part.length()
            state.lock.notifyAll()
        }
    }

    private fun awaitWaitingReaders(expected: Int = 1) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (true) {
            val waiting = synchronized(state.lock) { state.waitingReaders }
            if (waiting >= expected) return
            if (System.nanoTime() > deadline) fail("Reader never waited for more bytes")
            Thread.sleep(5)
        }
    }

    @Test
    fun blocksUntilBytesArriveThenReadsAndEndsOnlyWhenComplete() {
        part.writeBytes("abc".toByteArray())
        state.downloadedBytes = 3L
        state.headersReceived = true
        state.prefetchedPrefix = true
        var underruns = 0
        val source = GrowingFileDataSource(handle) { underruns++ }

        val opened = source.open(openAt())
        assertEquals(C.LENGTH_UNSET.toLong(), opened)
        val first = ByteArray(16)
        val firstRead = source.read(first, 0, first.size)
        assertEquals(3, firstRead)
        assertEquals("abc", String(first, 0, firstRead))

        val next = executor.submit<Int> { source.read(ByteArray(16), 0, 16) }
        awaitWaitingReaders()
        assertFalse(next.isDone)
        assertEquals(1, underruns)

        append("def".toByteArray())
        assertEquals(3, next.get(3, TimeUnit.SECONDS))

        val third = executor.submit<Int> { source.read(ByteArray(16), 0, 16) }
        awaitWaitingReaders()
        assertFalse(third.isDone)
        assertEquals(1, underruns)

        synchronized(state.lock) {
            state.totalBytes = 6L
            state.downloadedBytes = 6L
            state.complete = true
            state.lock.notifyAll()
        }
        assertEquals(C.RESULT_END_OF_INPUT, third.get(3, TimeUnit.SECONDS))
        assertEquals(C.RESULT_END_OF_INPUT, source.read(ByteArray(4), 0, 4))
        source.close()
    }

    @Test
    fun completedFileReadsFromOffsetAndEndsAtFileLength() {
        part.delete()
        val bytes = ByteArray(10) { it.toByte() }
        completed.writeBytes(bytes)
        state.downloadedBytes = 10L
        state.complete = true
        val completedHandle = TrackHandle(1L, state, part, completed, completed = true)
        val source = GrowingFileDataSource(completedHandle)

        assertEquals(6L, source.open(openAt(position = 4L)))
        val buffer = ByteArray(16)
        val read = source.read(buffer, 0, buffer.size)
        assertEquals(6, read)
        assertEquals(4, buffer[0].toInt())
        assertEquals(9, buffer[5].toInt())
        assertEquals(C.RESULT_END_OF_INPUT, source.read(buffer, 0, buffer.size))
        source.close()

        assertEquals(2L, source.open(openAt(position = 8L)))
        val tail = ByteArray(16)
        assertEquals(2, source.read(tail, 0, tail.size))
        assertEquals(8, tail[0].toInt())
        assertEquals(C.RESULT_END_OF_INPUT, source.read(tail, 0, tail.size))
        source.close()
    }

    @Test
    fun reportsKnownTotalLengthWhileStillGrowing() {
        part.writeBytes(ByteArray(10))
        synchronized(state.lock) {
            state.downloadedBytes = 10L
            state.totalBytes = 100L
            state.headersReceived = true
            state.lock.notifyAll()
        }
        val source = GrowingFileDataSource(handle)

        assertEquals(96L, source.open(openAt(position = 4L)))
        val buffer = ByteArray(16)
        assertEquals(6, source.read(buffer, 0, buffer.size))
        source.close()
    }

    @Test
    fun respectsDataSpecLength() {
        part.writeBytes(ByteArray(10) { it.toByte() })
        state.downloadedBytes = 10L
        state.complete = true
        val source = GrowingFileDataSource(handle)

        assertEquals(4L, source.open(openAt(position = 2L, length = 4L)))
        val buffer = ByteArray(16)
        assertEquals(4, source.read(buffer, 0, buffer.size))
        assertEquals(C.RESULT_END_OF_INPUT, source.read(buffer, 0, buffer.size))
        source.close()
    }

    @Test
    fun cancelledStateFailsBlockingRead() {
        part.writeBytes(ByteArray(0))
        state.downloadedBytes = 0L
        state.headersReceived = true
        val source = GrowingFileDataSource(handle)
        source.open(openAt())
        val future = executor.submit<Int> { source.read(ByteArray(8), 0, 8) }
        awaitWaitingReaders()

        synchronized(state.lock) {
            state.cancelled = true
            state.lock.notifyAll()
        }

        try {
            future.get(3, TimeUnit.SECONDS)
            fail("Expected read to fail after cancellation")
        } catch (e: ExecutionException) {
            assertTrue(e.cause is IOException)
        }
    }

    @Test
    fun downloadFailureFailsBlockingReadWithSameError() {
        part.writeBytes(ByteArray(0))
        state.downloadedBytes = 0L
        state.headersReceived = true
        val source = GrowingFileDataSource(handle)
        source.open(openAt())
        val future = executor.submit<Int> { source.read(ByteArray(8), 0, 8) }
        awaitWaitingReaders()

        val failure = IOException("HTTP 404")
        synchronized(state.lock) {
            state.failure = failure
            state.lock.notifyAll()
        }

        try {
            future.get(3, TimeUnit.SECONDS)
            fail("Expected read to fail with download error")
        } catch (e: ExecutionException) {
            assertEquals(failure, e.cause)
        }
    }

    @Test
    fun openWaitsForPartFileToBeCreated() {
        val source = GrowingFileDataSource(handle)
        val future = executor.submit<Long> { source.open(openAt()) }
        awaitWaitingReaders()
        part.writeBytes("ab".toByteArray())
        synchronized(state.lock) {
            state.downloadedBytes = 2L
            state.totalBytes = 2L
            state.headersReceived = true
            state.lock.notifyAll()
        }
        assertEquals(2L, future.get(3, TimeUnit.SECONDS))
        val buffer = ByteArray(4)
        assertEquals(2, source.read(buffer, 0, buffer.size))
        source.close()
        assertTrue(TestUri === source.getUri())
    }
}
