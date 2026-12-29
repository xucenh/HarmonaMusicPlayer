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
class ResetSettingsDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun showsCopyAndInvokesCallbacks() {
        var dismissCount = 0
        var confirmCount = 0
        composeRule.setContent {
            HarmonaTheme {
                ResetSettingsDialog(
                    onDismiss = { dismissCount++ },
                    onConfirm = { confirmCount++ },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.reset_settings_dialog_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.reset_settings_dialog_message))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.action_cancel)).performClick()
        composeRule.runOnIdle { assertEquals(1, dismissCount) }
        composeRule.onNodeWithText(context.getString(R.string.action_reset)).performClick()
        composeRule.runOnIdle { assertEquals(1, confirmCount) }
    }
}
