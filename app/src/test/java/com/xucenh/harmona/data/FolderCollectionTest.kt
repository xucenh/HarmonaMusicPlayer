package com.xucenh.harmona.data

import android.net.TestUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderCollectionTest {
    @Test
    fun normalizeFolderPathTrimsCollapsesAndKeepsRootDistinctFromUnknown() {
        assertEquals("Music/Rock", normalizeFolderPath("/Music//Rock/"))
        assertEquals("Music/Rock", normalizeFolderPath("\\Music\\Rock\\"))
        assertEquals("", normalizeFolderPath("/"))
        assertEquals("", normalizeFolderPath(""))
        assertNull(normalizeFolderPath(null))
    }

    @Test
    fun legacyFolderPathUsesParentDirectoryRelativeToExternalStorage() {
        assertEquals(
            "Music/Rock",
            folderPathFromLegacyData("/storage/emulated/0/Music/Rock/song.mp3", "/storage/emulated/0/"),
        )
        assertEquals(
            "",
            folderPathFromLegacyData("/storage/emulated/0/song.mp3", "/storage/emulated/0"),
        )
        assertEquals(
            "mnt/media_rw/ABC/Music",
            folderPathFromLegacyData("/mnt/media_rw/ABC/Music/song.mp3", "/storage/emulated/0"),
        )
    }

    @Test
    fun legacyFolderPathRejectsMissingOrMalformedData() {
        assertNull(folderPathFromLegacyData(null, "/storage/emulated/0"))
        assertNull(folderPathFromLegacyData("song.mp3", "/storage/emulated/0"))
        assertNull(folderPathFromLegacyData("   ", "/storage/emulated/0"))
    }

    @Test
    fun folderSortKeyOrdersRootBeforeKnownPathsAndUnknownLast() {
        val root = FolderCollection("", emptyList())
        val known = FolderCollection("Music", emptyList())
        val unknown = FolderCollection(null, emptyList())
        assertTrue(root.sortKey < known.sortKey)
        assertTrue(known.sortKey < unknown.sortKey)
        assertEquals(0, root.songCount)
        assertEquals(0L, root.newestAddedSeconds)
    }

    @Test
    fun toFoldersGroupsByPathSeparatingRootAndUnknown() {
        val songs = listOf(
            song(1L, "Music/Rock", dateAddedSeconds = 100L),
            song(2L, "Music/Rock", dateAddedSeconds = 300L),
            song(3L, "Music", dateAddedSeconds = 200L),
            song(4L, "", dateAddedSeconds = 50L),
            song(5L, null, dateAddedSeconds = 10L),
            song(6L, null, dateAddedSeconds = 20L),
        )

        val folders = songs.toFolders().associateBy(FolderCollection::path)

        assertEquals(setOf("Music/Rock", "Music", "", null), folders.keys)
        assertEquals(2, folders.getValue("Music/Rock").songCount)
        assertEquals(300L, folders.getValue("Music/Rock").newestAddedSeconds)
        assertEquals(1, folders.getValue("Music").songCount)
        assertEquals(1, folders.getValue("").songCount)
        assertEquals(2, folders.getValue(null).songCount)
        assertEquals(20L, folders.getValue(null).newestAddedSeconds)
    }

    private fun song(id: Long, folderPath: String?, dateAddedSeconds: Long): Song =
        Song(
            id = id,
            title = "Song $id",
            artist = "Artist",
            album = "Album",
            genre = "Genre",
            albumId = 0L,
            durationMs = 0L,
            dateAddedSeconds = dateAddedSeconds,
            contentUri = TestUri,
            artworkUri = null,
            folderPath = folderPath,
        )
}
