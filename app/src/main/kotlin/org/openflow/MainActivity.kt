package org.openflow

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorSurface
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.ColorSurfaceContainerLowest
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.OpenFlowTheme
import org.openflow.core.designsystem.OpenFlowTypography
import org.openflow.core.model.BezierHandle
import org.openflow.core.model.Clip
import org.openflow.core.model.Keyframe
import org.openflow.core.model.Transform
import org.openflow.editor.InspectorPanel
import org.openflow.editor.ProjectEditorViewModel
import org.openflow.editor.ProjectRepository
import org.openflow.editor.TopEditorBar
import org.openflow.engine.media.createPlayerController
import org.openflow.feature.curve_editor.BezierCurve
import org.openflow.feature.curve_editor.BezierCurveCanvas
import org.openflow.feature.expression_editor.ExpressionEditorSheet
import org.openflow.feature.export.ExportSheet
import org.openflow.feature.export.Media3ExportEngine
import org.openflow.feature.preview.AspectRatioPreset
import org.openflow.feature.preview.PreviewViewport
import org.openflow.feature.preview.TransformBoxState
import org.openflow.feature.preview.TransportControls
import org.openflow.feature.timeline.ClipItem
import org.openflow.feature.timeline.TimelineView
import org.openflow.feature.timeline.TrackState
import java.util.Locale
import kotlin.math.roundToLong
import org.openflow.feature.timeline.TrackType as TimelineTrackType

class MainActivity : ComponentActivity() {

    private val editorViewModel: ProjectEditorViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ProjectEditorViewModel(
                    repository = ProjectRepository.forFilesDir(applicationContext.filesDir),
                    playerController = createPlayerController(applicationContext)
                ) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenFlowTheme {
                val context = LocalContext.current
                val uiState by editorViewModel.uiState.collectAsState()
                var showHome by rememberSaveable { mutableStateOf(true) }
                var projects by remember { mutableStateOf(editorViewModel.listProjects()) }
                val refreshProjects = { projects = editorViewModel.listProjects() }

                val videoPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        importMediaFromUri(
                            context = context,
                            uri = uri,
                            type = org.openflow.core.model.TrackType.Video,
                            fps = uiState.project.fps,
                            viewModel = editorViewModel
                        )
                    }
                }
                val audioPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        importMediaFromUri(
                            context = context,
                            uri = uri,
                            type = org.openflow.core.model.TrackType.Audio,
                            fps = uiState.project.fps,
                            viewModel = editorViewModel
                        )
                    }
                }

                if (showHome) {
                    ProjectHomeScreen(
                        projects = projects,
                        onCreateProject = { name, preset ->
                            editorViewModel.createProject(
                                name = name,
                                width = preset.defaultWidth,
                                height = preset.defaultHeight
                            )
                            refreshProjects()
                            showHome = false
                        },
                        onOpenProject = { projectId ->
                            if (editorViewModel.openProject(projectId)) {
                                showHome = false
                            }
                        },
                        onDeleteProject = { projectId ->
                            editorViewModel.deleteProject(projectId)
                            refreshProjects()
                        }
                    )
                } else {
                    OpenFlowEditingShell(
                        viewModel = editorViewModel,
                        onBack = {
                            editorViewModel.pause()
                            refreshProjects()
                            showHome = true
                        },
                        onImportVideo = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onImportAudio = { audioPicker.launch(arrayOf("audio/*")) },
                        onExport = { /* Export sheet is handled by the editor shell. */ }
                    )
                }
            }
        }
    }
}

enum class BottomPanelTab {
    TIMELINE,
    CURVE_EDITOR,
    INSPECTOR
}

@Composable
fun OpenFlowEditingShell(
    viewModel: ProjectEditorViewModel,
    onBack: () -> Unit = {},
    onImportVideo: () -> Unit = {},
    onImportAudio: () -> Unit = {},
    onExport: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val project = state.project
    val fps = project.fps.coerceAtLeast(1.0)
    val totalDurationSeconds = (project.durationFrames / fps).toFloat().coerceAtLeast(0.1f)
    val aspectRatioLabel = AspectRatioPreset.labelFor(project.width, project.height)
    val projectAspectRatio = project.width.toFloat() / project.height.coerceAtLeast(1).toFloat()

    var showAspectPicker by remember { mutableStateOf(false) }
    var transformBoxState by remember { mutableStateOf(TransformBoxState()) }
    var selectedTab by remember { mutableStateOf(BottomPanelTab.TIMELINE) }
    var editingExpressionParameter by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val exportEngine = remember { Media3ExportEngine(context) }
    val exportProgress by exportEngine.progress.collectAsState()
    var showExportSheet by remember { mutableStateOf(false) }
    val exportFreeBytes = remember(showExportSheet) {
        if (!showExportSheet) {
            0L
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(0L)
        }
    }

    val timelineTracks = remember(project.tracks, fps) {
        project.tracks.sortedBy { it.zIndex }.map { track ->
            TrackState(
                id = track.id,
                title = track.name,
                type = if (track.type == org.openflow.core.model.TrackType.Audio) {
                    TimelineTrackType.AUDIO
                } else {
                    TimelineTrackType.VIDEO
                },
                isVisible = track.isVisible,
                isLocked = track.isLocked,
                isMuted = track.isMuted,
                clips = track.clips.map { clip ->
                    ClipItem(
                        id = clip.id,
                        name = clip.displayName(),
                        startSeconds = (clip.startFrame / fps).toFloat(),
                        durationSeconds = (clip.durationFrames / fps).toFloat()
                    )
                }
            )
        }
    }

    val activeKeyframe = remember(project, state.selectedClipId, state.currentFrame) {
        selectedClip(project, state.selectedClipId)
            ?.keyframes
            ?.firstOrNull { it.frame == state.currentFrame }
    }
    val activeCurve = activeKeyframe?.toBezierCurve() ?: BezierCurve.EaseInOut
    val selectedClipEffects = remember(project, state.selectedClipId) {
        selectedClip(project, state.selectedClipId)?.effects ?: emptyList()
    }
    val selectedClipName = remember(project, state.selectedClipId) {
        selectedClip(project, state.selectedClipId)?.displayName()
    }
    val selectedClipExpressions = remember(project, state.selectedClipId) {
        selectedClip(project, state.selectedClipId)?.expressions ?: emptyList()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ColorSurface
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TopEditorBar(
                projectName = project.name,
                aspectRatioLabel = aspectRatioLabel,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                canSplit = viewModel.canSplitSelectedClip(),
                canDelete = state.selectedClipId != null,
                onBack = onBack,
                onAspectRatioClick = { showAspectPicker = true },
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onImportVideo = onImportVideo,
                onImportAudio = onImportAudio,
                onSplit = { viewModel.splitSelectedClip() },
                onDelete = viewModel::deleteSelectedClip,
                onExport = {
                    onExport()
                    exportEngine.reset()
                    showExportSheet = true
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ColorSurfaceContainerLowest)
            ) {
                PreviewViewport(
                    aspectRatio = projectAspectRatio,
                    showSafeGuides = false,
                    showTransformBox = false,
                    transformState = transformBoxState,
                    onTransformChange = { transformBoxState = it },
                    modifier = Modifier.fillMaxSize(),
                    videoContent = {
                        PreviewVideoContent(
                            transform = state.evaluatedTransform,
                            viewModel = viewModel
                        )
                    }
                )
            }

            TransportControls(
                isPlaying = state.isPlaying,
                currentFrame = state.currentFrame,
                fps = fps,
                onPlayPauseToggle = viewModel::togglePlayPause,
                onStepPreviousFrame = { viewModel.stepFrame(-1L) },
                onStepNextFrame = { viewModel.stepFrame(1L) },
                onJumpToStart = { viewModel.seekToFrame(0L) },
                onJumpToEnd = { viewModel.seekToFrame(project.durationFrames) }
            )

            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = ColorSurfaceContainer,
                contentColor = ColorPrimary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
                        color = ColorPrimary
                    )
                },
                modifier = Modifier.height(48.dp)
            ) {
                BottomPanelTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label(), style = OpenFlowTypography.labelLarge) },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    BottomPanelTab.TIMELINE -> Icons.Default.ViewTimeline
                                    BottomPanelTab.CURVE_EDITOR -> Icons.Default.AutoGraph
                                    BottomPanelTab.INSPECTOR -> Icons.Default.Tune
                                },
                                contentDescription = null
                            )
                        },
                        selectedContentColor = ColorPrimary,
                        unselectedContentColor = ColorOnSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                when (selectedTab) {
                    BottomPanelTab.TIMELINE -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            TimelineQuickBar(
                                selectedClipName = selectedClipName,
                                canSplit = viewModel.canSplitSelectedClip(),
                                canDelete = state.selectedClipId != null,
                                onSplit = { viewModel.splitSelectedClip() },
                                onDelete = viewModel::deleteSelectedClip
                            )
                            TimelineView(
                                tracks = timelineTracks,
                                currentTimeSeconds = (state.currentFrame / fps).toFloat(),
                                totalDurationSeconds = totalDurationSeconds,
                                onSeekSeconds = { seconds ->
                                    viewModel.seekToFrame((seconds * fps).roundToLong())
                                },
                                fps = fps,
                                selectedClipId = state.selectedClipId,
                                onSelectClip = viewModel::selectClip,
                                onToggleVisibility = viewModel::toggleTrackVisibility,
                                onToggleLock = viewModel::toggleTrackLock,
                                onToggleMute = viewModel::toggleTrackMute,
                                onMoveClip = { clipId, startSeconds ->
                                    viewModel.moveClip(clipId, (startSeconds * fps).roundToLong())
                                },
                                onTrimClip = { clipId, startSeconds, durationSeconds ->
                                    viewModel.trimClip(
                                        clipId = clipId,
                                        newStartFrame = (startSeconds * fps).roundToLong().coerceAtLeast(0L),
                                        newDurationFrames = (durationSeconds * fps).roundToLong().coerceAtLeast(1L)
                                    )
                                },
                                onImportMediaClick = onImportVideo,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    BottomPanelTab.CURVE_EDITOR -> {
                        BezierCurveCanvas(
                            curve = activeCurve,
                            onCurveChange = { curve ->
                                if (activeKeyframe != null) {
                                    viewModel.updateKeyframeHandles(
                                        parameterName = activeKeyframe.parameterName,
                                        handleIn = BezierHandle(curve.p2x, curve.p2y),
                                        handleOut = BezierHandle(curve.p1x, curve.p1y)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    BottomPanelTab.INSPECTOR -> {
                        InspectorPanel(
                            transform = state.evaluatedTransform,
                            onTransformChange = viewModel::updateTransform,
                            activeKeyframeParameters = state.activeKeyframeParameters,
                            animatedParameters = state.animatedParameters,
                            hasSelectedClip = state.selectedClipId != null,
                            onToggleKeyframe = { parameterName ->
                                viewModel.toggleKeyframe(parameterName)
                            },
                            availableEffects = viewModel.availableEffects,
                            effects = selectedClipEffects,
                            onAddEffect = viewModel::addEffect,
                            onToggleEffect = viewModel::toggleEffect,
                            onRemoveEffect = viewModel::removeEffect,
                            onReorderEffect = viewModel::reorderEffect,
                            onEffectParameterChange = viewModel::updateEffectParameter,
                            parameterExpressions = selectedClipExpressions
                                .map { it.parameterTarget }
                                .toSet(),
                            onEditExpression = { parameter ->
                                editingExpressionParameter = parameter
                            }
                        )
                    }
                }
            }
        }

        if (showAspectPicker) {
            AspectRatioPickerDialog(
                width = project.width,
                height = project.height,
                onDismiss = { showAspectPicker = false },
                onSelect = { preset ->
                    viewModel.updateProjectAspect(preset.defaultWidth, preset.defaultHeight)
                    showAspectPicker = false
                }
            )
        }

        val editingParameter = editingExpressionParameter
        if (editingParameter != null) {
            val initialExpression = selectedClipExpressions
                .firstOrNull { it.parameterTarget == editingParameter }
                ?.expression
                ?: ""
            Dialog(
                onDismissRequest = { editingExpressionParameter = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ExpressionEditorSheet(
                        parameterName = editingParameter,
                        initialExpression = initialExpression,
                        onApply = { expression ->
                            viewModel.updateClipExpression(editingParameter, expression)
                            editingExpressionParameter = null
                        },
                        onDismiss = { editingExpressionParameter = null }
                    )
                }
            }
        }

        if (showExportSheet) {
            Dialog(
                onDismissRequest = {
                    if (!exportProgress.isExporting) {
                        showExportSheet = false
                        exportEngine.reset()
                    }
                },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ExportSheet(
                        durationSeconds = totalDurationSeconds.toDouble(),
                        freeBytes = exportFreeBytes,
                        progress = exportProgress,
                        onStartExport = { config -> exportEngine.start(project, config) },
                        onCancelExport = { exportEngine.cancel() },
                        onDismiss = {
                            showExportSheet = false
                            exportEngine.reset()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineQuickBar(
    selectedClipName: String?,
    canSplit: Boolean,
    canDelete: Boolean,
    onSplit: () -> Unit,
    onDelete: () -> Unit
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(ColorSurfaceContainerLowest)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = selectedClipName ?: "Select a clip to edit",
            style = OpenFlowTypography.bodySmall,
            color = ColorOnSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onSplit,
            enabled = canSplit,
            modifier = Modifier
                .height(48.dp)
                .testTag("timeline_split")
        ) {
            Text("Split", style = OpenFlowTypography.labelLarge)
        }
        TextButton(
            onClick = onDelete,
            enabled = canDelete,
            modifier = Modifier
                .height(48.dp)
                .testTag("timeline_delete")
        ) {
            Text("Delete", style = OpenFlowTypography.labelLarge)
        }
    }
}

@Composable
private fun PreviewVideoContent(
    transform: Transform,
    viewModel: ProjectEditorViewModel
) {
    val description = String.format(
        Locale.US,
        "rotation=%.2f;scale=%.2f;opacity=%.2f",
        transform.rotation,
        transform.scaleX,
        transform.opacity
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("preview_video_content")
            .semantics { stateDescription = description }
            .graphicsLayer {
                translationX = transform.positionX
                translationY = transform.positionY
                scaleX = transform.scaleX
                scaleY = transform.scaleY
                rotationZ = transform.rotation
                alpha = transform.opacity
            }
    ) {
        if (viewModel.hasVideoSurface) {
            AndroidView(
                factory = { context ->
                    SurfaceView(context).also { viewModel.bindVideoSurfaceView(it) }
                },
                update = { surfaceView ->
                    viewModel.bindVideoSurfaceView(surfaceView)
                },
                modifier = Modifier.fillMaxSize()
            )
            DisposableEffect(viewModel) {
                onDispose { viewModel.bindVideoSurfaceView(null) }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ColorSurfaceContainerLowest)
            )
        }
    }
}

private fun BottomPanelTab.label(): String = when (this) {
    BottomPanelTab.TIMELINE -> "Timeline"
    BottomPanelTab.CURVE_EDITOR -> "Curves"
    BottomPanelTab.INSPECTOR -> "Inspector"
}

private fun selectedClip(project: org.openflow.core.model.Project, clipId: String?): Clip? {
    if (clipId == null) return null
    return project.tracks.asSequence()
        .flatMap { it.clips.asSequence() }
        .firstOrNull { it.id == clipId }
}

private fun Clip.displayName(): String {
    return sourceUri?.substringAfterLast('/')?.substringBefore('?')?.ifBlank { id } ?: id
}

private fun Keyframe.toBezierCurve(): BezierCurve {
    val out = handleOut
    val incoming = handleIn
    return BezierCurve(
        p1x = out?.x ?: 0.33f,
        p1y = out?.y ?: 0f,
        p2x = incoming?.x ?: 0.67f,
        p2y = incoming?.y ?: 1f
    )
}

private fun importMediaFromUri(
    context: Context,
    uri: Uri,
    type: org.openflow.core.model.TrackType,
    fps: Double,
    viewModel: ProjectEditorViewModel
) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }
    val durationMs = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)
    val safeFps = fps.coerceAtLeast(1.0)
    val durationFrames = if (durationMs > 0L) {
        ((durationMs / 1000.0) * safeFps).toLong().coerceAtLeast(1L)
    } else {
        (safeFps * 5.0).toLong().coerceAtLeast(1L)
    }
    val displayName = queryDisplayName(context.contentResolver, uri)
        ?: uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
        ?: "Imported media"
    viewModel.importMedia(uri.toString(), displayName, durationFrames, type)
}

private fun queryDisplayName(contentResolver: ContentResolver, uri: Uri): String? {
    return runCatching {
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull()
}
