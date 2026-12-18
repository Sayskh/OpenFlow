package org.openflow.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.openflow.OpenFlowEditingShell
import org.openflow.core.designsystem.OpenFlowTheme
import org.openflow.core.model.BezierHandle
import org.openflow.core.model.InterpolationType
import org.openflow.core.model.KeyframeEvaluator
import org.openflow.core.model.TrackType
import org.openflow.engine.media.PlaybackState
import org.openflow.engine.media.PlayerController
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

private class UiTestPlayer : PlayerController {
    private val _currentFrame = MutableStateFlow(0L)
    override val currentFrame: StateFlow<Long> = _currentFrame.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState.Idle)
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _videoDimensions = MutableStateFlow(0 to 0)
    override val videoDimensions: StateFlow<Pair<Int, Int>> = _videoDimensions.asStateFlow()

    override fun prepare(uri: String) {
        _playbackState.value = PlaybackState.Ready
    }

    override fun play() {
        _isPlaying.value = true
    }

    override fun pause() {
        _isPlaying.value = false
    }

    override fun seekToFrame(frame: Long, fps: Int) {
        _currentFrame.value = frame
    }

    override fun seekToMillisecond(ms: Long) = Unit

    override fun setPlaybackSpeed(speed: Float) = Unit

    override fun release() {
        _isPlaying.value = false
        _playbackState.value = PlaybackState.Idle
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h600dp-mdpi")
class MainActivityEditorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var tempDir: File
    private lateinit var repository: ProjectRepository
    private lateinit var player: UiTestPlayer
    private lateinit var viewModel: ProjectEditorViewModel

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("openflow-ui-test").toFile()
        repository = ProjectRepository(tempDir)
        player = UiTestPlayer()
        viewModel = ProjectEditorViewModel(
            repository = repository,
            playerController = player,
            coroutineScope = CoroutineScope(UnconfinedTestDispatcher())
        )
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun setEditorContent(
        onImportVideo: () -> Unit = {},
        onImportAudio: () -> Unit = {},
        onExport: () -> Unit = {}
    ) {
        composeRule.setContent {
            OpenFlowTheme {
                OpenFlowEditingShell(
                    viewModel = viewModel,
                    onImportVideo = onImportVideo,
                    onImportAudio = onImportAudio,
                    onExport = onExport
                )
            }
        }
    }

    @Test
    fun exportButtonOpensExportSheet() {
        var exportClicks = 0
        setEditorContent(onExport = { exportClicks++ })

        composeRule.onNodeWithTag("topbar_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_export").performClick()
        composeRule.waitForIdle()

        assertEquals(1, exportClicks)
        composeRule.onNodeWithText("Export Video").assertIsDisplayed()
    }

    @Test
    fun topBarRendersProjectActionsWithTouchTargets() {
        var importClicks = 0
        setEditorContent(onImportVideo = { importClicks++ })

        listOf("topbar_back", "topbar_undo", "topbar_redo", "import_video", "import_audio", "topbar_more")
            .forEach { tag ->
                composeRule.onNodeWithTag(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            }
        composeRule.onNodeWithText("16:9").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("aspect_ratio_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aspect_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("aspect_option_9_16").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("9:16").assertIsDisplayed()
        assertEquals(1080, viewModel.uiState.value.project.width)
        assertEquals(1920, viewModel.uiState.value.project.height)

        composeRule.onNodeWithText("+ Import").performClick()
        assertEquals(1, importClicks)
    }

    @Test
    fun inspectorEditsUpdatePreviewTransformAndKeyframeStates() {
        viewModel.importMedia("content://video/demo.mp4", "demo.mp4", 300L, TrackType.Video)
        setEditorContent()

        composeRule.onNodeWithText("Inspector").performClick()
        composeRule.onNodeWithTag("preview_video_content").assertExists()

        val rotationNode = composeRule.onNodeWithTag("inspector_rotation_scrub")
        rotationNode.performTouchInput {
            down(center)
            moveBy(Offset(40f, 0f))
            moveBy(Offset(40f, 0f))
            moveBy(Offset(40f, 0f))
            up()
        }
        composeRule.waitForIdle()

        val rotation = viewModel.uiState.value.evaluatedTransform.rotation
        assertTrue("rotation did not change from scrub drag: $rotation", rotation > 0f)

        val description = composeRule.onNodeWithTag("preview_video_content")
            .fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]
        assertTrue("preview state did not reflect rotation: $description", description.contains("rotation="))
        assertTrue("preview state still shows zero rotation: $description", !description.contains("rotation=0.00"))

        val keyframeNode = composeRule.onNodeWithTag("keyframe_${KeyframeEvaluator.ROTATION}")
        assertEquals("INACTIVE", keyframeNode.fetchSemanticsNode().config[SemanticsProperties.StateDescription])

        keyframeNode.performClick()
        composeRule.waitForIdle()
        assertTrue(
            KeyframeEvaluator.ROTATION in viewModel.uiState.value.activeKeyframeParameters
        )
        assertEquals(
            "ACTIVE",
            composeRule.onNodeWithTag("keyframe_${KeyframeEvaluator.ROTATION}")
                .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        )

        viewModel.seekToFrame(10L)
        composeRule.waitForIdle()
        assertEquals(
            "INTERPOLATED",
            composeRule.onNodeWithTag("keyframe_${KeyframeEvaluator.ROTATION}")
                .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        )
    }

    @Test
    fun curveEditUpdatesActiveKeyframeHandles() {
        viewModel.importMedia("content://video/demo.mp4", "demo.mp4", 300L, TrackType.Video)
        viewModel.toggleKeyframe(KeyframeEvaluator.ROTATION, value = 15f)

        viewModel.updateKeyframeHandles(
            parameterName = KeyframeEvaluator.ROTATION,
            handleIn = BezierHandle(0.25f, 0.1f),
            handleOut = BezierHandle(0.75f, 0.9f)
        )

        val keyframe = viewModel.uiState.value.project.tracks
            .flatMap { it.clips }
            .flatMap { it.keyframes }
            .first { it.parameterName == KeyframeEvaluator.ROTATION }
        assertEquals(InterpolationType.Bezier, keyframe.interpolationType)
        assertEquals(BezierHandle(0.25f, 0.1f), keyframe.handleIn)
        assertEquals(BezierHandle(0.75f, 0.9f), keyframe.handleOut)
    }

    @Test
    fun expressionEditorAppliesExpressionToSelectedClip() {
        viewModel.importMedia("content://video/demo.mp4", "demo.mp4", 300L, TrackType.Video)
        setEditorContent()

        composeRule.onNodeWithText("Inspector").performClick()
        composeRule.onNodeWithTag("expression_${KeyframeEvaluator.ROTATION}").performClick()
        composeRule.onNodeWithTag("expression_input").performTextReplacement("time * 2")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("[Console: OK]", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("expression_apply").performClick()
        composeRule.waitForIdle()

        val clip = viewModel.selectedClip()!!
        assertEquals(1, clip.expressions.size)
        assertEquals(KeyframeEvaluator.ROTATION, clip.expressions.single().parameterTarget)
        assertEquals("time * 2", clip.expressions.single().expression)
    }

    @Test
    fun splitAndDeleteButtonsMutateSelectedClip() {
        viewModel.importMedia("content://video/demo.mp4", "demo.mp4", 300L, TrackType.Video)
        viewModel.seekToFrame(120L)
        setEditorContent()

        composeRule.onNodeWithTag("topbar_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_split").performClick()
        composeRule.waitForIdle()

        val clipsAfterSplit = viewModel.uiState.value.project.tracks.flatMap { it.clips }
        assertEquals(2, clipsAfterSplit.size)
        assertTrue(clipsAfterSplit.any { it.startFrame == 120L })

        composeRule.onNodeWithTag("topbar_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_delete").performClick()
        composeRule.waitForIdle()
        val clipsAfterDelete = viewModel.uiState.value.project.tracks.flatMap { it.clips }
        assertEquals(1, clipsAfterDelete.size)
    }
}
