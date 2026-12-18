package org.openflow.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorOutline
import org.openflow.core.designsystem.ColorOutlineVariant
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.OpenFlowTypography
import org.openflow.feature.preview.AspectRatioPreset

/**
 * TopEditorBar: project title plus undo/redo, aspect ratio selector and editing actions.
 * Every action guarantees a minimum 48dp touch target.
 */
@Composable
fun TopEditorBar(
    projectName: String,
    aspectRatio: AspectRatioPreset,
    canUndo: Boolean,
    canRedo: Boolean,
    canSplit: Boolean,
    canDelete: Boolean,
    onAspectRatioCycle: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportVideo: () -> Unit,
    onImportAudio: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ColorSurfaceContainer)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = projectName,
            style = OpenFlowTypography.titleSmall,
            color = ColorOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
        )

        TopBarAction(
            label = "Undo",
            icon = Icons.AutoMirrored.Filled.Undo,
            enabled = canUndo,
            onClick = onUndo,
            testTag = "topbar_undo"
        )
        TopBarAction(
            label = "Redo",
            icon = Icons.AutoMirrored.Filled.Redo,
            enabled = canRedo,
            onClick = onRedo,
            testTag = "topbar_redo"
        )
        TopBarAction(
            label = aspectRatio.label,
            enabled = true,
            onClick = onAspectRatioCycle,
            testTag = "aspect_ratio_chip",
            highlighted = true
        )
        TopBarAction(
            label = "+ Import",
            icon = Icons.Default.Add,
            enabled = true,
            onClick = onImportVideo,
            testTag = "import_video"
        )
        TopBarAction(
            label = "Audio",
            icon = Icons.Default.MusicNote,
            enabled = true,
            onClick = onImportAudio,
            testTag = "import_audio"
        )
        TopBarAction(
            label = "Split",
            icon = Icons.Default.ContentCut,
            enabled = canSplit,
            onClick = onSplit,
            testTag = "topbar_split"
        )
        TopBarAction(
            label = "Delete",
            icon = Icons.Default.Delete,
            enabled = canDelete,
            onClick = onDelete,
            testTag = "topbar_delete"
        )
        TopBarAction(
            label = "Export",
            icon = Icons.Default.FileUpload,
            enabled = true,
            onClick = onExport,
            testTag = "topbar_export"
        )
    }
}

@Composable
private fun TopBarAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    highlighted: Boolean = false
) {
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) ColorOutlineVariant else Color.Transparent)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .testTag(testTag)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) ColorOnSurface else ColorOutline,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = OpenFlowTypography.labelMedium,
            color = if (enabled) (if (highlighted) ColorOnSurface else ColorOnSurfaceVariant) else ColorOutline,
            maxLines = 1
        )
    }
}
