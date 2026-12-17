package org.openflow.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScrubFieldGestureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun multiStepHorizontalDragUpdatesValueContinuously() {
        var latest = 0f
        composeRule.setContent {
            var value by remember { mutableFloatStateOf(0f) }
            Box {
                ScrubField(
                    value = value,
                    onValueChange = {
                        value = it
                        latest = it
                    },
                    sensitivity = 1f,
                    modifier = Modifier.testTag("scrub_field")
                )
            }
        }

        composeRule.onNodeWithTag("scrub_field").performTouchInput {
            down(center)
            moveBy(Offset(40f, 0f))
            moveBy(Offset(40f, 0f))
            moveBy(Offset(40f, 0f))
            up()
        }
        composeRule.waitForIdle()

        // Each 40px move adds up to 40 * (1f / 10f) = 4f; all three deltas must apply
        // (single delta would stop at <= 4f even after touch slop is subtracted).
        assertTrue("Expected value to accumulate all drag deltas, was $latest", latest >= 9f)
    }

    @Test
    fun tapEntersEditModeAndCommitsTypedValue() {
        var latest = 0f
        composeRule.setContent {
            var value by remember { mutableFloatStateOf(0f) }
            ScrubField(
                value = value,
                onValueChange = {
                    value = it
                    latest = it
                },
                decimalPlaces = 1,
                modifier = Modifier.testTag("scrub_field")
            )
        }

        composeRule.onNodeWithTag("scrub_field").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("42.5")
        composeRule.onNode(hasSetTextAction()).performImeAction()
        composeRule.waitForIdle()

        assertEquals(42.5f, latest, 0.001f)
    }
}
