package org.openflow.feature.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreviewViewportTransformTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun dragNode(tag: String, steps: List<Offset>) {
        composeRule.onNodeWithTag(tag).performTouchInput {
            down(center)
            steps.forEach { moveBy(it) }
            up()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun draggingTransformBoxMovesCumulativelyAcrossMultipleEvents() {
        var state = TransformBoxState()
        composeRule.setContent {
            var current by remember { mutableStateOf(state) }
            Box(Modifier.size(320.dp, 180.dp)) {
                PreviewViewport(
                    aspectRatioPreset = AspectRatioPreset.RATIO_16_9,
                    showSafeGuides = false,
                    transformState = current,
                    onTransformChange = {
                        current = it
                        state = it
                    }
                )
            }
        }
        val density = composeRule.density.density
        val parentW = 320f * density
        val parentH = 180f * density

        dragNode("preview_transform_box", listOf(Offset(30f, 20f), Offset(30f, 20f), Offset(30f, 20f)))

        // Old implementation restarted pointerInput on every state update and lost later deltas.
        // Allow for touch-slop consumption on the first event.
        assertTrue("x did not accumulate: ${state.x}", state.x - 0.2f > 1.5f * 30f / parentW)
        assertTrue("y did not accumulate: ${state.y}", state.y - 0.2f > 1.5f * 20f / parentH)
        assertTrue("x exceeded bounds", state.x <= 1f - state.width + 0.001f)
        assertTrue("y exceeded bounds", state.y <= 1f - state.height + 0.001f)
    }

    @Test
    fun cornerHandleResizeAccumulatesAndEnforcesMinimum48dp() {
        var state = TransformBoxState()
        composeRule.setContent {
            var current by remember { mutableStateOf(state) }
            Box(Modifier.size(320.dp, 180.dp)) {
                PreviewViewport(
                    aspectRatioPreset = AspectRatioPreset.RATIO_16_9,
                    showSafeGuides = false,
                    transformState = current,
                    onTransformChange = {
                        current = it
                        state = it
                    }
                )
            }
        }
        val density = composeRule.density.density
        val parentW = 320f * density
        val parentH = 180f * density

        val beforeWidth = state.width
        dragNode("handle_br", listOf(Offset(20f, 10f), Offset(20f, 10f), Offset(20f, 10f)))
        assertTrue(
            "width did not accumulate: ${state.width}",
            state.width - beforeWidth > 2f * 20f / parentW
        )

        // Drag top-left far past bottom-right; box must stay clamped to >= 48dp.
        dragNode("handle_tl", listOf(Offset(200f, 120f), Offset(200f, 120f), Offset(200f, 120f)))
        assertTrue("width below 48dp: ${state.width * 320f}dp", state.width * 320f >= 48f - 0.5f)
        assertTrue("height below 48dp: ${state.height * 180f}dp", state.height * 180f >= 48f - 0.5f)
        assertTrue("x negative", state.x >= 0f)
        assertTrue("y negative", state.y >= 0f)
        assertTrue("box exceeds parent width", state.x + state.width <= 1.001f)
        assertTrue("box exceeds parent height", state.y + state.height <= 1.001f)
        assertTrue("height px below 48dp: ${state.height * parentH}", state.height * parentH >= 48f * density - 0.5f)
    }
}
