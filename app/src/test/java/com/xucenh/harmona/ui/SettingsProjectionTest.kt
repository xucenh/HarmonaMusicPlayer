package com.xucenh.harmona.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsProjectionTest {
    @Test
    fun readyStateCarriesHiddenFlagThroughRefreshingAndDefaultsFalse() {
        assertFalse(LibraryUiState.Ready(emptyList()).hasHiddenSongs)
        val refreshed = LibraryUiState.Ready(emptyList(), hasHiddenSongs = true).beginRefresh()
        assertTrue(refreshed is LibraryUiState.Ready)
        assertTrue((refreshed as LibraryUiState.Ready).hasHiddenSongs)
        assertTrue(refreshed.isRefreshing)
    }

    @Test
    fun uiStateStartsWithNoFolders() {
        assertTrue(HarmonaUiState().folders.isEmpty())
    }
}
