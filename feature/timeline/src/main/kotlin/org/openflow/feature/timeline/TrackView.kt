package org.openflow.feature.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorOnPrimary
import org.openflow.core.designsystem.ColorOnPrimaryContainer
import org.openflow.core.designsystem.ColorOnSecondaryContainer
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorOutline
import org.openflow.core.designsystem.ColorOutlineVariant
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorPrimaryContainer
import org.openflow.core.designsystem.ColorSecondaryContainer
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.ColorSurfaceContainerHigh
import org.openflow.core.designsystem.ColorSurfaceContainerLowest
import org.openflow.core.designsystem.IconButton48
import org.openflow.core.designsystem.OpenFlowTypography
import kotlin.math.abs
import kotlin.math.roundToInt

const val MinClipDurationSeconds = 0.1f

/**
 * Snaps a dragged clip start to the playhead or adjacent clip edges within a magnetic threshold.
 */
fun snapTimeSeconds(
    rawStartSeconds: Float,
    durationSeconds: Float,
    pixelsPerSecond: Float,
    playheadSeconds: Float? = null,
    otherClipEdgesSeconds: List<Float> = emptyList(),
    snapThresholdPx: Float = 12f
): Float {
    val pps = pixelsPerSecond.coerceAtLeast(0.001f)
    val thresholdSeconds = snapThresholdPx / pps
    var bestStart = rawStartSeconds
    var bestDistance = Float.MAX_VALUE

    fun consider(candidate: Float) {
        val distance = abs(rawStartSeconds - candidate)
        if (distance <= thresholdSeconds && distance < bestDistance) {
            bestStart = candidate
            bestDistance = distance
        }
    }

    if (playheadSeconds != null) {
        consider(playheadSeconds)
    }
    otherClipEdgesSeconds.forEach { edge ->
        consider(edge)
        consider(edge - durationSeconds)
    }
    return bestStart.coerceAtLeast(0f)
}

enum class TrackType {
    VIDEO,
    AUDIO
}

data class ClipItem(
    val id: String,
    val name: String,
    val startSeconds: Float,
    val durationSeconds: Float,
    val color: Color? = null
)

data class TrackState(
    val id: String,
    val title: String,
    val type: TrackType,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val isMuted: Boolean = false,
    val clips: List<ClipItem> = emptyList()
)

/**
 * TrackHeader: Track status icons (visibility, lock, mute) with guaranteed >= 48dp hitbox.
 */
@Composable
fun TrackHeader(
    track: TrackState,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (compact) {
        var showMenu by remember { mutableStateOf(false) }
        Column(
            modifier = modifier
                .width(CompactTrackHeaderWidth)
                .height(TrackHeaderHeight)
                .background(ColorSurfaceContainer)
                .border(width = 0.5.dp, color = ColorOutlineVariant)
        ) {
            Text(
                text = if (track.type == TrackType.AUDIO) "Audio" else "Video",
                style = OpenFlowTypography.labelMedium,
                color = ColorOnSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .padding(start = 8.dp, top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton48(
                    onClick = onToggleVisibility,
                    contentDescription = if (track.isVisible) "Hide track" else "Show track"
                ) {
                    Icon(
                        imageVector = if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (track.isVisible) ColorPrimary else ColorOutline
                    )
                }
                Box {
                    IconButton48(
                        onClick = { showMenu = true },
                        contentDescription = "Track options"
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = ColorOnSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = ColorSurfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (track.isMuted) "Unmute track" else "Mute track", style = OpenFlowTypography.bodyLarge) },
                            onClick = {
                                showMenu = false
                                onToggleMute()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        DropdownMenuItem(
                            text = { Text(if (track.isLocked) "Unlock track" else "Lock track", style = OpenFlowTypography.bodyLarge) },
                            onClick = {
                                showMenu = false
                                onToggleLock()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .width(TrackHeaderWidth)
            .height(TrackHeaderHeight)
            .background(ColorSurfaceContainer)
            .border(width = 0.5.dp, color = ColorOutlineVariant)
    ) {
        Text(
            text = track.title,
            style = OpenFlowTypography.labelMedium,
            color = ColorOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .padding(start = 10.dp, end = 6.dp, top = 4.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            IconButton48(
                onClick = onToggleVisibility,
                contentDescription = if (track.isVisible) "Hide track" else "Show track"
            ) {
                Icon(
                    imageVector = if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (track.isVisible) ColorOnSurface else ColorOnSurfaceVariant
                )
            }

            if (track.type == TrackType.AUDIO) {
                IconButton48(
                    onClick = onToggleMute,
                    contentDescription = if (track.isMuted) "Unmute track" else "Mute track"
                ) {
                    Icon(
                        imageVector = if (track.isMuted) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (track.isMuted) ColorOutline else ColorPrimary
                    )
                }
            }

            IconButton48(
                onClick = onToggleLock,
                contentDescription = if (track.isLocked) "Unlock track" else "Lock track"
            ) {
                Icon(
                    imageVector = if (track.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (track.isLocked) ColorPrimary else ColorOnSurfaceVariant
                )
            }
        }
    }
}

internal val TrackHeaderWidth = 160.dp
internal val CompactTrackHeaderWidth = 96.dp
internal val TrackHeaderHeight = 68.dp

/**
 * TrackLane: Horizontal strip hosting video/audio clip blocks.
 */
@Composable
fun TrackLane(
    track: TrackState,
    pixelsPerSecond: Float,
    selectedClipId: String?,
    onSelectClip: (String) -> Unit,
    modifier: Modifier = Modifier,
    playheadSeconds: Float = 0f,
    onMoveClip: (String, Float) -> Unit = { _, _ -> },
    onTrimClip: (String, Float, Float) -> Unit = { _, _, _ -> }
) {
    val density = LocalDensity.current
    val clipVerticalOffsetPx = with(density) { 6.dp.roundToPx() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TrackHeaderHeight)
            .background(ColorSurfaceContainerLowest)
            .border(width = 0.5.dp, color = ColorOutlineVariant.copy(alpha = 0.6f))
    ) {
        track.clips.forEach { clip ->
            val clipStartPx = clip.startSeconds * pixelsPerSecond
            val clipWidthPx = clip.durationSeconds * pixelsPerSecond
            val isSelected = clip.id == selectedClipId
            val otherClipEdges = track.clips
                .filter { it.id != clip.id }
                .flatMap { listOf(it.startSeconds, it.startSeconds + it.durationSeconds) }

            ClipView(
                clip = clip,
                isSelected = isSelected,
                trackType = track.type,
                pixelsPerSecond = pixelsPerSecond,
                playheadSeconds = playheadSeconds,
                otherClipEdges = otherClipEdges,
                isLocked = track.isLocked,
                onSelect = { onSelectClip(clip.id) },
                onMove = { newStart -> onMoveClip(clip.id, newStart) },
                onTrim = { newStart, newDuration -> onTrimClip(clip.id, newStart, newDuration) },
                modifier = Modifier
                    .offset { IntOffset(clipStartPx.roundToInt(), clipVerticalOffsetPx) }
                    .width((clipWidthPx / density.density).dp)
                    .height(56.dp)
                    .testTag("clip_${clip.id}")
                    .clickable { onSelectClip(clip.id) }
            )
        }
    }
}

@Composable
private fun ClipView(
    clip: ClipItem,
    isSelected: Boolean,
    trackType: TrackType,
    pixelsPerSecond: Float,
    playheadSeconds: Float,
    otherClipEdges: List<Float>,
    isLocked: Boolean,
    onSelect: () -> Unit,
    onMove: (Float) -> Unit,
    onTrim: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultBg = if (trackType == TrackType.VIDEO) {
        ColorSurfaceContainerHigh
    } else {
        ColorSurfaceContainer
    }
    val background = when {
        clip.color != null -> clip.color
        isSelected && trackType == TrackType.VIDEO -> ColorPrimaryContainer
        isSelected -> ColorSecondaryContainer
        else -> defaultBg
    }
    val contentColor = when {
        isSelected && trackType == TrackType.VIDEO -> ColorOnPrimaryContainer
        isSelected -> ColorOnSecondaryContainer
        else -> ColorOnSurface
    }
    val borderColor = if (isSelected) ColorPrimary else ColorOutlineVariant

    val currentClip by rememberUpdatedState(clip)
    val currentPixelsPerSecond by rememberUpdatedState(pixelsPerSecond)
    val currentPlayhead by rememberUpdatedState(playheadSeconds)
    val currentEdges by rememberUpdatedState(otherClipEdges)
    val currentLocked by rememberUpdatedState(isLocked)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnTrim by rememberUpdatedState(onTrim)

    var moveBaseStart by remember { mutableFloatStateOf(0f) }
    var moveAccumPx by remember { mutableFloatStateOf(0f) }
    var trimBaseStart by remember { mutableFloatStateOf(0f) }
    var trimBaseDuration by remember { mutableFloatStateOf(0f) }
    var trimAccumPx by remember { mutableFloatStateOf(0f) }
    var trimLeftMode by remember { mutableStateOf(true) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        if (!currentLocked) {
                            moveBaseStart = currentClip.startSeconds
                            moveAccumPx = 0f
                            currentOnSelect()
                        }
                    },
                    onDragEnd = { moveAccumPx = 0f },
                    onDragCancel = { moveAccumPx = 0f },
                    onDrag = { change, dragAmount ->
                        if (!currentLocked) {
                            change.consume()
                            moveAccumPx += dragAmount.x
                            val pps = currentPixelsPerSecond.coerceAtLeast(0.001f)
                            val rawStart = moveBaseStart + moveAccumPx / pps
                            val snappedStart = snapTimeSeconds(
                                rawStartSeconds = rawStart,
                                durationSeconds = currentClip.durationSeconds,
                                pixelsPerSecond = pps,
                                playheadSeconds = currentPlayhead,
                                otherClipEdgesSeconds = currentEdges
                            )
                            currentOnMove(snappedStart)
                        }
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(
                start = if (isSelected) 20.dp else 9.dp,
                end = if (isSelected) 20.dp else 9.dp
            )
        ) {
            Icon(
                imageVector = if (trackType == TrackType.VIDEO) Icons.Default.Movie else Icons.Default.MusicNote,
                contentDescription = null,
                tint = if (isSelected) ColorPrimary else ColorOnSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = clip.name,
                style = OpenFlowTypography.bodySmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isSelected) {
            TrimHandle(
                tag = "trim_left_${clip.id}",
                alignment = Alignment.CenterStart,
                onDragStart = {
                    if (!currentLocked) {
                        trimBaseStart = currentClip.startSeconds
                        trimBaseDuration = currentClip.durationSeconds
                        trimAccumPx = 0f
                        trimLeftMode = true
                    }
                },
                onDragEnd = { trimAccumPx = 0f },
                onDrag = { dx ->
                    if (!currentLocked) {
                        trimAccumPx += dx
                        val pps = currentPixelsPerSecond.coerceAtLeast(0.001f)
                        val deltaSeconds = trimAccumPx / pps
                        if (trimLeftMode) {
                            val end = trimBaseStart + trimBaseDuration
                            val maxStart = (end - MinClipDurationSeconds).coerceAtLeast(0f)
                            val newStart = (trimBaseStart + deltaSeconds).coerceIn(0f, maxStart)
                            val newDuration = (end - newStart).coerceAtLeast(MinClipDurationSeconds)
                            currentOnTrim(newStart, newDuration)
                        } else {
                            val newDuration = (trimBaseDuration + deltaSeconds)
                                .coerceAtLeast(MinClipDurationSeconds)
                            currentOnTrim(trimBaseStart, newDuration)
                        }
                    }
                }
            )
            TrimHandle(
                tag = "trim_right_${clip.id}",
                alignment = Alignment.CenterEnd,
                onDragStart = {
                    if (!currentLocked) {
                        trimBaseStart = currentClip.startSeconds
                        trimBaseDuration = currentClip.durationSeconds
                        trimAccumPx = 0f
                        trimLeftMode = false
                    }
                },
                onDragEnd = { trimAccumPx = 0f },
                onDrag = { dx ->
                    if (!currentLocked) {
                        trimAccumPx += dx
                        val pps = currentPixelsPerSecond.coerceAtLeast(0.001f)
                        val deltaSeconds = trimAccumPx / pps
                        val newDuration = (trimBaseDuration + deltaSeconds)
                            .coerceAtLeast(MinClipDurationSeconds)
                        currentOnTrim(trimBaseStart, newDuration)
                    }
                }
            )
        }
    }
}

@Composable
private fun BoxScope.TrimHandle(
    tag: String,
    alignment: Alignment,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Float) -> Unit
) {
    var isDragging by remember { mutableStateOf(false) }
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDrag by rememberUpdatedState(onDrag)

    Box(
        modifier = Modifier
            .align(alignment)
            .width(48.dp)
            .fillMaxHeight()
            .testTag(tag)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        isDragging = true
                        currentOnDragStart()
                    },
                    onDragEnd = {
                        isDragging = false
                        currentOnDragEnd()
                    },
                    onDragCancel = {
                        isDragging = false
                        currentOnDragEnd()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.x)
                    }
                )
            },
        contentAlignment = if (alignment == Alignment.CenterStart) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(10.dp)
                .padding(vertical = 10.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isDragging) ColorPrimary else ColorPrimary.copy(alpha = 0.85f))
        )
    }
}

@Composable
fun TimelineEmptyState(
    onImportMediaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ColorSurfaceContainerLowest)
    ) {
        // Subtle ruler + playhead backdrop echoing the populated timeline.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rulerBottom = 36.dp.toPx()
            drawLine(
                color = ColorOutlineVariant,
                start = Offset(0f, rulerBottom),
                end = Offset(size.width, rulerBottom),
                strokeWidth = 1.dp.toPx()
            )
            var tick = 0
            var x = 0f
            val step = 14.dp.toPx()
            while (x <= size.width) {
                val tickHeight = if (tick % 4 == 0) 22.dp.toPx() else 10.dp.toPx()
                drawLine(
                    color = ColorOutlineVariant.copy(alpha = 0.7f),
                    start = Offset(x, rulerBottom - tickHeight),
                    end = Offset(x, rulerBottom),
                    strokeWidth = 1.dp.toPx()
                )
                tick += 1
                x += step
            }
            val playheadX = 24.dp.toPx()
            drawLine(
                color = ColorPrimary,
                start = Offset(playheadX, rulerBottom),
                end = Offset(playheadX, size.height),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
        ) {
            Text(
                text = "No tracks yet",
                style = OpenFlowTypography.titleMedium,
                color = ColorOnSurface
            )
            Text(
                text = "Import media to place your first clip on the timeline.",
                style = OpenFlowTypography.bodySmall,
                color = ColorOnSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onImportMediaClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ColorPrimary,
                    contentColor = ColorOnPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "+ Import Media",
                    style = OpenFlowTypography.labelLarge
                )
            }
        }
    }
}
