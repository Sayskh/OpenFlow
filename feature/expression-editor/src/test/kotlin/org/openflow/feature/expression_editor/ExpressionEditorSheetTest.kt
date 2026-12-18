package org.openflow.feature.expression_editor

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpressionEditorSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun waitForStatus(fragment: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(fragment, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun validExpressionShowsConsoleOkInsertsChipAtCursorAndApplies() {
        var applied: String? = null
        composeRule.setContent {
            ExpressionEditorSheet(
                parameterName = "rotation",
                initialExpression = "",
                onApply = { applied = it },
                onDismiss = {}
            )
        }

        composeRule.onNodeWithTag("expression_input").performTextReplacement("value + ")
        composeRule.onNodeWithTag("expression_chip_time").performClick()
        composeRule.onNodeWithTag("expression_input").assertTextContains("value + time")

        composeRule.onNodeWithTag("expression_chip_sin").performClick()
        composeRule.onNodeWithTag("expression_input").assertTextContains("sin()", substring = true)
        composeRule.onNodeWithTag("expression_chip_wiggle").performClick()
        composeRule.onNodeWithTag("expression_input").assertTextContains("wiggle()", substring = true)

        composeRule.onNodeWithTag("expression_input").performTextReplacement("value + time")
        waitForStatus("[Console: OK]")
        composeRule.onNodeWithTag("expression_apply").assertIsEnabled().performClick()
        assertEquals("value + time", applied)
    }

    @Test
    fun malformedExpressionShowsErrorDisablesApplyAndRevertRestoresLastValid() {
        composeRule.setContent {
            ExpressionEditorSheet(
                parameterName = "opacity",
                initialExpression = "value",
                onApply = {},
                onDismiss = {}
            )
        }
        waitForStatus("[Console: OK]")

        composeRule.onNodeWithTag("expression_input").performTextReplacement("value + (")
        waitForStatus("[Console: ERROR]")
        composeRule.onNodeWithTag("expression_error_banner").assertExists()
        composeRule.onNodeWithTag("expression_apply").assertIsNotEnabled()

        composeRule.onNodeWithTag("expression_revert").performClick()
        composeRule.onNodeWithTag("expression_input").assertTextContains("value")
        waitForStatus("[Console: OK]")
        composeRule.onNodeWithTag("expression_apply").assertIsEnabled()
    }
}
