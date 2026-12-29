package com.xucenh.harmona.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun defaultsPreserveCurrentBehavior() {
        val settings = AppSettings()
        assertEquals(ThemeMode.System, settings.themeMode)
        assertTrue(settings.dynamicColor)
        assertTrue(settings.albumArtColors)
        assertFalse(settings.skipSilence)
        assertTrue(settings.pauseWhenHeadphonesDisconnect)
        assertFalse(settings.hideShortClips)
        assertTrue(settings.excludedFolders.isEmpty())
        assertTrue(settings.promptLogShare)
    }

    @Test
    fun themeModeStorageRoundTripsAndFallsBackToSystem() {
        assertEquals(ThemeMode.System, ThemeMode.fromStorage("system"))
        assertEquals(ThemeMode.Light, ThemeMode.fromStorage("light"))
        assertEquals(ThemeMode.Dark, ThemeMode.fromStorage("dark"))
        assertEquals(ThemeMode.System, ThemeMode.fromStorage("bogus"))
        assertEquals(ThemeMode.System, ThemeMode.fromStorage(null))
    }

    @Test
    fun themeModeDarkResolvesWithSystemDefault() {
        assertTrue(ThemeMode.System.isDark(systemDark = true))
        assertFalse(ThemeMode.System.isDark(systemDark = false))
        assertFalse(ThemeMode.Light.isDark(systemDark = true))
        assertTrue(ThemeMode.Dark.isDark(systemDark = false))
    }
}
