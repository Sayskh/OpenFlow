package org.openflow.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorError
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorOutlineVariant
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorSurface
import org.openflow.core.designsystem.ColorSurfaceContainerHigh
import kotlin.math.roundToInt

@Composable
fun ExportSheet(
    durationSeconds: Double,
    freeBytes: Long,
    onStartExport: (ExportConfig) -> Unit,
    onCancelExport: () -> Unit,
    modifier: Modifier = Modifier,
    progress: ExportProgress = ExportProgress(),
    onDismiss: () -> Unit = {}
) {
    var resolution by remember { mutableStateOf(ExportResolution.P1080) }
    var fps by remember { mutableStateOf(ExportFps.FPS_30) }
    var codec by remember { mutableStateOf(ExportCodec.H264) }
    var bitrateMbps by remember { mutableIntStateOf(ExportConfig().bitrateMbps) }

    val config = ExportConfig(
        resolution = resolution,
        fps = fps,
        codec = codec,
        bitrateMbps = bitrateMbps
    )
    val estimatedBytes = config.estimateBytes(durationSeconds)
    val hasStorage = ExportConfig.hasSufficientStorage(freeBytes, estimatedBytes)

    Surface(
        modifier = modifier.testTag("export_sheet"),
        color = ColorSurface,
        contentColor = ColorOnSurface,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Export Video",
                fontWeight = FontWeight.Bold,
                color = ColorOnSurface
            )
            OptionRow(
                label = "Resolution",
                options = ExportResolution.entries,
                selected = resolution,
                optionLabel = { it.label },
                onSelect = { resolution = it }
            )
            OptionRow(
                label = "Frame rate",
                options = ExportFps.entries,
                selected = fps,
                optionLabel = { it.label },
                onSelect = { fps = it }
            )
            OptionRow(
                label = "Codec",
                options = ExportCodec.entries,
                selected = codec,
                optionLabel = { it.label },
                onSelect = { codec = it }
            )
            Text(
                text = "Bitrate: $bitrateMbps Mbps",
                color = ColorOnSurface
            )
            BitrateSlider(
                bitrateMbps = bitrateMbps,
                onBitrateChange = { bitrateMbps = it }
            )
            Text(
                text = "Estimated size: ${formatBytes(estimatedBytes)}",
                color = ColorOnSurfaceVariant
            )
            if (!hasStorage) {
                Text(
                    text = "Not enough free storage for this export. Free up space or lower the bitrate/resolution.",
                    color = ColorError,
                    modifier = Modifier.testTag("export_storage_warning")
                )
            }
            if (progress.isExporting) {
                LinearProgressIndicator(
                    progress = { progress.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_progress")
                )
                Text(
                    text = "Exporting: ${(progress.progress * 100).roundToInt()}%",
                    color = ColorOnSurfaceVariant
                )
            }
            progress.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = ColorError,
                    modifier = Modifier.testTag("export_error")
                )
            }
            progress.outputPath?.let { path ->
                Text(
                    text = "Exported to: $path",
                    color = ColorOnSurface,
                    modifier = Modifier.testTag("export_output")
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (progress.outputPath != null) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("export_close")
                    ) {
                        Text("Close")
                    }
                } else if (progress.isExporting) {
                    Button(
                        onClick = onCancelExport,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("export_cancel")
                    ) {
                        Text("Cancel Export")
                    }
                } else {
                    Button(
                        onClick = { onStartExport(config) },
                        enabled = hasStorage,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("export_start")
                    ) {
                        Text("Start Export")
                    }
                }
            }
        }
    }
}

@Composable
private fun BitrateSlider(
    bitrateMbps: Int,
    onBitrateChange: (Int) -> Unit
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val latestBitrate by rememberUpdatedState(bitrateMbps)
    val fraction = ((bitrateMbps - 1) / 49f).coerceIn(0.02f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val delta = dragAmount.x / widthPx * 49f
                    onBitrateChange((latestBitrate + delta).roundToInt().coerceIn(1, 50))
                }
            }
            .testTag("export_bitrate_slider"),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(ColorOutlineVariant, RoundedCornerShape(2.dp))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .background(ColorPrimary, RoundedCornerShape(2.dp))
        )
        Box(
            modifier = Modifier.fillMaxWidth(fraction),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(ColorPrimary, CircleShape)
            )
        }
    }
}

@Composable
private fun <T> OptionRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = ColorOnSurfaceVariant,
            modifier = Modifier.width(84.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val isSelected = option == selected
                TextButton(
                    onClick = { onSelect(option) },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .background(
                            color = if (isSelected) ColorPrimary.copy(alpha = 0.18f) else ColorSurfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        )
                ) {
                    Text(
                        text = optionLabel(option),
                        color = if (isSelected) ColorPrimary else ColorOnSurface
                    )
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format("%.2f GB", mb / 1024.0)
    } else {
        String.format("%.1f MB", mb)
    }
}
