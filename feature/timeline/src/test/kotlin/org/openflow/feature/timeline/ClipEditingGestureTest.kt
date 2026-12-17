package org.openflow.feature.timeline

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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
@Config(sdk = [34], qualifiers = "w800dp-h600dp-mdpi")
class ClipEditingGestureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun snapTimeSecondsSnapsToPlayheadAndClipEdgesAndClampsAtZero() {
        assertEquals(
            2.0f,
            snapTimeSeconds(2.05f, 1f, 100f, playheadSeconds = 2.0f),
            0.001f
        )
        assertEquals(
            3.0f,
            snapTimeSeconds(2.92f, 1f, 100f, otherClipEdgesSeconds = listOf(3f)),
            0.001f
        )
        // End edge snaps: raw start 0.95 with duration 1 => end 1.95 snaps to adjacent edge 2.0.
        assertEquals(
            1.0f,
            snapTimeSeconds(0.95f, 1f, 100f, otherClipEdgesSeconds = listOf(2f)),
            0.001f
        )
        assertEquals(
            4.5f,
            snapTimeSeconds(4.5f, 1f, 100f, playheadSeconds = 6f),
            0.001f
        )
        assertEquals(
            0f,
            snapTimeSeconds(-0.25f, 1f, 100f),
            0.001f
        )
    }

    private fun drag(tag: String, moves: List<Offset>) {
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput {
            down(center)
            moves.forEach { moveBy(it) }
            up()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun draggingSelectedClipMovesStartAndSnapsToPlayheadThenClampsAtZero() {
        var currentClip = ClipItem("clip1", "Clip 1", 0f, 2f)
        composeRule.setContent {
            var tracks by remember {
                mutableStateOf(
                    listOf(
                        TrackState(
                            id = "t1",
                            title = "Video",
                            type = TrackType.VIDEO,
                            clips = listOf(currentClip)
                        )
                    )
                )
            }
            var selectedClipId by remember { mutableStateOf<String?>(null) }
            Box(Modifier.size(500.dp, 200.dp)) {
                TimelineView(
                    tracks = tracks,
                    currentTimeSeconds = 0.8f,
                    totalDurationSeconds = 10f,
                    onSeekSeconds = {},
                    selectedClipId = selectedClipId,
                    onSelectClip = { selectedClipId = it },
                    onMoveClip = { id, newStart ->
                        tracks = tracks.map { track ->
                            track.copy(
                                clips = track.clips.map { clip ->
                                    if (clip.id == id) clip.copy(startSeconds = newStart) else clip
                                }
                            )
                        }
                        currentClip = currentClip.copy(startSeconds = newStart)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("clip_clip1").performClick()
        composeRule.waitForIdle()
        drag("clip_clip1", List(4) { Offset(20f, 0f) })
        assertEquals(0.8f, currentClip.startSeconds, 0.001f)

        drag("clip_clip1", List(3) { Offset(-40f, 0f) })
        assertEquals(0f, currentClip.startSeconds, 0.001f)
    }

    @Test
    fun trimHandlesAdjustStartDurationAndPreserveMinimumDuration() {
        var currentClip = ClipItem("clip1", "Clip 1", 1f, 2f)
        composeRule.setContent {
            var tracks by remember {
                mutableStateOf(
                    listOf(
                        TrackState(
                            id = "t1",
                            title = "Video",
                            type = TrackType.VIDEO,
                            clips = listOf(currentClip)
                        )
                    )
                )
            }
            var selectedClipId by remember { mutableStateOf<String?>(null) }
            Box(Modifier.size(500.dp, 200.dp)) {
                TimelineView(
                    tracks = tracks,
                    currentTimeSeconds = 20f,
                    totalDurationSeconds = 10f,
                    onSeekSeconds = {},
                    selectedClipId = selectedClipId,
                    onSelectClip = { selectedClipId = it },
                    onMoveClip = { _, _ -> },
                    onTrimClip = { id, newStart, newDuration ->
                        tracks = tracks.map { track ->
                            track.copy(
                                clips = track.clips.map { clip ->
                                    if (clip.id == id) {
                                        clip.copy(startSeconds = newStart, durationSeconds = newDuration)
                                    } else {
                                        clip
                                    }
                                }
                            )
                        }
                        currentClip = currentClip.copy(
                            startSeconds = newStart,
                            durationSeconds = newDuration
                        )
                    }
                )
            }
        }

        composeRule.onNodeWithTag("clip_clip1").performClick()
        composeRule.waitForIdle()

        drag("trim_left_clip1", List(3) { Offset(20f, 0f) })
        val afterLeft = currentClip
        assertTrue("left trim did not advance start: $afterLeft", afterLeft.startSeconds > 1f)
        assertTrue("left trim did not shrink duration: $afterLeft", afterLeft.durationSeconds < 2f)
        assertEquals(3f, afterLeft.startSeconds + afterLeft.durationSeconds, 0.02f)

        drag("trim_right_clip1", List(3) { Offset(20f, 0f) })
        val afterRight = currentClip
        assertEquals(afterLeft.startSeconds, afterRight.startSeconds, 0.001f)
        assertTrue(
            "right trim did not extend duration: ${afterRight.durationSeconds}",
            afterRight.durationSeconds > afterLeft.durationSeconds + 0.1f
        )

        drag("trim_right_clip1", List(4) { Offset(-60f, 0f) })
        assertEquals(MinClipDurationSeconds, currentClip.durationSeconds, 0.001f)
        assertEquals(afterRight.startSeconds, currentClip.startSeconds, 0.001f)
    }

    @Test
    fun emptyTimelineShowsImportMediaCta() {
        var importClicks = 0
        composeRule.setContent {
            Box(Modifier.size(500.dp, 200.dp)) {
                TimelineView(
                    tracks = emptyList(),
                    currentTimeSeconds = 0f,
                    totalDurationSeconds = 10f,
                    onSeekSeconds = {},
                    onImportMediaClick = { importClicks++ }
                )
            }
        }
        composeRule.onNodeWithText("+ Import Media").performClick()
        composeRule.waitForIdle()
        assertEquals(1, importClicks)
    }
}
