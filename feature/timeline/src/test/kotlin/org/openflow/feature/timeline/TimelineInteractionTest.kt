package org.openflow.feature.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TimelineInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun dragHandle(tag: String, steps: Int, step: Offset) {
        composeRule.onNodeWithTag(tag).performTouchInput {
            down(center)
            repeat(steps) { moveBy(step) }
            up()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun playheadMultiStepDragUsesUpdatedScrubCallbackAndAccumulatesTime() {
        val emissions = mutableListOf<Float>()
        composeRule.setContent {
            var time by remember { mutableStateOf(0f) }
            val capturedTime = time
            Box(Modifier.size(300.dp, 80.dp)) {
                Playhead(
                    positionPx = capturedTime * 80f,
                    onScrub = { deltaPx ->
                        val next = (capturedTime + deltaPx / 80f).coerceAtLeast(0f)
                        time = next
                        emissions += next
                    }
                )
            }
        }

        dragHandle("playhead_handle", 4, Offset(20f, 0f))
        val afterFirst = emissions.last()
        assertTrue("first drag did not advance time: $afterFirst", afterFirst > 0.1f)

        dragHandle("playhead_handle", 4, Offset(20f, 0f))
        val afterSecond = emissions.last()
        assertTrue(
            "second drag used stale callback: first=$afterFirst second=$afterSecond",
            afterSecond > afterFirst + 0.2f
        )
        assertTrue("emissions must stay non-negative: $emissions", emissions.all { it >= 0f })
    }

    @Test
    @Config(sdk = [34], qualifiers = "xhdpi")
    fun playheadOffsetUsesDensityAware24dp() {
        composeRule.setContent {
            Box(Modifier.size(300.dp, 80.dp)) {
                Playhead(
                    positionPx = 120f,
                    onScrub = {},
                    modifier = Modifier.testTag("playhead_root")
                )
            }
        }
        val density = composeRule.density.density
        val bounds = composeRule.onNodeWithTag("playhead_handle").fetchSemanticsNode().boundsInRoot
        val expectedLeft = 120f - 24f * density
        assertTrue(
            "left=${bounds.left}, expected=$expectedLeft, density=$density",
            abs(bounds.left - expectedLeft) <= 1.5f
        )
    }

    @Test
    fun rulerTapSeeksAtLocalTimestampIgnoringScrollOffset() {
        var sought = -1f
        composeRule.setContent {
            Box(Modifier.size(400.dp, 28.dp)) {
                TimelineRuler(
                    totalDurationSeconds = 10f,
                    pixelsPerSecond = 80f,
                    scrollOffsetPx = 160f,
                    onSeekSeconds = { sought = it },
                    modifier = Modifier.testTag("timeline_ruler")
                )
            }
        }
        composeRule.onNodeWithTag("timeline_ruler").performTouchInput {
            click(Offset(200f, 14f))
        }
        composeRule.waitForIdle()
        assertTrue("expected ~2.5s, got $sought", abs(sought - 2.5f) < 0.06f)
    }

    @Test
    fun oneFingerSwipeScrollsTimelineAndPinchChangesZoom() {
        val tracks = listOf(
            TrackState(
                id = "t1",
                title = "Video",
                type = TrackType.VIDEO,
                clips = listOf(ClipItem("clip1", "Clip 1", 0f, 1f))
            )
        )
        composeRule.setContent {
            Box(Modifier.size(500.dp, 200.dp)) {
                TimelineView(
                    tracks = tracks,
                    currentTimeSeconds = 0f,
                    totalDurationSeconds = 10f,
                    onSeekSeconds = {}
                )
            }
        }

        val rangeBefore = composeRule.onNodeWithTag("timeline_canvas")
            .fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()
        composeRule.onNodeWithTag("timeline_canvas").performTouchInput {
            down(center)
            moveBy(Offset(-120f, 0f))
            moveBy(Offset(-120f, 0f))
            up()
        }
        composeRule.waitForIdle()
        val rangeAfter = composeRule.onNodeWithTag("timeline_canvas")
            .fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()
        assertTrue("single-finger swipe did not scroll: $rangeBefore -> $rangeAfter", rangeAfter > rangeBefore + 50f)

        val widthBefore = composeRule.onNodeWithTag("clip_clip1").fetchSemanticsNode().size.width
        composeRule.onNodeWithTag("timeline_canvas").performTouchInput {
            down(0, center + Offset(-40f, 0f))
            down(1, center + Offset(40f, 0f))
            moveTo(0, center + Offset(-120f, 0f))
            moveTo(1, center + Offset(120f, 0f))
            up(0)
            up(1)
        }
        composeRule.waitForIdle()
        val widthAfter = composeRule.onNodeWithTag("clip_clip1").fetchSemanticsNode().size.width
        assertTrue("pinch did not zoom clip width: $widthBefore -> $widthAfter", widthAfter > widthBefore * 1.3f)
    }

    @Test
    fun trackHeaderButtonsHave48dpTouchTargets() {
        val track = TrackState(
            id = "a1",
            title = "Audio 1",
            type = TrackType.AUDIO
        )
        composeRule.setContent {
            TrackHeader(
                track = track,
                onToggleVisibility = {},
                onToggleLock = {},
                onToggleMute = {}
            )
        }
        val minPx = 48f * composeRule.density.density
        listOf("Hide track", "Lock track", "Mute track").forEach { desc ->
            val bounds = composeRule.onNodeWithContentDescription(desc)
                .fetchSemanticsNode().boundsInRoot
            assertTrue("$desc width=${bounds.width} < $minPx", bounds.width >= minPx - 0.5f)
            assertTrue("$desc height=${bounds.height} < $minPx", bounds.height >= minPx - 0.5f)
        }
    }
}
