package org.openflow.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.openflow.ProjectHomeScreen
import org.openflow.core.designsystem.OpenFlowTheme
import org.openflow.core.model.Project
import org.openflow.feature.preview.AspectRatioPreset
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h600dp-mdpi")
class HomeAndProjectFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeCreatesProjectWithChosenNameAndAspectRatio() {
        var createdName: String? = null
        var createdPreset: AspectRatioPreset? = null
        composeRule.setContent {
            OpenFlowTheme {
                ProjectHomeScreen(
                    projects = emptyList(),
                    onCreateProject = { name, preset ->
                        createdName = name
                        createdPreset = preset
                    },
                    onOpenProject = {},
                    onDeleteProject = {}
                )
            }
        }

        composeRule.onNodeWithText("OpenFlow").assertIsDisplayed()
        composeRule.onNodeWithText("Start your first edit").assertIsDisplayed()
        composeRule.onNodeWithTag("home_new_project").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("new_project_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("new_project_name").performTextReplacement("Reel Cut")
        composeRule.onNodeWithTag("new_project_ratio_9_16").performClick()
        composeRule.onNodeWithTag("new_project_create").performClick()
        composeRule.waitForIdle()

        assertEquals("Reel Cut", createdName)
        assertEquals(AspectRatioPreset.RATIO_9_16, createdPreset)
    }

    @Test
    fun homeListsProjectsAndDeletesAfterConfirmation() {
        val project = Project(
            id = "proj_1",
            name = "Summer Reel",
            width = 1080,
            height = 1920,
            durationFrames = 300L
        )
        var deletedId: String? = null
        var openedId: String? = null
        composeRule.setContent {
            OpenFlowTheme {
                ProjectHomeScreen(
                    projects = listOf(project),
                    onCreateProject = { _, _ -> },
                    onOpenProject = { openedId = it },
                    onDeleteProject = { deletedId = it }
                )
            }
        }

        composeRule.onNodeWithText("Summer Reel").assertIsDisplayed()
        composeRule.onNodeWithText("9:16 · 1080×1920 · 0 clips").assertIsDisplayed()
        composeRule.onNodeWithTag("home_project_proj_1").performClick()
        assertEquals("proj_1", openedId)

        composeRule.onNodeWithTag("home_delete_proj_1").performClick()
        composeRule.waitForIdle()
        assertNull(deletedId)
        composeRule.onNodeWithTag("confirm_delete_project").performClick()
        composeRule.waitForIdle()
        assertEquals("proj_1", deletedId)
    }
}
