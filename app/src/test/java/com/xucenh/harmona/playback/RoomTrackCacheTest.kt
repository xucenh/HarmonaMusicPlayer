package com.xucenh.harmona.playback

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class RoomTrackCacheTest {
    private lateinit var server: MockWebServer
    private lateinit var dir: File
    private lateinit var scope: CoroutineScope

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        dir = Files.createTempDirectory("room-track-cache").toFile()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.shutdown()
        dir.deleteRecursively()
    }

    private fun newCache(
        maxBytes: Long = 200L * 1024L * 1024L,
        initialPrefetchBytes: Long = 500L * 1024L,
        maxPrefetchBytes: Long = 4L * 1024L * 1024L,
    ) = RoomTrackCache(
        dir = dir,
        client = OkHttpClient(),
        scope = scope,
        maxBytes = maxBytes,
        initialPrefetchBytes = initialPrefetchBytes,
        maxPrefetchBytes = maxPrefetchBytes,
    )

    private fun url(trackId: Long): String = server.url("/audio/$trackId").toString()

    private fun await(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        while (!condition()) {
            if (System.nanoTime() > deadline) fail("Timed out waiting for condition")
            Thread.sleep(10)
        }
    }

    private fun payload(size: Int): ByteArray = ByteArray(size) { (it % 251).toByte() }

    @Test
    fun downloadsFullTrackAndCachesCompletedFile() {
        val bytes = payload(4096)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))
        val cache = newCache()

        cache.preparePlayback(7L, url(7L))

        await { cache.completedFile(7L).isFile && cache.completedFile(7L).length() == bytes.size.toLong() }
        assertFalse(cache.partialFile(7L).exists())
        assertArrayEquals(bytes, cache.completedFile(7L).readBytes())
        val request = server.takeRequest(1, TimeUnit.SECONDS)
        assertNotNull(request)
        assertEquals("/audio/7", request!!.path)
        assertNull(request.getHeader("Range"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun prepareUsesCompletedCacheWithoutNetwork() {
        val bytes = payload(128)
        dir.mkdirs()
        File(dir, "5.mp3").writeBytes(bytes)
        val cache = newCache()

        val handle = cache.preparePlayback(5L, url(5L))

        assertTrue(handle.completed)
        assertEquals(0, server.requestCount)
        assertArrayEquals(bytes, cache.completedFile(5L).readBytes())
    }

    @Test
    fun resumesDownloadFromPartialWithRangeHeader() {
        val bytes = payload(100)
        dir.mkdirs()
        File(dir, "9.part").writeBytes(bytes.copyOfRange(0, 30))
        val cache = newCache()
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 30-99/100")
                .setBody(Buffer().write(bytes.copyOfRange(30, 100))),
        )

        cache.preparePlayback(9L, url(9L))

        await { cache.completedFile(9L).isFile && cache.completedFile(9L).length() == 100L }
        assertFalse(cache.partialFile(9L).exists())
        assertArrayEquals(bytes, cache.completedFile(9L).readBytes())
        val request = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("bytes=30-", request.getHeader("Range"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun finishDownloadWhenPartialIsAlreadyCompleteOn416() {
        val bytes = payload(64)
        dir.mkdirs()
        File(dir, "12.part").writeBytes(bytes)
        val cache = newCache()
        server.enqueue(
            MockResponse()
                .setResponseCode(416)
                .setHeader("Content-Range", "bytes */64"),
        )

        cache.preparePlayback(12L, url(12L))

        await { cache.completedFile(12L).isFile && cache.completedFile(12L).length() == 64L }
        assertArrayEquals(bytes, cache.completedFile(12L).readBytes())
        assertFalse(cache.partialFile(12L).exists())
    }

    @Test
    fun prefetchStoresPrefixThenPlaybackResumesFromThatOffset() {
        val bytes = payload(100)
        val cache = newCache(initialPrefetchBytes = 10L, maxPrefetchBytes = 40L)
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-9/100")
                .setBody(Buffer().write(bytes.copyOfRange(0, 10))),
        )

        cache.prefetch(3L, url(3L))

        await { cache.partialFile(3L).isFile && cache.partialFile(3L).length() == 10L }
        assertFalse(cache.completedFile(3L).exists())
        val prefetchRequest = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("bytes=0-9", prefetchRequest.getHeader("Range"))

        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 10-99/100")
                .setBody(Buffer().write(bytes.copyOfRange(10, 100))),
        )
        cache.preparePlayback(3L, url(3L))

        await { cache.completedFile(3L).isFile && cache.completedFile(3L).length() == 100L }
        assertArrayEquals(bytes, cache.completedFile(3L).readBytes())
        val downloadRequest = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("bytes=10-", downloadRequest.getHeader("Range"))
    }

    @Test
    fun prefetchCompletesSmallFileWhenServerIgnoresRange() {
        val bytes = payload(6)
        val cache = newCache(initialPrefetchBytes = 10L, maxPrefetchBytes = 40L)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))

        cache.prefetch(4L, url(4L))

        await { cache.completedFile(4L).isFile && cache.completedFile(4L).length() == 6L }
        assertFalse(cache.partialFile(4L).exists())
        assertArrayEquals(bytes, cache.completedFile(4L).readBytes())
        assertEquals("bytes=0-9", server.takeRequest(1, TimeUnit.SECONDS)!!.getHeader("Range"))
    }

    @Test
    fun prefetchStopsAtTargetWhenServerIgnoresRangeForLargerFile() {
        val bytes = payload(100)
        val cache = newCache(initialPrefetchBytes = 10L, maxPrefetchBytes = 40L)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))

        cache.prefetch(6L, url(6L))

        await { cache.partialFile(6L).isFile && cache.partialFile(6L).length() == 10L }
        assertFalse(cache.completedFile(6L).exists())
        assertArrayEquals(bytes.copyOfRange(0, 10), cache.partialFile(6L).readBytes())
    }

    @Test
    fun prefetchSkipsCompletedTrackWithoutNetwork() {
        val bytes = payload(20)
        dir.mkdirs()
        File(dir, "8.mp3").writeBytes(bytes)
        val cache = newCache(initialPrefetchBytes = 10L, maxPrefetchBytes = 40L)

        cache.prefetch(8L, url(8L))
        Thread.sleep(50)

        assertEquals(0, server.requestCount)
        assertFalse(cache.partialFile(8L).exists())
    }

    @Test
    fun adaptivePrefetchTargetDoublesAndCaps() {
        val cache = newCache(initialPrefetchBytes = 10L, maxPrefetchBytes = 35L)
        assertEquals(10L, cache.prefetchTargetBytes)

        cache.onPrefetchUnderrun(1L)
        assertEquals(20L, cache.prefetchTargetBytes)
        cache.onPrefetchUnderrun(1L)
        assertEquals(35L, cache.prefetchTargetBytes)
        cache.onPrefetchUnderrun(1L)
        assertEquals(35L, cache.prefetchTargetBytes)
    }

    @Test
    fun lruEvictsOldestCompletedButKeepsProtectedAndPartials() {
        dir.mkdirs()
        val cache = newCache(maxBytes = 250L)
        for (id in 1L..4L) {
            val file = File(dir, "$id.mp3")
            file.writeBytes(ByteArray(100))
            file.setLastModified(id * 1_000L)
        }
        val part = File(dir, "5.part").apply {
            writeBytes(ByteArray(100))
            setLastModified(1L)
        }

        cache.evictCompleted(protectedTrackIds = setOf(4L))

        assertFalse(File(dir, "1.mp3").exists())
        assertFalse(File(dir, "2.mp3").exists())
        assertTrue(File(dir, "3.mp3").exists())
        assertTrue(File(dir, "4.mp3").exists())
        assertTrue(part.exists())

        val newest = File(dir, "6.mp3").apply {
            writeBytes(ByteArray(100))
            setLastModified(10_000L)
        }
        cache.evictCompleted(protectedTrackIds = setOf(6L))
        assertFalse(cache.completedFile(3L).exists())
        assertTrue(cache.completedFile(4L).exists())
        assertTrue(newest.exists())
    }

    @Test
    fun activeTrackIsNeverEvicted() {
        dir.mkdirs()
        val cache = newCache(maxBytes = 150L)
        for (id in 1L..3L) {
            val file = File(dir, "$id.mp3")
            file.writeBytes(ByteArray(100))
            file.setLastModified(id * 1_000L)
        }
        cache.preparePlayback(1L, url(1L))

        cache.evictCompleted()

        assertTrue(File(dir, "1.mp3").exists())
        assertFalse(File(dir, "2.mp3").exists())
        assertFalse(File(dir, "3.mp3").exists())
    }

    @Test
    fun cleanStalePartialsRemovesOldOrphanedFilesOnly() {
        dir.mkdirs()
        val now = System.currentTimeMillis()
        val old = File(dir, "1.part").apply {
            writeBytes(ByteArray(10))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        val fresh = File(dir, "2.part").apply {
            writeBytes(ByteArray(10))
            setLastModified(now)
        }
        val hasCompleted = File(dir, "3.part").apply {
            writeBytes(ByteArray(10))
            setLastModified(now)
        }
        File(dir, "3.mp3").writeBytes(ByteArray(10))
        val junk = File(dir, "junk.part").apply {
            writeBytes(ByteArray(10))
            setLastModified(now)
        }

        newCache()

        assertFalse(old.exists())
        assertTrue(fresh.exists())
        assertFalse(hasCompleted.exists())
        assertFalse(junk.exists())
    }

    @Test
    fun cancelAllRemovesPartialDownloads() {
        val bytes = payload(200_000)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(bytes))
                .throttleBody(1_000, 50, TimeUnit.MILLISECONDS),
        )
        val cache = newCache()
        cache.preparePlayback(11L, url(11L))
        await { cache.partialFile(11L).isFile && cache.partialFile(11L).length() > 0L }

        cache.cancelAll(deletePartials = true)

        await { !cache.partialFile(11L).exists() }
        assertFalse(cache.completedFile(11L).exists())
    }

    @Test
    fun parseContentRangeHandlesRangesAndUnsatisfied() {
        assertEquals(ContentRangeInfo(0L, 9L, 100L), parseContentRange("bytes 0-9/100"))
        assertEquals(ContentRangeInfo(30L, 99L, 100L), parseContentRange("bytes 30-99/100"))
        assertEquals(ContentRangeInfo(0L, 9L, null), parseContentRange("bytes 0-9/*"))
        assertEquals(ContentRangeInfo(-1L, -1L, 64L), parseContentRange("bytes */64"))
        assertNull(parseContentRange(null))
        assertNull(parseContentRange("items 0-9/10"))
    }
}
