package com.xucenh.harmona.data

enum class ThemeMode(val storageValue: String) {
    System("system"),
    Light("light"),
    Dark("dark");

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: System
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val albumArtColors: Boolean = true,
    val skipSilence: Boolean = false,
    val pauseWhenHeadphonesDisconnect: Boolean = true,
    val hideShortClips: Boolean = false,
    val excludedFolders: Set<String> = emptySet(),
    val promptLogShare: Boolean = true,
)
