package com.xucenh.harmona.ui

import com.xucenh.harmona.data.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRefreshStateTest {
    @Test
    fun readyDefaultsToNotRefreshing() {
        assertFalse(LibraryUiState.Ready(emptyList<Song>()).isRefreshing)
    }

    @Test
    fun beginRefreshFromReadyKeepsSongsAndMarksRefreshing() {
        val songs = emptyList<Song>()
        val started = LibraryUiState.Ready(songs).beginRefresh()

        assertTrue(started is LibraryUiState.Ready)
        assertSame(songs, (started as LibraryUiState.Ready).songs)
        assertTrue(started.isRefreshing)
    }

    @Test
    fun beginRefreshFromNonReadyShowsFullScreenLoading() {
        assertEquals(LibraryUiState.Loading, LibraryUiState.Loading.beginRefresh())
        assertEquals(LibraryUiState.Loading, LibraryUiState.Error.beginRefresh())
        assertEquals(
            LibraryUiState.Loading,
            LibraryUiState.PermissionRequired.beginRefresh(),
        )
    }
}
