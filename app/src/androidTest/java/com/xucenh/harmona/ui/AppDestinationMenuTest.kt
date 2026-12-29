package com.xucenh.harmona.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xucenh.harmona.R
import com.xucenh.harmona.ui.theme.HarmonaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDestinationMenuTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun selectingAnotherDestinationInvokesCallbackAndClosesMenu() {
        var selected: AppDestination? = null
        composeRule.setContent {
            HarmonaTheme {
                AppDestinationMenu(
                    currentDestination = AppDestination.Library,
                    onDestinationSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.action_open_views),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.library_title))
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithText(context.getString(R.string.settings_title))
            .assertIsDisplayed()
            .performClick()

        composeRule.runOnIdle { assertEquals(AppDestination.Settings, selected) }
        composeRule.onNodeWithText(context.getString(R.string.settings_title)).assertDoesNotExist()
    }

    @Test
    fun selectingCurrentDestinationClosesMenuWithoutCallback() {
        var selected: AppDestination? = null
        composeRule.setContent {
            HarmonaTheme {
                AppDestinationMenu(
                    currentDestination = AppDestination.Library,
                    onDestinationSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.action_open_views),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.library_title))
            .assertIsSelected()
            .performClick()

        composeRule.onNodeWithText(context.getString(R.string.library_title)).assertDoesNotExist()
        composeRule.runOnIdle { assertNull(selected) }
    }
}
