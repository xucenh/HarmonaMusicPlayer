package com.xucenh.harmona.ui.library

import com.xucenh.harmona.data.AlbumCollection
import com.xucenh.harmona.data.ArtistCollection
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.GenreCollection
import com.xucenh.harmona.data.LibrarySearchResults
import com.xucenh.harmona.data.Playlist
import com.xucenh.harmona.data.PlaylistSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            selectionDeleteAvailability(SelectionKind.Mixed, itemCount = 1, editablePlaylistCount = 0),
        )
    }

    @Test
    fun searchAllDeletePolicyAllowsOnlyAllSongsOrOneDeletableItem() {
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Songs, SelectionKind.Songs),
                singlePlaylistEditable = false,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Albums),
                singlePlaylistEditable = false,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Artists),
                singlePlaylistEditable = false,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Enabled,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Playlists),
                singlePlaylistEditable = true,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Disabled,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Playlists),
                singlePlaylistEditable = false,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Genres),
                singlePlaylistEditable = true,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Albums, SelectionKind.Albums),
                singlePlaylistEditable = true,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Playlists, SelectionKind.Playlists),
                singlePlaylistEditable = true,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Songs, SelectionKind.Albums),
                singlePlaylistEditable = true,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            searchAllSelectionDeleteAvailability(emptyList(), singlePlaylistEditable = true),
        )
    }

    @Test
    fun searchAllMenuDataAllowsMixedActionsButRestrictsDelete() {
        val album = AlbumCollection(1L, "One", listOf("Artist"), emptyList())
        val artist = ArtistCollection("Artist", emptyList(), 1)
        val genre = GenreCollection("Metal", emptyList())
        val results = LibrarySearchResults(
            albums = listOf(album),
            artists = listOf(artist),
            genres = listOf(genre),
        )
        val mixed = buildSearchSelectionMenuData(
            view = SearchView.All,
            keys = listOf(
                albumSelectionKey(album),
                artistSelectionKey(artist),
                genreSelectionKey(genre),
            ),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Mixed, mixed.kind)
        assertEquals(3, mixed.itemCount)
        assertNull(mixed.delete)
        assertFalse(mixed.deleteEnabled)

        val singleAlbum = buildSearchSelectionMenuData(
            view = SearchView.All,
            keys = listOf(albumSelectionKey(album)),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Albums, singleAlbum.kind)
        assertTrue(singleAlbum.delete is SelectionDelete.Songs)
        assertTrue(singleAlbum.deleteEnabled)

        val singleGenre = buildSearchSelectionMenuData(
            view = SearchView.All,
            keys = listOf(genreSelectionKey(genre)),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Genres, singleGenre.kind)
        assertNull(singleGenre.delete)
        assertFalse(singleGenre.deleteEnabled)
    }

    @Test
    fun searchAllDeleteRequiresSinglePlaylistButPlaylistTabKeepsLibraryRule() {
        val localOne = PlaylistSearchResult(Playlist(1L, "Local one", 0L), emptyList())
        val localTwo = PlaylistSearchResult(Playlist(2L, "Local two", 0L), emptyList())
        val device = PlaylistSearchResult(
            Playlist(3L, "Device", 0L, isDevice = true),
            emptyList(),
        )
        val results = LibrarySearchResults(playlists = listOf(localOne, localTwo, device))

        val singleLocal = buildSearchSelectionMenuData(
            view = SearchView.All,
            keys = listOf(playlistSelectionKey(localOne.playlist)),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Playlists, singleLocal.kind)
        assertEquals(
            listOf(localOne.playlist),
            (singleLocal.delete as SelectionDelete.Playlists).playlists,
        )
        assertTrue(singleLocal.deleteEnabled)

        val singleDevice = buildSearchSelectionMenuData(
            view = SearchView.All,
            keys = listOf(playlistSelectionKey(device.playlist)),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Playlists, singleDevice.kind)
        assertTrue(singleDevice.delete is SelectionDelete.Playlists)
        assertTrue((singleDevice.delete as SelectionDelete.Playlists).playlists.isEmpty())
        assertFalse(singleDevice.deleteEnabled)

        val twoLocalsInAll = buildSearchSelectionMenuData(
            view = SearchView.All,
            keys = listOf(
                playlistSelectionKey(localOne.playlist),
                playlistSelectionKey(localTwo.playlist),
            ),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Playlists, twoLocalsInAll.kind)
        assertNull(twoLocalsInAll.delete)
        assertFalse(twoLocalsInAll.deleteEnabled)

        val twoLocalsInPlaylists = buildSearchSelectionMenuData(
            view = SearchView.Playlists,
            keys = listOf(
                playlistSelectionKey(localOne.playlist),
                playlistSelectionKey(localTwo.playlist),
            ),
            results = results,
            allSongs = emptyList(),
        )
        assertEquals(
            listOf(localOne.playlist, localTwo.playlist),
            (twoLocalsInPlaylists.delete as SelectionDelete.Playlists).playlists,
        )
        assertTrue(twoLocalsInPlaylists.deleteEnabled)
    }

    @Test
    fun folderKeysSeparateUnknownRootAndPathPrefixes() {
        assertEquals("folder:unknown", folderSelectionKey(FolderCollection(null, emptyList())))
        assertEquals("folder:root", folderSelectionKey(FolderCollection("", emptyList())))
        assertEquals(
            "folder:path:Music/Rock",
            folderSelectionKey(FolderCollection("Music/Rock", emptyList())),
        )
        assertNotEquals(
            folderSelectionKey(FolderCollection("", emptyList())),
            folderSelectionKey(FolderCollection("root", emptyList())),
        )
    }

    @Test
    fun folderSelectionMenuResolvesFoldersWithoutDelete() {
        val data = buildFolderSelectionMenuData(listOf(FolderCollection("Music", emptyList())))
        assertEquals(SelectionKind.Folders, data.kind)
        assertEquals(1, data.itemCount)
        assertNull(data.delete)
        assertFalse(data.deleteEnabled)
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            selectionDeleteAvailability(
                SelectionKind.Folders,
                itemCount = 1,
                editablePlaylistCount = 0,
            ),
        )
        assertEquals(
            SelectionDeleteAvailability.Hidden,
            searchAllSelectionDeleteAvailability(
                listOf(SelectionKind.Folders),
                singlePlaylistEditable = false,
            ),
        )
    }

    @Test
    fun foldersTabIsLast() {
        assertEquals(LibraryView.Folders, LibraryView.entries.last())
    }

    @Test
    fun buildSelectionMenuDataForFoldersUsesFolderSelection() {
        val folder = FolderCollection("Music", emptyList())
        val data = buildSelectionMenuData(
            view = LibraryView.Folders,
            keys = listOf(folderSelectionKey(folder)),
            tracks = emptyList(),
            favorites = emptyList(),
            albums = emptyList(),
            artists = emptyList(),
            genres = emptyList(),
            folders = listOf(folder),
            playlists = emptyList(),
            allSongs = emptyList(),
        )
        assertEquals(SelectionKind.Folders, data.kind)
        assertEquals(1, data.itemCount)
        assertNull(data.delete)
    }
}
