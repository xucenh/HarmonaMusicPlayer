package com.xucenh.harmona.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongSearchTest {
    private val title = "Soldier of Fortune"
    private val artist = "Opeth"
    private val album = "Ghost Reveries"

    @Test
    fun blankQueryMatchesNothing() {
        assertFalse(songMatchesQuery(title = title, artist = artist, album = album, query = ""))
        assertFalse(songMatchesQuery(title = title, artist = artist, album = album, query = "   "))
    }

    @Test
    fun matchesTitleCaseInsensitively() {
        assertTrue(songMatchesQuery(title = title, artist = artist, album = album, query = "SOLDIER"))
    }

    @Test
    fun matchesArtistCaseInsensitively() {
        assertTrue(songMatchesQuery(title = title, artist = artist, album = album, query = "opeth"))
    }

    @Test
    fun matchesAlbumCaseInsensitively() {
        assertTrue(songMatchesQuery(title = title, artist = artist, album = album, query = "ghost rev"))
    }

    @Test
    fun matchesSubstringAnywhere() {
        assertTrue(songMatchesQuery(title = title, artist = artist, album = album, query = "fortune"))
    }

    @Test
    fun trimsQueryWhitespace() {
        assertTrue(songMatchesQuery(title = title, artist = artist, album = album, query = "  Opeth  "))
    }

    @Test
    fun doesNotMatchMissingText() {
        assertFalse(songMatchesQuery(title = title, artist = artist, album = album, query = "zzzz"))
    }
}
