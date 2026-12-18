package org.openflow.editor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.openflow.core.common.Timecode
import org.openflow.core.model.Effect
import org.openflow.core.model.InterpolationType
import org.openflow.core.model.Project
import org.openflow.core.model.TrackType
import org.openflow.core.model.Transform
import org.openflow.engine.media.PlaybackState
import org.openflow.engine.media.PlayerController
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class FakePlayer : PlayerController {
    private val _currentFrame = MutableStateFlow(0L)
    override val currentFrame: StateFlow<Long> = _currentFrame.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState.Idle)
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _videoDimensions = MutableStateFlow(0 to 0)
    override val videoDimensions: StateFlow<Pair<Int, Int>> = _videoDimensions.asStateFlow()

    var preparedUri: String? = null
        private set
    var released: Boolean = false
        private set
    var lastFrame: Long = -1L
        private set
    var lastFps: Int = -1
        private set
    var previewEffects: List<Effect> = emptyList()
        private set

    override fun prepare(uri: String) {
        preparedUri = uri
        _playbackState.value = PlaybackState.Ready
    }

    override fun play() {
        _isPlaying.value = true
    }

    override fun pause() {
        _isPlaying.value = false
    }

    override fun seekToFrame(frame: Long, fps: Int) {
        lastFrame = frame
        lastFps = fps
        _currentFrame.value = frame
    }

    override fun seekToMillisecond(ms: Long) {
        _currentFrame.value = Timecode.fromMilliseconds(ms, 30.0).frame
    }

    override fun setPlaybackSpeed(speed: Float) = Unit

    override fun setVideoEffects(effects: List<Effect>) {
        previewEffects = effects
    }

    override fun release() {
        released = true
        _isPlaying.value = false
        _playbackState.value = PlaybackState.Idle
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectEditorViewModelTest {

    private lateinit var tempDir: File
    private lateinit var repository: ProjectRepository
    private lateinit var player: FakePlayer
    private lateinit var viewModel: ProjectEditorViewModel

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("openflow-test").toFile()
        repository = ProjectRepository(tempDir)
        player = FakePlayer()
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

    @Test
    fun importMediaCreatesTrackClipPersistsProjectAndPreparesPlayer() {
        assertTrue(viewModel.uiState.value.project.tracks.isEmpty())

        viewModel.importMedia(
            uri = "content://media/video/1",
            name = "Intro.mp4",
            durationFrames = 150L,
            type = TrackType.Video
        )

        val state = viewModel.uiState.value
        val track = state.project.tracks.single()
        assertEquals(TrackType.Video, track.type)
        val clip = track.clips.single()
        assertEquals(150L, clip.durationFrames)
        assertEquals(track.id, clip.trackId)
        assertEquals("content://media/video/1", clip.sourceUri)
        assertEquals("content://media/video/1", player.preparedUri)
        assertEquals(clip.id, state.selectedClipId)
        assertTrue(state.project.durationFrames >= 150L)

        val persisted = repository.load()
        assertNotNull(persisted)
        assertEquals(state.project, persisted)
        val json = File(tempDir, "active_project.json").readText()
        assertTrue(json.contains("Intro.mp4"))
        assertTrue(json.contains("content://media/video/1"))
    }

    @Test
    fun mutationsPushUndoSnapshotsAndUndoRedoRestoreExactStates() {
        viewModel.importMedia(
            uri = "content://media/video/1",
            name = "Clip.mp4",
            durationFrames = 120L,
            type = TrackType.Video
        )
        val clipId = viewModel.uiState.value.selectedClipId!!
        viewModel.seekToFrame(30L)

        val states = mutableListOf<Project>(viewModel.uiState.value.project)

        viewModel.updateTransform(Transform(positionX = 40f, rotation = 15f, opacity = 0.5f))
        states += viewModel.uiState.value.project
        assertTrue(viewModel.uiState.value.canUndo)

        viewModel.moveClip(clipId, 10L)
        states += viewModel.uiState.value.project

        viewModel.trimClip(clipId, 10L, 80L)
        states += viewModel.uiState.value.project

        viewModel.toggleKeyframe("rotation", 15f)
        states += viewModel.uiState.value.project
        assertEquals(1, viewModel.uiState.value.project.tracks.single().clips.single().keyframes.size)

        viewModel.seekToFrame(40L)
        viewModel.splitSelectedClip()
        states += viewModel.uiState.value.project
        assertEquals(2, viewModel.uiState.value.project.tracks.single().clips.size)

        // Undo split, keyframe, trim, move, transform in reverse order.
        for (expectedIndex in states.size - 2 downTo 0) {
            viewModel.undo()
            assertEquals(states[expectedIndex], viewModel.uiState.value.project, "undo index $expectedIndex")
        }
        assertTrue(!viewModel.uiState.value.canUndo)
        assertTrue(viewModel.uiState.value.canRedo)

        // Redo all the way forward.
        for (expectedIndex in 1 until states.size) {
            viewModel.redo()
            assertEquals(states[expectedIndex], viewModel.uiState.value.project, "redo index $expectedIndex")
        }
        assertTrue(!viewModel.uiState.value.canRedo)
        assertEquals(states.last(), repository.load())
    }

    @Test
    fun playbackAndFrameNavigationSynchronizePlayerControllerAndState() {
        viewModel.seekToFrame(45L)
        assertEquals(45L, viewModel.uiState.value.currentFrame)
        assertEquals(45L, player.lastFrame)
        assertEquals(30, player.lastFps)
        assertEquals(45L, player.currentFrame.value)

        viewModel.stepFrame(1L)
        assertEquals(46L, viewModel.uiState.value.currentFrame)
        assertEquals(46L, player.currentFrame.value)

        viewModel.stepFrame(-1L)
        assertEquals(45L, viewModel.uiState.value.currentFrame)

        viewModel.togglePlayPause()
        assertTrue(viewModel.uiState.value.isPlaying)
        assertTrue(player.isPlaying.value)

        viewModel.togglePlayPause()
        assertTrue(!viewModel.uiState.value.isPlaying)
        assertTrue(!player.isPlaying.value)

        viewModel.seekToFrame(-10L)
        assertEquals(0L, viewModel.uiState.value.currentFrame)
        viewModel.seekToFrame(999_999L)
        assertEquals(viewModel.uiState.value.project.durationFrames, viewModel.uiState.value.currentFrame)
    }

    @Test
    fun updateTransformUpdatesExistingKeyframeAtCurrentFrame() {
        viewModel.importMedia(
            uri = "content://media/video/1",
            name = "Clip.mp4",
            durationFrames = 90L,
            type = TrackType.Video
        )
        viewModel.seekToFrame(15L)
        viewModel.toggleKeyframe("rotation", 0f, InterpolationType.Linear)

        viewModel.updateTransform(Transform(rotation = 30f))
        val clip = viewModel.uiState.value.project.tracks.single().clips.single()
        val kf = clip.keyframes.single()
        assertEquals(15L, kf.frame)
        assertEquals("rotation", kf.parameterName)
        assertEquals(30f, kf.value, 0.001f)
        assertEquals(30f, viewModel.uiState.value.evaluatedTransform.rotation, 0.001f)
    }

    @Test
    fun effectsRackAddReorderToggleClampAndRemove() {
        viewModel.importMedia(
            uri = "content://media/video/1",
            name = "Clip.mp4",
            durationFrames = 90L,
            type = TrackType.Video
        )
        assertTrue(viewModel.availableEffects.any { it.id == "vignette" })

        viewModel.addEffect("vignette")
        viewModel.addEffect("chromatic_aberration")
        var effects = viewModel.selectedClip()!!.effects
        assertEquals(listOf("vignette", "chromatic_aberration"), effects.map { it.id })
        assertEquals(0.75f, effects.first().parameters["radius"])
        assertEquals(listOf("vignette", "chromatic_aberration"), player.previewEffects.map { it.id })

        viewModel.updateEffectParameter("vignette", "radius", 5f)
        effects = viewModel.selectedClip()!!.effects
        assertEquals(1f, effects.first().parameters["radius"])
        assertEquals(1f, player.previewEffects.first { it.id == "vignette" }.parameters["radius"])

        viewModel.toggleEffect("vignette")
        assertTrue(!viewModel.selectedClip()!!.effects.first().isEnabled)
        assertTrue(!player.previewEffects.first { it.id == "vignette" }.isEnabled)

        viewModel.removeEffect("chromatic_aberration")
        assertEquals(listOf("vignette"), player.previewEffects.map { it.id })
        viewModel.addEffect("chromatic_aberration")

        viewModel.reorderEffect("vignette", 1)
        effects = viewModel.selectedClip()!!.effects
        assertEquals(listOf("chromatic_aberration", "vignette"), effects.map { it.id })

        viewModel.removeEffect("vignette")
        effects = viewModel.selectedClip()!!.effects
        assertEquals(listOf("chromatic_aberration"), effects.map { it.id })
    }

    @Test
    fun updateClipExpressionPersistsReplacesAndClearsByParameterTarget() {
        viewModel.importMedia(
            uri = "content://media/video/1",
            name = "Clip.mp4",
            durationFrames = 90L,
            type = TrackType.Video
        )
        viewModel.updateClipExpression("rotation", "  time * 2  ")
        var expressions = viewModel.selectedClip()!!.expressions
        assertEquals(1, expressions.size)
        assertEquals("rotation", expressions.single().parameterTarget)
        assertEquals("time * 2", expressions.single().expression)
        assertTrue(expressions.single().isEnabled)

        viewModel.updateClipExpression("position_x", "value + 10")
        expressions = viewModel.selectedClip()!!.expressions
        assertEquals(2, expressions.size)
        assertEquals("value + 10", expressions.first { it.parameterTarget == "position_x" }.expression)

        viewModel.updateClipExpression("rotation", "value + 1")
        expressions = viewModel.selectedClip()!!.expressions
        assertEquals(2, expressions.size)
        assertEquals("value + 1", expressions.first { it.parameterTarget == "rotation" }.expression)

        viewModel.updateClipExpression("rotation", "   ")
        expressions = viewModel.selectedClip()!!.expressions
        assertEquals(listOf("position_x"), expressions.map { it.parameterTarget })
    }

    @Test
    fun projectsCanBeCreatedListedOpenedAspectUpdatedAndDeleted() {
        val first = viewModel.createProject("Vertical Reel", 1080, 1920)
        val second = viewModel.createProject("Wide Cut", 1920, 1080)

        assertTrue(viewModel.listProjects().any { it.id == first.id })
        assertTrue(viewModel.listProjects().any { it.id == second.id })

        viewModel.updateProjectAspect(1080, 1080)
        assertEquals(1080, viewModel.uiState.value.project.width)
        assertEquals(1080, viewModel.uiState.value.project.height)
        assertTrue(viewModel.uiState.value.canUndo)
        assertEquals(1080, repository.load()!!.height)

        viewModel.undo()
        assertEquals(1080, viewModel.uiState.value.project.height)
        assertEquals(1920, viewModel.uiState.value.project.width)

        assertTrue(viewModel.openProject(first.id))
        assertEquals(first.id, viewModel.uiState.value.project.id)
        assertEquals(1920, viewModel.uiState.value.project.height)

        assertTrue(viewModel.deleteProject(first.id))
        assertTrue(viewModel.listProjects().none { it.id == first.id })
        assertEquals(second.id, viewModel.uiState.value.project.id)
    }

    @Test
    fun splitIsOnlyAvailableWhenPlayheadIsStrictlyInsideSelectedClip() {
        assertTrue(!viewModel.canSplitSelectedClip())
        viewModel.importMedia("content://video/demo.mp4", "demo.mp4", 300L, TrackType.Video)

        viewModel.seekToFrame(0L)
        assertTrue(!viewModel.canSplitSelectedClip())
        viewModel.seekToFrame(120L)
        assertTrue(viewModel.canSplitSelectedClip())
        viewModel.seekToFrame(300L)
        assertTrue(!viewModel.canSplitSelectedClip())
    }
}
