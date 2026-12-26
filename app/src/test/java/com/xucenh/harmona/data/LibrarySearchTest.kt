package com.xucenh.harmona.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchTest {
    private val albums = listOf(
        AlbumCollection(
            id = 1L,
            name = "Ghost Reveries",
            artists = listOf("Opeth"),
            songs = emptyList(),
        ),
        AlbumCollection(
            id = 2L,
            name = "Core",
            artists = listOf("Stone Temple Pilots"),
            songs = emptyList(),
        ),
    )
    private val artists = listOf(
        ArtistCollection(name = "Opeth", songs = emptyList(), albumCount = 1),
        ArtistCollection(name = "Stone Temple Pilots", songs = emptyList(), albumCount = 1),
    )
    private val genres = listOf(
        GenreCollection(name = "Progressive Metal", songs = emptyList()),
        GenreCollection(name = "Grunge", songs = emptyList()),
    )
    private val playlists = listOf(
        Playlist(id = 7L, name = "Road Trip", dateAddedSeconds = 0L),
        Playlist(id = 8L, name = "Chill", dateAddedSeconds = 0L),
    )

    @Test
    fun albumSearchMatchesNameAndArtistCaseInsensitively() {
        assertEquals(listOf("Ghost Reveries"), albums.searchAlbums("ghost").map { it.name })
        assertEquals(listOf("Core"), albums.searchAlbums("STONE TEMPLE").map { it.name })
    }

    @Test
    fun artistSearchMatchesNameCaseInsensitively() {
        assertEquals(listOf("Opeth"), artists.searchArtists("opeth").map { it.name })
    }

    @Test
    fun genreSearchMatchesNameCaseInsensitively() {
        assertEquals(listOf("Grunge"), genres.searchGenres("grunge").map { it.name })
    }

    @Test
    fun playlistSearchMatchesNameCaseInsensitively() {
        assertEquals(listOf(7L), playlists.searchPlaylists("road").map { it.id })
    }

    @Test
    fun blankQueriesMatchNothing() {
        assertTrue(albums.searchAlbums("  ").isEmpty())
        assertTrue(artists.searchArtists("").isEmpty())
        assertTrue(genres.searchGenres("  ").isEmpty())
        assertTrue(playlists.searchPlaylists("").isEmpty())
        assertEquals(0, searchLibrary(emptyList(), playlists, "  ").totalCount)
    }
}
