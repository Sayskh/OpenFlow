package org.openflow.feature.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorSurfaceContainerLowest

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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ColorSurfaceContainerLowest)
    ) {
        // Sticky Track Headers Column
        Column(
            modifier = Modifier.width(TrackHeaderWidth)
        ) {
            // Header spacer aligning with TimelineRuler
            Box(
                modifier = Modifier
                    .width(TrackHeaderWidth)
                    .height(TimelineRulerHeight)
            )

            // Track Header List
            tracks.forEach { track ->
                TrackHeader(
                    track = track,
                    onToggleVisibility = { onToggleVisibility(track.id) },
                    onToggleLock = { onToggleLock(track.id) },
                    onToggleMute = { onToggleMute(track.id) }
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

                // Playhead Needle
                val playheadPx = currentTimeSeconds * pixelsPerSecond
                Playhead(
                    positionPx = playheadPx,
                    onScrub = { deltaPx ->
                        val pps = currentPixelsPerSecondState.coerceAtLeast(0.001f)
                        val newTime = (currentTimeSecondsState + (deltaPx / pps))
                            .coerceIn(0f, currentTotalDurationState)
                        currentOnSeekSeconds(newTime)
                    }
                )
            }
        }
    }
}
