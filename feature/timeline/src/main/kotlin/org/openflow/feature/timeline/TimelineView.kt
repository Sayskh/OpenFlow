package org.openflow.feature.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorOnPrimary
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorSurfaceContainerLowest
import org.openflow.core.designsystem.OpenFlowTypography
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Multi-track horizontal scrollable timeline with pinch-to-zoom horizontal scaling.
 */
@Composable
fun TimelineView(
    tracks: List<TrackState>,
    currentTimeSeconds: Float,
    totalDurationSeconds: Float,
    onSeekSeconds: (Float) -> Unit,
    modifier: Modifier = Modifier,
    fps: Double = 30.0,
    selectedClipId: String? = null,
    onSelectClip: (String) -> Unit = {},
    onToggleVisibility: (String) -> Unit = {},
    onToggleLock: (String) -> Unit = {},
    onToggleMute: (String) -> Unit = {},
    onMoveClip: (String, Float) -> Unit = { _, _ -> },
    onTrimClip: (String, Float, Float) -> Unit = { _, _, _ -> },
    onImportMediaClick: () -> Unit = {}
) {
    // Zoom factor: 20 dp to 480 dp per second
    var pixelsPerSecond by remember { mutableFloatStateOf(80f) }
    val minPxPerSec = 20f
    val maxPxPerSec = 480f

    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val timelineWidthDp = ((totalDurationSeconds * pixelsPerSecond) / density.density).coerceAtLeast(800f).dp
    val currentTimeSecondsState by rememberUpdatedState(currentTimeSeconds)
    val currentPixelsPerSecondState by rememberUpdatedState(pixelsPerSecond)
    val currentTotalDurationState by rememberUpdatedState(totalDurationSeconds)
    val currentOnSeekSeconds by rememberUpdatedState(onSeekSeconds)

    if (tracks.isEmpty()) {
        TimelineEmptyState(
            onImportMediaClick = onImportMediaClick,
            modifier = modifier.fillMaxWidth()
        )
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(ColorSurfaceContainerLowest)
    ) {
    val compactHeader = maxWidth < 480.dp
    val headerWidth = if (compactHeader) CompactTrackHeaderWidth else TrackHeaderWidth
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(ColorSurfaceContainerLowest)
    ) {
        // Sticky Track Headers Column
        Column(
            modifier = Modifier.width(headerWidth)
        ) {
            // Header spacer aligning with TimelineRuler
            Box(
                modifier = Modifier
                    .width(headerWidth)
                    .height(TimelineRulerHeight)
            )

            // Track Header List
            tracks.forEach { track ->
                TrackHeader(
                    track = track,
                    onToggleVisibility = { onToggleVisibility(track.id) },
                    onToggleLock = { onToggleLock(track.id) },
                    onToggleMute = { onToggleMute(track.id) },
                    compact = compactHeader
                )
            }
        }

        // Scrollable & Pinchable Canvas Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("timeline_canvas")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f && zoom > 0f) {
                                    pixelsPerSecond = (pixelsPerSecond * zoom)
                                        .coerceIn(minPxPerSec, maxPxPerSec)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(timelineWidthDp)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Ruler
                    TimelineRuler(
                        totalDurationSeconds = totalDurationSeconds,
                        pixelsPerSecond = pixelsPerSecond,
                        scrollOffsetPx = scrollState.value.toFloat(),
                        fps = fps,
                        onSeekSeconds = onSeekSeconds
                    )

                    // Track Lanes
                    tracks.forEach { track ->
                        TrackLane(
                            track = track,
                            pixelsPerSecond = pixelsPerSecond,
                            selectedClipId = selectedClipId,
                            onSelectClip = onSelectClip,
                            playheadSeconds = currentTimeSeconds,
                            onMoveClip = onMoveClip,
                            onTrimClip = onTrimClip
                        )
                    }
                }

                // Playhead Needle + compact time pill
                val playheadPx = currentTimeSeconds * pixelsPerSecond
                val badgeWidthPx = with(density) { 68.dp.toPx() }
                val badgeTopPx = with(density) { 2.dp.toPx() }
                val badgeX = (playheadPx - badgeWidthPx / 2f).roundToInt().coerceAtLeast(0)
                Playhead(
                    positionPx = playheadPx,
                    onScrub = { deltaPx ->
                        val pps = currentPixelsPerSecondState.coerceAtLeast(0.001f)
                        val newTime = (currentTimeSecondsState + (deltaPx / pps))
                            .coerceIn(0f, currentTotalDurationState)
                        currentOnSeekSeconds(newTime)
                    }
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(badgeX, badgeTopPx.roundToInt()) }
                        .width(68.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ColorPrimary)
                        .testTag("playhead_time"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatPlayheadTime(currentTimeSeconds, fps),
                        style = OpenFlowTypography.labelMedium,
                        color = ColorOnPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
    }
}

private fun formatPlayheadTime(seconds: Float, fps: Double): String {
    val fpsInt = fps.roundToLong().coerceAtLeast(1L)
    val totalFrames = (seconds.toDouble() * fps).roundToLong().coerceAtLeast(0L)
    val totalSeconds = totalFrames / fpsInt
    val frames = totalFrames % fpsInt
    return String.format(
        Locale.US,
        "%02d:%02d:%02d",
        totalSeconds / 60,
        totalSeconds % 60,
        frames
    )
}
