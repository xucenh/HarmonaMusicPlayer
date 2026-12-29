package com.xucenh.harmona.ui.settings

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AppSettings
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.ThemeMode
import com.xucenh.harmona.ui.theme.HarmonaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun setContent(
        settings: AppSettings = AppSettings(),
        folders: List<FolderCollection> = emptyList(),
        appVersion: String = "0.2.5-beta",
        dynamicColorAvailable: Boolean = true,
        onSettingsChange: (AppSettings) -> Unit = {},
        onShareLogs: () -> Unit = {},
        onOpenSystemSettings: () -> Unit = {},
        onOpenUrl: (String) -> Unit = {},
        onExcludedFoldersClick: () -> Unit = {},
        onResetClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            HarmonaTheme {
                SettingsContent(
                    settings = settings,
                    folders = folders,
                    appVersion = appVersion,
                    dynamicColorAvailable = dynamicColorAvailable,
                    onSettingsChange = onSettingsChange,
                    onShareLogs = onShareLogs,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onOpenUrl = onOpenUrl,
                    onExcludedFoldersClick = onExcludedFoldersClick,
                    onResetClick = onResetClick,
                    headerMenu = {},
                )
            }
        }
    }

    @Test
    fun showsSectionsRowsAndExistingActionCallbacks() {
        var shareCount = 0
        var settingsCount = 0
        setContent(
            onShareLogs = { shareCount++ },
            onOpenSystemSettings = { settingsCount++ },
        )

        listOf(
            R.string.settings_title,
            R.string.settings_section_appearance,
            R.string.settings_section_playback,
            R.string.settings_section_library,
            R.string.settings_section_diagnostics,
            R.string.settings_section_system,
            R.string.settings_section_about,
            R.string.settings_section_data,
            R.string.settings_theme_title,
            R.string.settings_skip_silence_title,
            R.string.settings_pause_on_disconnect_title,
            R.string.settings_hide_short_clips_title,
            R.string.settings_excluded_folders_title,
            R.string.action_share_logs,
            R.string.settings_prompt_log_share_title,
            R.string.settings_open_system_settings,
            R.string.settings_app_version_title,
            R.string.settings_github_title,
            R.string.settings_creator_website_title,
            R.string.settings_reset_title,
        ).forEach { res ->
            composeRule.onAllNodesWithText(context.getString(res)).onFirst().assertExists()
        }
        composeRule.onNodeWithText("0.2.5-beta").assertExists()

        composeRule.onNodeWithText(context.getString(R.string.action_share_logs))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_open_system_settings))
            .performScrollTo()
            .performClick()

        composeRule.runOnIdle {
            assertEquals(1, shareCount)
            assertEquals(1, settingsCount)
        }
    }

    @Test
    fun switchRowsEmitUpdatedSettings() {
        var last: AppSettings? = null
        setContent(onSettingsChange = { last = it })

        composeRule.onNodeWithText(context.getString(R.string.settings_skip_silence_title))
            .assertIsOff()
        composeRule.onNodeWithText(context.getString(R.string.settings_pause_on_disconnect_title))
            .assertIsOn()
        composeRule.onNodeWithText(context.getString(R.string.settings_album_colors_title))
            .assertIsOn()

        composeRule.onNodeWithText(context.getString(R.string.settings_skip_silence_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertTrue(last?.skipSilence == true) }

        composeRule.onNodeWithText(context.getString(R.string.settings_hide_short_clips_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertTrue(last?.hideShortClips == true) }

        composeRule.onNodeWithText(context.getString(R.string.settings_album_colors_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertEquals(false, last?.albumArtColors) }

        composeRule.onNodeWithText(context.getString(R.string.settings_pause_on_disconnect_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertEquals(false, last?.pauseWhenHeadphonesDisconnect) }

        composeRule.onNodeWithText(context.getString(R.string.settings_prompt_log_share_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertEquals(false, last?.promptLogShare) }

        composeRule.onNodeWithText(context.getString(R.string.settings_wallpaper_colors_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertEquals(false, last?.dynamicColor) }
    }

    @Test
    fun themeSelectionEmitsChosenMode() {
        var last: AppSettings? = null
        setContent(onSettingsChange = { last = it })

        composeRule.onNode(
            hasText(context.getString(R.string.theme_option_system)) and hasClickAction(),
        ).assertIsSelected()
        composeRule.onNodeWithText(context.getString(R.string.theme_option_dark))
            .performClick()
        composeRule.runOnIdle { assertEquals(ThemeMode.Dark, last?.themeMode) }
        composeRule.onNodeWithText(context.getString(R.string.theme_option_light))
            .performClick()
        composeRule.runOnIdle { assertEquals(ThemeMode.Light, last?.themeMode) }
    }

    @Test
    fun wallpaperColorsRowHiddenWhenUnavailable() {
        setContent(dynamicColorAvailable = false)
        composeRule.onNodeWithText(context.getString(R.string.settings_wallpaper_colors_title))
            .assertDoesNotExist()
    }

    @Test
    fun excludedFoldersRowShowsCountAndInvokesCallback() {
        var clicks = 0
        setContent(
            settings = AppSettings(excludedFolders = setOf("Music/A", "Music/B")),
            onExcludedFoldersClick = { clicks++ },
        )

        val description = context.resources.getQuantityString(
            R.plurals.settings_excluded_folders_count,
            2,
            2,
        )
        composeRule.onNodeWithText(description).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.settings_excluded_folders_title))
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun excludedFoldersRowShowsNoneDescriptionByDefault() {
        setContent()
        composeRule.onNodeWithText(context.getString(R.string.settings_excluded_folders_none))
            .assertExists()
    }

    @Test
    fun aboutRowsInvokeUrlCallbackAndResetRowInvokesClick() {
        val opened = mutableListOf<String>()
        var resetClicks = 0
        setContent(
            onOpenUrl = { opened += it },
            onResetClick = { resetClicks++ },
        )

        composeRule.onNodeWithText(context.getString(R.string.settings_github_title))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_creator_website_title))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_reset_title))
            .performScrollTo()
            .performClick()

        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    context.getString(R.string.url_github),
                    context.getString(R.string.url_creator),
                ),
                opened,
            )
            assertEquals(1, resetClicks)
        }
    }

    @Test
    fun settingsScreenOpensExcludedFoldersSheetAndResetDialog() {
        var lastSettings: AppSettings? = null
        var resetCount = 0
        val folders = listOf(FolderCollection("Music/A", emptyList()))
        composeRule.setContent {
            HarmonaTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    folders = folders,
                    appVersion = "0.2.5-beta",
                    dynamicColorAvailable = true,
                    onSettingsChange = { lastSettings = it },
                    onShareLogs = {},
                    onOpenSystemSettings = {},
                    onOpenUrl = {},
                    onResetSettings = { resetCount++ },
                    onBack = {},
                    headerMenu = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.settings_excluded_folders_title))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.excluded_folders_sheet_subtitle))
            .assertIsDisplayed()
        composeRule.onNodeWithText("A").performClick()
        composeRule.runOnIdle { assertEquals(setOf("Music/A"), lastSettings?.excludedFolders) }
        composeRule.onNodeWithText(context.getString(R.string.action_done)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.excluded_folders_sheet_subtitle))
            .assertDoesNotExist()

        composeRule.onNodeWithText(context.getString(R.string.settings_reset_title))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.reset_settings_dialog_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.action_reset)).performClick()
        composeRule.runOnIdle { assertEquals(1, resetCount) }
    }
}
