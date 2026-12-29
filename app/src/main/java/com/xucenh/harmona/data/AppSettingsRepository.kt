package com.xucenh.harmona.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppSettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    // SharedPreferences keeps listeners weakly; hold a strong reference.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = read()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun set(settings: AppSettings) {
        val current = _settings.value
        if (current == settings) return
        val editor = prefs.edit()
        if (current.themeMode != settings.themeMode) {
            editor.putString(KEY_THEME_MODE, settings.themeMode.storageValue)
        }
        if (current.dynamicColor != settings.dynamicColor) {
            editor.putBoolean(KEY_DYNAMIC_COLOR, settings.dynamicColor)
        }
        if (current.albumArtColors != settings.albumArtColors) {
            editor.putBoolean(KEY_ALBUM_ART_COLORS, settings.albumArtColors)
        }
        if (current.skipSilence != settings.skipSilence) {
            editor.putBoolean(KEY_SKIP_SILENCE, settings.skipSilence)
        }
        if (current.pauseWhenHeadphonesDisconnect != settings.pauseWhenHeadphonesDisconnect) {
            editor.putBoolean(
                KEY_PAUSE_ON_HEADPHONES_DISCONNECT,
                settings.pauseWhenHeadphonesDisconnect,
            )
        }
        if (current.hideShortClips != settings.hideShortClips) {
            editor.putBoolean(KEY_HIDE_SHORT_CLIPS, settings.hideShortClips)
        }
        if (current.excludedFolders != settings.excludedFolders) {
            editor.putStringSet(KEY_EXCLUDED_FOLDERS, settings.excludedFolders.toSet())
        }
        if (current.promptLogShare != settings.promptLogShare) {
            editor.putBoolean(KEY_PROMPT_LOG_SHARE, settings.promptLogShare)
        }
        editor.apply()
        _settings.value = settings
    }

    fun reset() {
        prefs.edit().clear().apply()
        _settings.value = AppSettings()
    }

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)),
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, defaults.dynamicColor),
            albumArtColors = prefs.getBoolean(KEY_ALBUM_ART_COLORS, defaults.albumArtColors),
            skipSilence = prefs.getBoolean(KEY_SKIP_SILENCE, defaults.skipSilence),
            pauseWhenHeadphonesDisconnect = prefs.getBoolean(
                KEY_PAUSE_ON_HEADPHONES_DISCONNECT,
                defaults.pauseWhenHeadphonesDisconnect,
            ),
            hideShortClips = prefs.getBoolean(KEY_HIDE_SHORT_CLIPS, defaults.hideShortClips),
            excludedFolders = prefs.getStringSet(KEY_EXCLUDED_FOLDERS, null)
                ?.toSet()
                .orEmpty(),
            promptLogShare = prefs.getBoolean(KEY_PROMPT_LOG_SHARE, defaults.promptLogShare),
        )
    }

    companion object {
        const val PREFS_NAME = "harmona_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_ALBUM_ART_COLORS = "album_art_colors"
        private const val KEY_SKIP_SILENCE = "skip_silence"
        private const val KEY_PAUSE_ON_HEADPHONES_DISCONNECT = "pause_on_headphones_disconnect"
        private const val KEY_HIDE_SHORT_CLIPS = "hide_short_clips"
        private const val KEY_EXCLUDED_FOLDERS = "excluded_folders"
        private const val KEY_PROMPT_LOG_SHARE = "prompt_log_share"
    }
}
