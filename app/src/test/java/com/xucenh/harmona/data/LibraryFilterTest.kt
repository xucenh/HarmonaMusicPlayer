package com.xucenh.harmona.data

import android.net.TestUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterTest {
    private fun song(id: Long, durationMs: Long, folderPath: String?) = Song(
        id = id,
        title = "Song $id",
        artist = "Artist",
        album = "Album",
        genre = "Genre",
        albumId = 1L,
        durationMs = durationMs,
        dateAddedSeconds = 100L,
        contentUri = TestUri,
        artworkUri = null,
        folderPath = folderPath,
    )

    @Test
    fun shortClipThresholdHidesOnlyStrictlyBetweenZeroAndThirtySeconds() {
        val settings = AppSettings(hideShortClips = true)
        assertFalse(song(1, 1_000L, "Music").isVisibleInLibrary(settings))
        assertFalse(song(2, 29_999L, "Music").isVisibleInLibrary(settings))
        assertTrue(song(3, 30_000L, "Music").isVisibleInLibrary(settings))
        assertTrue(song(4, 180_000L, "Music").isVisibleInLibrary(settings))
        assertTrue(song(5, 0L, "Music").isVisibleInLibrary(settings))
    }

    @Test
    fun shortClipsStayVisibleWhenToggleIsOff() {
        assertTrue(song(1, 5_000L, "Music").isVisibleInLibrary(AppSettings()))
    }

    @Test
    fun excludedFolderHidesOnlyMatchingNonNullPaths() {
        val settings = AppSettings(excludedFolders = setOf("Music/Junk", ""))
        assertFalse(song(1, 60_000L, "Music/Junk").isVisibleInLibrary(settings))
        assertFalse(song(2, 60_000L, "").isVisibleInLibrary(settings))
        assertTrue(song(3, 60_000L, "Music/Rock").isVisibleInLibrary(settings))
        assertTrue(song(4, 60_000L, null).isVisibleInLibrary(settings))
    }

    @Test
    fun combinedFiltersHideEachMatchAndKeepOthers() {
        val settings = AppSettings(hideShortClips = true, excludedFolders = setOf("Music/Junk"))
        assertFalse(song(1, 10_000L, "Music/Junk").isVisibleInLibrary(settings))
        assertFalse(song(2, 10_000L, "Music/Rock").isVisibleInLibrary(settings))
        assertFalse(song(3, 60_000L, "Music/Junk").isVisibleInLibrary(settings))
        assertTrue(song(4, 60_000L, "Music/Rock").isVisibleInLibrary(settings))
    }

    @Test
    fun allSongsCanBeHiddenAndNothingIsLeftVisible() {
        val songs = listOf(song(1, 10_000L, "Music/A"), song(2, 60_000L, "Music/B"))
        val settings = AppSettings(hideShortClips = true, excludedFolders = setOf("Music/B"))
        assertEquals(emptyList<Song>(), songs.filter { it.isVisibleInLibrary(settings) })
    }

    @Test
    fun excludedFolderChoicesUnionStalePathsSortsAndOmitsUnknown() {
        val folders = listOf(
            FolderCollection(
                "Music/B",
                listOf(song(1, 60_000L, "Music/B"), song(2, 60_000L, "Music/B")),
            ),
            FolderCollection("", listOf(song(3, 60_000L, ""))),
            FolderCollection(null, listOf(song(4, 60_000L, null))),
        )
        val choices = excludedFolderChoices(folders, excludedFolders = setOf("Music/Gone"))
        assertEquals(
            listOf(
                FolderChoice("", 1),
                FolderChoice("Music/B", 2),
                FolderChoice("Music/Gone", 0),
            ),
            choices,
        )
    }
}
