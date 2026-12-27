package com.xucenh.harmona.ui.library

import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LibrarySelectionTest {
    @Test
    fun keysUseStablePrefixesAndDistinguishLocalFromDevicePlaylists() {
        assertEquals("song:7", songSelectionKey(7L))
        assertEquals(
            "album:id:5",
            albumSelectionKey(AlbumCollection(5L, "A", emptyList(), emptyList())),
        )
        assertEquals(
            "album:name:core",
            albumSelectionKey(AlbumCollection(0L, "Core", emptyList(), emptyList())),
        )
        assertEquals(
            "artist:opeth",
            artistSelectionKey(ArtistCollection("Opeth", emptyList(), 1)),
        )
        assertEquals(
            "genre:metal",
            genreSelectionKey(GenreCollection("Metal", emptyList())),
        )
        assertNotEquals(
            playlistSelectionKey(Playlist(7L, "L", 0L)),
            playlistSelectionKey(Playlist(7L, "D", 0L, isDevice = true)),
        )
    }

    @Test
    fun distinctByKeyKeepsFirstOccurrenceOrder() {
        assertEquals(
            listOf("a", "b", "c"),
            listOf("a", "b", "c", "a").distinctByKey { it },
        )
    }

    @Test
    fun playlistItemsPreserveSelectedThenSavedOrderAndSkipMissing() {
        val playlists = listOf(
            Playlist(1L, "First", 0L, songIds = listOf(11L, 12L)),
            Playlist(2L, "Second", 0L, songIds = listOf(12L, 13L, 99L)),
        )
        val itemsById = mapOf(11L to "a", 12L to "b", 13L to "c")

        assertEquals(
            listOf("a", "b", "c"),
            playlistItemsForSelection(playlists, itemsById),
        )
    }

    @Test
    fun resolveSelectedItemsPreservesKeyOrderAndDedupes() {
        val itemsByKey = mapOf(
            "song:1" to "first",
            "song:2" to "second",
            "song:3" to "third",
        )

        assertEquals(
            listOf("second", "first", "third"),
            resolveSelectedItems(
                keys = listOf("song:2", "song:1", "song:2", "missing", "song:3"),
                itemsByKey = itemsByKey,
            ) { it },
        )
    }

    @Test
    fun albumSelectionMenuDeleteOnlyForSingleAlbum() {
        val first = AlbumCollection(1L, "One", listOf("Artist"), emptyList())
        val second = AlbumCollection(2L, "Two", listOf("Artist"), emptyList())

        assertEquals(
            SelectionKind.Albums,
            buildAlbumSelectionMenuData(listOf(first)).kind,
        )
        assertEquals(
            true,
            buildAlbumSelectionMenuData(listOf(first)).delete != null,
        )
        assertEquals(
            false,
            buildAlbumSelectionMenuData(listOf(first, second)).delete != null,
        )
    }

    @Test
    fun deleteRulesMatchSelectionKind() {
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            selectionDeleteAvailability(SelectionKind.Songs, itemCount = 3, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            selectionDeleteAvailability(SelectionKind.Albums, itemCount = 1, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            selectionDeleteAvailability(SelectionKind.Albums, itemCount = 2, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            selectionDeleteAvailability(SelectionKind.Artists, itemCount = 1, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            selectionDeleteAvailability(SelectionKind.Artists, itemCount = 2, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            selectionDeleteAvailability(SelectionKind.Genres, itemCount = 1, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Disabled,
            selectionDeleteAvailability(SelectionKind.Playlists, itemCount = 1, editablePlaylistCount = 0),
        )
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            selectionDeleteAvailability(SelectionKind.Playlists, itemCount = 2, editablePlaylistCount = 1),
        )
    }
}
