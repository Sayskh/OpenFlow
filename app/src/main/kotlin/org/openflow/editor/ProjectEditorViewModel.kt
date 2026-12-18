package org.openflow.editor

import android.view.SurfaceView
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.openflow.core.model.BezierHandle
import org.openflow.core.model.Clip
import org.openflow.core.model.Effect
import org.openflow.core.model.EffectType
import org.openflow.core.model.Expression
import org.openflow.core.model.InterpolationType
import org.openflow.core.model.Keyframe
import org.openflow.core.model.KeyframeEvaluator
import org.openflow.core.model.Project
import org.openflow.core.model.ProjectMutations
import org.openflow.core.model.Track
import org.openflow.core.model.TrackType
import org.openflow.core.model.Transform
import org.openflow.core.plugin.ParameterDefinition
import org.openflow.core.plugin.PluginManifest
import org.openflow.core.plugin.PluginRegistry
import org.openflow.core.plugin.PluginType
import org.openflow.engine.media.PlaybackState
import org.openflow.engine.media.PlayerController
import java.util.UUID

data class EditorUiState(
    val project: Project = ProjectEditorViewModel.defaultProject(),
    val selectedClipId: String? = null,
    val currentFrame: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackState: PlaybackState = PlaybackState.Idle,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val evaluatedTransform: Transform = Transform.Default,
    val activeKeyframeParameters: Set<String> = emptySet(),
    val animatedParameters: Set<String> = emptySet()
)

class ProjectEditorViewModel(
    private val repository: ProjectRepository,
    private val playerController: PlayerController,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) : ViewModel() {

    private val undoStack = ArrayDeque<Project>()
    private val redoStack = ArrayDeque<Project>()
    private var lastPreviewEffects: List<Effect>? = null
    private val pluginRegistry: PluginRegistry = PluginRegistry().apply {
        discoverBuiltInPlugins()
    }

    val availableEffects: List<PluginManifest>
        get() = pluginRegistry.plugins.value.filter { it.type == PluginType.ShaderEffect }

    fun listProjects(): List<Project> = repository.list()

    fun createProject(
        name: String,
        width: Int,
        height: Int,
        fps: Double = 30.0
    ): Project {
        val project = Project(
            id = "project_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Untitled Project" },
            width = width.coerceAtLeast(16),
            height = height.coerceAtLeast(16),
            fps = fps.coerceIn(1.0, 120.0),
            durationFrames = 900L,
            tracks = emptyList()
        )
        repository.save(project)
        undoStack.clear()
        redoStack.clear()
        _uiState.value = buildState(project, null, 0L)
        return project
    }

    fun openProject(projectId: String): Boolean {
        val project = repository.load(projectId) ?: return false
        if (playerController.isPlaying.value) playerController.pause()
        repository.activate(project)
        undoStack.clear()
        redoStack.clear()
        _uiState.value = buildState(project, null, 0L)
        val mediaUri = project.tracks
            .sortedBy { it.zIndex }
            .asSequence()
            .flatMap { it.clips.asSequence() }
            .mapNotNull { it.sourceUri }
            .firstOrNull { it.isNotBlank() }
        if (mediaUri != null) {
            playerController.prepare(mediaUri)
        }
        return true
    }

    fun deleteProject(projectId: String): Boolean {
        val removed = repository.delete(projectId)
        if (removed && _uiState.value.project.id == projectId) {
            val next = repository.list().firstOrNull() ?: defaultProject()
            if (next.id != projectId) {
                repository.activate(next)
                undoStack.clear()
                redoStack.clear()
                _uiState.value = buildState(next, null, 0L)
            }
        }
        return removed
    }

    fun updateProjectAspect(width: Int, height: Int) {
        val safeWidth = width.coerceAtLeast(16)
        val safeHeight = height.coerceAtLeast(16)
        val current = _uiState.value.project
        if (current.width == safeWidth && current.height == safeHeight) return
        applyProjectChange(current.copy(width = safeWidth, height = safeHeight))
    }

    fun canSplitSelectedClip(): Boolean {
        val clip = selectedClip() ?: return false
        val frame = _uiState.value.currentFrame
        return frame > clip.startFrame && frame < clip.endFrame
    }

    private val initialProject = repository.load() ?: defaultProject()
    private val _uiState = MutableStateFlow(buildState(initialProject, null, 0L))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    val hasVideoSurface: Boolean
        get() = playerController.supportsVideoSurface

    fun bindVideoSurfaceView(surfaceView: SurfaceView?) {
        playerController.setVideoSurfaceView(surfaceView)
    }

    init {
        coroutineScope.launch {
            playerController.currentFrame.collect { frame ->
                updateCurrentFrame(frame)
            }
        }
        coroutineScope.launch {
            playerController.isPlaying.collect { playing ->
                _uiState.value = _uiState.value.copy(isPlaying = playing)
            }
        }
        coroutineScope.launch {
            playerController.playbackState.collect { state ->
                _uiState.value = _uiState.value.copy(playbackState = state)
            }
        }
    }

    fun importMedia(
        uri: String,
        name: String,
        durationFrames: Long,
        type: TrackType = TrackType.Video
    ) {
        val current = _uiState.value.project
        val displayName = name.ifBlank { deriveDisplayName(uri) }
        val trackId = "track_${type.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
        val clipId = "clip_${UUID.randomUUID().toString().take(8)}"
        val clip = Clip(
            id = clipId,
            trackId = trackId,
            startFrame = 0L,
            durationFrames = durationFrames.coerceAtLeast(1L),
            sourceUri = uri
        )
        val track = Track(
            id = trackId,
            name = displayName,
            type = type,
            zIndex = current.tracks.size,
            clips = listOf(clip)
        )
        val project = current.copy(
            tracks = current.tracks + track,
            durationFrames = maxOf(current.durationFrames, clip.endFrame)
        )
        repository.save(project)
        undoStack.clear()
        redoStack.clear()
        _uiState.value = buildState(project, clipId, 0L)
        if (type == TrackType.Video || type == TrackType.Audio) {
            playerController.prepare(uri)
        }
    }

    fun selectClip(clipId: String?) {
        _uiState.value = buildState(
            _uiState.value.project,
            clipId,
            _uiState.value.currentFrame
        )
    }

    fun seekToFrame(frame: Long) {
        val project = _uiState.value.project
        val clamped = frame.coerceIn(0L, project.durationFrames.coerceAtLeast(0L))
        _uiState.value = _uiState.value.copy(
            currentFrame = clamped,
            evaluatedTransform = evaluateSelectedTransform(
                project,
                _uiState.value.selectedClipId,
                clamped
            ),
            activeKeyframeParameters = activeKeyframeParameters(
                project,
                _uiState.value.selectedClipId,
                clamped
            ),
            animatedParameters = animatedParameters(
                project,
                _uiState.value.selectedClipId
            )
        )
        val fps = project.fps.toInt().coerceAtLeast(1)
        playerController.seekToFrame(clamped, fps)
    }

    fun stepFrame(deltaFrames: Long) {
        seekToFrame(_uiState.value.currentFrame + deltaFrames)
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) pause() else play()
    }

    fun play() {
        _uiState.value = _uiState.value.copy(isPlaying = true)
        playerController.play()
    }

    fun pause() {
        _uiState.value = _uiState.value.copy(isPlaying = false)
        playerController.pause()
    }

    fun moveClip(clipId: String, newStartFrame: Long) {
        applyProjectChange(ProjectMutations.moveClip(_uiState.value.project, clipId, newStartFrame))
    }

    fun trimClip(clipId: String, newStartFrame: Long, newDurationFrames: Long) {
        applyProjectChange(
            ProjectMutations.trimClip(_uiState.value.project, clipId, newStartFrame, newDurationFrames)
        )
    }

    fun splitSelectedClip(): Boolean {
        val clipId = _uiState.value.selectedClipId ?: return false
        val split = ProjectMutations.splitClip(
            _uiState.value.project,
            clipId,
            _uiState.value.currentFrame
        ) ?: return false
        applyProjectChange(split)
        return true
    }

    fun deleteClip(clipId: String) {
        val project = _uiState.value.project
        val updated = ProjectMutations.deleteClip(project, clipId)
        val selection = if (_uiState.value.selectedClipId == clipId) {
            null
        } else {
            _uiState.value.selectedClipId
        }
        applyProjectChange(updated, selection)
    }

    fun deleteSelectedClip() {
        _uiState.value.selectedClipId?.let { deleteClip(it) }
    }

    fun updateTransform(transform: Transform) {
        val clipId = _uiState.value.selectedClipId ?: return
        val frame = _uiState.value.currentFrame
        val project = _uiState.value.project
        val updated = updateClip(project, clipId) { clip ->
            val updatedKeyframes = clip.keyframes.map { keyframe ->
                if (keyframe.frame == frame) {
                    keyframe.copy(value = transformValueFor(keyframe.parameterName, transform, keyframe.value))
                } else {
                    keyframe
                }
            }
            clip.copy(transform = transform, keyframes = updatedKeyframes)
        }
        applyProjectChange(updated)
    }

    fun addEffect(pluginId: String) {
        val clipId = _uiState.value.selectedClipId ?: return
        val manifest = pluginRegistry.getPlugin(pluginId) ?: return
        if (manifest.type != PluginType.ShaderEffect) return
        if (findClip(_uiState.value.project, clipId)?.effects?.any { it.id == pluginId } == true) return
        val effect = Effect(
            id = manifest.id,
            name = manifest.name,
            type = EffectType.Shader,
            parameters = manifest.parameters.mapNotNull { definition ->
                definition.default?.let { definition.key to it }
            }.toMap()
        )
        val updated = updateClip(_uiState.value.project, clipId) { clip ->
            clip.copy(effects = clip.effects + effect)
        }
        applyProjectChange(updated)
    }

    fun removeEffect(effectId: String) {
        val clipId = _uiState.value.selectedClipId ?: return
        val updated = updateClip(_uiState.value.project, clipId) { clip ->
            clip.copy(effects = clip.effects.filterNot { it.id == effectId })
        }
        applyProjectChange(updated)
    }

    fun toggleEffect(effectId: String) {
        val clipId = _uiState.value.selectedClipId ?: return
        val updated = updateClip(_uiState.value.project, clipId) { clip ->
            clip.copy(
                effects = clip.effects.map { effect ->
                    if (effect.id == effectId) effect.copy(isEnabled = !effect.isEnabled) else effect
                }
            )
        }
        applyProjectChange(updated)
    }

    fun reorderEffect(effectId: String, toIndex: Int) {
        val clipId = _uiState.value.selectedClipId ?: return
        val updated = updateClip(_uiState.value.project, clipId) { clip ->
            val fromIndex = clip.effects.indexOfFirst { it.id == effectId }
            if (fromIndex < 0) return@updateClip clip
            val target = toIndex.coerceIn(0, clip.effects.lastIndex)
            if (target == fromIndex) return@updateClip clip
            val effects = clip.effects.toMutableList()
            val moved = effects.removeAt(fromIndex)
            effects.add(target, moved)
            clip.copy(effects = effects)
        }
        applyProjectChange(updated)
    }

    fun updateEffectParameter(effectId: String, key: String, value: Float) {
        val clipId = _uiState.value.selectedClipId ?: return
        val definition = pluginRegistry.getPlugin(effectId)?.parameters?.firstOrNull { it.key == key }
        val clamped = definition?.let { clampParameter(it, value) } ?: value
        val updated = updateClip(_uiState.value.project, clipId) { clip ->
            clip.copy(
                effects = clip.effects.map { effect ->
                    if (effect.id == effectId) {
                        effect.copy(parameters = effect.parameters + (key to clamped))
                    } else {
                        effect
                    }
                }
            )
        }
        applyProjectChange(updated)
    }

    private fun clampParameter(definition: ParameterDefinition, value: Float): Float {
        val min = definition.min
        val max = definition.max
        return when {
            min != null && max != null -> value.coerceIn(min, max)
            min != null -> value.coerceAtLeast(min)
            max != null -> value.coerceAtMost(max)
            else -> value
        }
    }

    fun updateClipExpression(parameterName: String, expressionScript: String) {
        val clipId = _uiState.value.selectedClipId ?: return
        val trimmed = expressionScript.trim()
        val updated = updateClip(_uiState.value.project, clipId) { clip ->
            val remaining = clip.expressions.filterNot { it.parameterTarget == parameterName }
            val nextExpressions = if (trimmed.isEmpty()) {
                remaining
            } else {
                val existing = clip.expressions.firstOrNull { it.parameterTarget == parameterName }
                remaining + Expression(
                    parameterTarget = parameterName,
                    expression = trimmed,
                    isEnabled = existing?.isEnabled ?: true
                )
            }
            clip.copy(expressions = nextExpressions)
        }
        applyProjectChange(updated)
    }

    fun toggleTrackVisibility(trackId: String) {
        applyProjectChange(updateTrack(_uiState.value.project, trackId) { it.copy(isVisible = !it.isVisible) })
    }

    fun toggleTrackLock(trackId: String) {
        applyProjectChange(updateTrack(_uiState.value.project, trackId) { it.copy(isLocked = !it.isLocked) })
    }

    fun toggleTrackMute(trackId: String) {
        applyProjectChange(updateTrack(_uiState.value.project, trackId) { it.copy(isMuted = !it.isMuted) })
    }

    fun updateKeyframeHandles(
        parameterName: String,
        handleIn: BezierHandle,
        handleOut: BezierHandle
    ) {
        val clipId = _uiState.value.selectedClipId ?: return
        val frame = _uiState.value.currentFrame
        val project = _uiState.value.project
        val updated = updateClip(project, clipId) { clip ->
            val updatedKeyframes = clip.keyframes.map { keyframe ->
                if (keyframe.frame == frame && keyframe.parameterName == parameterName) {
                    keyframe.copy(
                        handleIn = handleIn,
                        handleOut = handleOut,
                        interpolationType = InterpolationType.Bezier
                    )
                } else {
                    keyframe
                }
            }
            clip.copy(keyframes = updatedKeyframes)
        }
        applyProjectChange(updated)
    }

    fun toggleKeyframe(
        parameterName: String,
        value: Float? = null,
        interpolationType: InterpolationType = InterpolationType.Linear
    ) {
        val clipId = _uiState.value.selectedClipId ?: return
        val project = _uiState.value.project
        val clip = findClip(project, clipId) ?: return
        val frame = _uiState.value.currentFrame
        val resolvedValue = value ?: parameterValue(
            KeyframeEvaluator.evaluateTransform(clip, frame),
            parameterName
        )
        val updated = ProjectMutations.toggleKeyframe(
            project = project,
            clipId = clipId,
            parameterName = parameterName,
            frame = frame,
            value = resolvedValue,
            interpolationType = interpolationType
        )
        applyProjectChange(updated)
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        val current = _uiState.value.project
        redoStack.addLast(current)
        trimStack(redoStack)
        setProject(previous)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = _uiState.value.project
        undoStack.addLast(current)
        trimStack(undoStack)
        setProject(next)
    }

    fun selectedClip(): Clip? {
        return _uiState.value.selectedClipId?.let { findClip(_uiState.value.project, it) }
    }

    override fun onCleared() {
        coroutineScope.cancel()
        playerController.release()
        super.onCleared()
    }

    private fun applyProjectChange(project: Project, selection: String? = _uiState.value.selectedClipId) {
        val current = _uiState.value.project
        if (project == current) return
        undoStack.addLast(current)
        trimStack(undoStack)
        redoStack.clear()
        repository.save(project)
        _uiState.value = buildState(project, selection, _uiState.value.currentFrame)
    }

    private fun setProject(project: Project) {
        repository.save(project)
        val selection = _uiState.value.selectedClipId?.takeIf { findClip(project, it) != null }
        _uiState.value = buildState(project, selection, _uiState.value.currentFrame)
    }

    private fun trimStack(stack: ArrayDeque<Project>) {
        while (stack.size > MAX_UNDO_STEPS) stack.removeFirst()
    }

    private fun updateCurrentFrame(frame: Long) {
        val project = _uiState.value.project
        val clamped = frame.coerceIn(0L, project.durationFrames.coerceAtLeast(0L))
        _uiState.value = _uiState.value.copy(
            currentFrame = clamped,
            evaluatedTransform = evaluateSelectedTransform(
                project,
                _uiState.value.selectedClipId,
                clamped
            ),
            activeKeyframeParameters = activeKeyframeParameters(
                project,
                _uiState.value.selectedClipId,
                clamped
            ),
            animatedParameters = animatedParameters(
                project,
                _uiState.value.selectedClipId
            )
        )
    }

    private fun buildState(project: Project, selection: String?, frame: Long): EditorUiState {
        val clamped = frame.coerceIn(0L, project.durationFrames.coerceAtLeast(0L))
        syncPreviewEffects(project, selection)
        return EditorUiState(
            project = project,
            selectedClipId = selection,
            currentFrame = clamped,
            isPlaying = playerController.isPlaying.value,
            playbackState = playerController.playbackState.value,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            evaluatedTransform = evaluateSelectedTransform(project, selection, clamped),
            activeKeyframeParameters = activeKeyframeParameters(project, selection, clamped),
            animatedParameters = animatedParameters(project, selection)
        )
    }

    private fun syncPreviewEffects(project: Project, selection: String?) {
        val effects = selection?.let { findClip(project, it) }?.effects.orEmpty()
        if (effects != lastPreviewEffects) {
            lastPreviewEffects = effects
            playerController.setVideoEffects(effects)
        }
    }

    private fun evaluateSelectedTransform(project: Project, selection: String?, frame: Long): Transform {
        val clip = selection?.let { findClip(project, it) } ?: return Transform.Default
        return KeyframeEvaluator.evaluateTransform(clip, frame)
    }

    private fun activeKeyframeParameters(project: Project, selection: String?, frame: Long): Set<String> {
        val clip = selection?.let { findClip(project, it) } ?: return emptySet()
        return clip.keyframes
            .filter { it.frame == frame }
            .map { it.parameterName }
            .toSet()
    }

    private fun animatedParameters(project: Project, selection: String?): Set<String> {
        val clip = selection?.let { findClip(project, it) } ?: return emptySet()
        return clip.keyframes.map { it.parameterName }.toSet()
    }

    private fun updateTrack(project: Project, trackId: String, transform: (Track) -> Track): Project {
        return project.copy(
            tracks = project.tracks.map { track ->
                if (track.id == trackId) transform(track) else track
            }
        )
    }

    private fun findClip(project: Project, clipId: String): Clip? {
        return project.tracks.asSequence().flatMap { it.clips.asSequence() }.firstOrNull { it.id == clipId }
    }

    private fun updateClip(project: Project, clipId: String, transform: (Clip) -> Clip): Project {
        return project.copy(
            tracks = project.tracks.map { track ->
                if (track.clips.any { it.id == clipId }) {
                    track.copy(
                        clips = track.clips.map { clip ->
                            if (clip.id == clipId) transform(clip) else clip
                        }
                    )
                } else {
                    track
                }
            }
        )
    }

    private fun parameterValue(transform: Transform, parameterName: String): Float {
        return when (parameterName) {
            KeyframeEvaluator.POSITION_X -> transform.positionX
            KeyframeEvaluator.POSITION_Y -> transform.positionY
            KeyframeEvaluator.SCALE_X -> transform.scaleX
            KeyframeEvaluator.SCALE_Y -> transform.scaleY
            KeyframeEvaluator.ROTATION -> transform.rotation
            KeyframeEvaluator.OPACITY -> transform.opacity
            else -> 0f
        }
    }

    private fun transformValueFor(parameterName: String, transform: Transform, fallback: Float): Float {
        return when (parameterName) {
            KeyframeEvaluator.POSITION_X -> transform.positionX
            KeyframeEvaluator.POSITION_Y -> transform.positionY
            KeyframeEvaluator.SCALE_X -> transform.scaleX
            KeyframeEvaluator.SCALE_Y -> transform.scaleY
            KeyframeEvaluator.ROTATION -> transform.rotation
            KeyframeEvaluator.OPACITY -> transform.opacity
            else -> fallback
        }
    }

    private fun deriveDisplayName(uri: String): String {
        return uri.substringAfterLast('/').ifBlank { "Imported media" }
    }

    companion object {
        const val MAX_UNDO_STEPS = 50

        fun defaultProject(): Project = Project(
            id = "project_default",
            name = "Untitled Project",
            width = 1920,
            height = 1080,
            fps = 30.0,
            durationFrames = 900L,
            tracks = emptyList()
        )
    }
}
