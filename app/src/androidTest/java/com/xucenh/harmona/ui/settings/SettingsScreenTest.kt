package com.xucenh.harmona.ui.settings

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xucenh.harmona.R
import com.xucenh.harmona.ui.theme.HarmonaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun showsExistingActionsAndInvokesTheirCallbacks() {
        var shareCount = 0
        var settingsCount = 0
        composeRule.setContent {
            HarmonaTheme {
                SettingsContent(
                    onShareLogs = { shareCount++ },
                    onOpenSystemSettings = { settingsCount++ },
                    headerMenu = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.settings_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.action_share_logs))
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_open_system_settings))
            .assertIsDisplayed()
            .performClick()

        composeRule.runOnIdle {
            assertEquals(1, shareCount)
            assertEquals(1, settingsCount)
        }
    }
}
