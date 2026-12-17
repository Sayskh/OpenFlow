package org.openflow.core.designsystem

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TestHarnessSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun openFlowThemeRendersText() {
        composeRule.setContent {
            OpenFlowTheme {
                Text("OpenFlow")
            }
        }
        composeRule.onNodeWithText("OpenFlow").assertExists()
    }
}
