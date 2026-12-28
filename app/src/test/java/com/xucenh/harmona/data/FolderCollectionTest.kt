package com.xucenh.harmona.data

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
}
