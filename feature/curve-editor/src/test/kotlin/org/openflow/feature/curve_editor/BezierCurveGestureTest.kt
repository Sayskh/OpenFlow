package org.openflow.feature.curve_editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BezierCurveGestureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun dragHandle(tag: String, steps: List<Offset>) {
        composeRule.onNodeWithTag(tag).performTouchInput {
            down(center)
            steps.forEach { moveBy(it) }
            up()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun draggingHandlesAccumulatesAcrossEventsAndStaysNormalized() {
        var curve = BezierCurve()
        composeRule.setContent {
            var current by remember { mutableStateOf(curve) }
            Box(Modifier.size(260.dp, 320.dp).testTag("panel")) {
                BezierCurveCanvas(
                    curve = current,
                    onCurveChange = {
                        current = it
                        curve = it
                    }
                )
            }
        }

        dragHandle("curve_handle_p1", List(4) { Offset(20f, 0f) })
        assertTrue("p1x did not accumulate: ${curve.p1x}", curve.p1x > 0.45f)
        assertTrue("p1x out of bounds: ${curve.p1x}", curve.p1x in 0f..1f)

        dragHandle("curve_handle_p2", List(4) { Offset(20f, 20f) })
        assertTrue("p2x did not accumulate: ${curve.p2x}", curve.p2x > 0.4f)
        assertTrue("p2y did not accumulate: ${curve.p2y}", curve.p2y < 0.85f)
        assertTrue("p2 out of bounds: ${curve.p2x}", curve.p2x in 0f..1f)
        assertTrue("p2y out of bounds: ${curve.p2y}", curve.p2y in 0f..1f)
    }

    @Test
    fun presetChipsEmitExpectedCurves() {
        var curve = BezierCurve()
        composeRule.setContent {
            var current by remember { mutableStateOf(curve) }
            Box(Modifier.size(260.dp, 320.dp)) {
                BezierCurveCanvas(
                    curve = current,
                    onCurveChange = {
                        current = it
                        curve = it
                    }
                )
            }
        }

        composeRule.onNodeWithText("Linear").performClick()
        assertEquals(BezierCurve.Linear, curve)
        composeRule.onNodeWithText("Ease In").performClick()
        assertEquals(BezierCurve.EaseIn, curve)
        composeRule.onNodeWithText("Ease Out").performClick()
        assertEquals(BezierCurve.EaseOut, curve)
        composeRule.onNodeWithText("Ease In-Out").performClick()
        assertEquals(BezierCurve.EaseInOut, curve)
    }

    @Test
    fun extendedEasingPresetsEmitExpectedCurves() {
        var curve = BezierCurve()
        composeRule.setContent {
            var current by remember { mutableStateOf(curve) }
            Box(Modifier.size(260.dp, 320.dp)) {
                BezierCurveCanvas(
                    curve = current,
                    onCurveChange = {
                        current = it
                        curve = it
                    }
                )
            }
        }

        val expected = listOf(
            "fast_out_slow_in" to BezierCurve.FastOutSlowIn,
            "ease_in_cubic" to BezierCurve.EaseInCubic,
            "ease_out_cubic" to BezierCurve.EaseOutCubic,
            "ease_in_out_cubic" to BezierCurve.EaseInOutCubic
        )
        assertEquals(8, BezierCurve.presets.size)
        expected.forEach { (key, preset) ->
            composeRule.onNodeWithTag("curve_preset_$key").performScrollTo().performClick()
            assertEquals(preset, curve)
        }
    }

    @Test
    fun handlesAtExtremeValuesStayInside260dpPanel() {
        var curve = BezierCurve(p1x = 0f, p1y = 0f, p2x = 1f, p2y = 1f)
        composeRule.setContent {
            Box(Modifier.size(260.dp, 320.dp).testTag("panel")) {
                BezierCurveCanvas(
                    curve = curve,
                    onCurveChange = { curve = it }
                )
            }
        }

        val panel = composeRule.onNodeWithTag("panel").fetchSemanticsNode().boundsInRoot
        listOf("curve_handle_p1", "curve_handle_p2").forEach { tag ->
            val handle = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag left clipped: $handle vs $panel", handle.left >= panel.left - 0.5f)
            assertTrue("$tag top clipped: $handle vs $panel", handle.top >= panel.top - 0.5f)
            assertTrue("$tag right clipped: $handle vs $panel", handle.right <= panel.right + 0.5f)
            assertTrue("$tag bottom clipped: $handle vs $panel", handle.bottom <= panel.bottom + 0.5f)
        }
    }
}
