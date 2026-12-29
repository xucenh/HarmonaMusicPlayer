package com.xucenh.harmona.ui.settings

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xucenh.harmona.R
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.theme.HarmonaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExcludedFoldersSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun song(id: Long) = Song(
        id = id,
        title = "Song $id",
        artist = "Artist",
        album = "Album",
        genre = "Genre",
        albumId = 1L,
        durationMs = 60_000L,
        dateAddedSeconds = 100L,
        contentUri = Uri.parse("content://test/$id"),
        artworkUri = null,
        folderPath = "Music/A",
    )

    @Test
    fun showsRowsWithIndicatorsTogglesAndDone() {
        var toggled: String? = null
        var doneCount = 0
        val folders = listOf(
            FolderCollection("Music/A", listOf(song(1), song(2))),
            FolderCollection("Music/B", listOf(song(3))),
        )
        composeRule.setContent {
            HarmonaTheme {
                ExcludedFoldersContent(
                    folders = folders,
                    excludedFolders = setOf("Music/A", "Music/Gone"),
                    onToggleFolder = { toggled = it },
                    onDone = { doneCount++ },
                )
            }
        }

        composeRule.onNodeWithText("A").assertIsOn()
        composeRule.onNodeWithText("B").assertIsOff()
        composeRule.onNodeWithText("Gone").assertIsOn()
        val goneSubtitle = context.getString(
            R.string.excluded_folders_row_subtitle,
            "Music/Gone",
            context.resources.getQuantityString(
                R.plurals.library_collection_song_count,
                0,
                0,
            ),
        )
        composeRule.onNodeWithText(goneSubtitle).assertExists()

        composeRule.onNodeWithText("B").performClick()
        composeRule.runOnIdle { assertEquals("Music/B", toggled) }
        composeRule.onNodeWithText(context.getString(R.string.action_done)).performClick()
        composeRule.runOnIdle { assertEquals(1, doneCount) }
    }

    @Test
    fun emptyLibraryShowsEmptyMessageAndDone() {
        composeRule.setContent {
            HarmonaTheme {
                ExcludedFoldersContent(
                    folders = emptyList(),
                    excludedFolders = emptySet(),
                    onToggleFolder = {},
                    onDone = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.excluded_folders_empty_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.excluded_folders_empty_body))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.action_done)).assertExists()
    }
}
