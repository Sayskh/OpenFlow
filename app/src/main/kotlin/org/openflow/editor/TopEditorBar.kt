package org.openflow.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorOnPrimaryContainer
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorOutline
import org.openflow.core.designsystem.ColorOutlineVariant
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorPrimaryContainer
import org.openflow.core.designsystem.ColorSurfaceContainerHigh
import org.openflow.core.designsystem.ColorSurfaceDim
import org.openflow.core.designsystem.IconButton48
import org.openflow.core.designsystem.OpenFlowTypography

/**
 * TopEditorBar: compact mobile editing header with back, undo/redo, aspect
 * ratio chip, import shortcuts and an overflow menu for clip/export actions.
 * Every action guarantees a minimum 48dp touch target.
 */
@Composable
fun TopEditorBar(
    projectName: String,
    aspectRatioLabel: String,
    canUndo: Boolean,
    canRedo: Boolean,
    canSplit: Boolean,
    canDelete: Boolean,
    onBack: () -> Unit,
    onAspectRatioClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportVideo: () -> Unit,
    onImportAudio: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ColorSurfaceDim)
    ) {
        val compact = maxWidth < 400.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton48(
                onClick = onBack,
                contentDescription = "Back to projects",
                modifier = Modifier.testTag("topbar_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = ColorOnSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton48(
                onClick = onUndo,
                enabled = canUndo,
                contentDescription = "Undo",
                modifier = Modifier.testTag("topbar_undo")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton48(
                onClick = onRedo,
                enabled = canRedo,
                contentDescription = "Redo",
                modifier = Modifier.testTag("topbar_redo")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            AspectRatioChip(label = aspectRatioLabel, onClick = onAspectRatioClick)
            Spacer(modifier = Modifier.weight(1f))

            if (compact) {
                IconButton48(
                    onClick = onImportVideo,
                    contentDescription = "Import media",
                    tint = ColorPrimary,
                    modifier = Modifier.testTag("import_video")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton48(
                    onClick = onImportAudio,
                    contentDescription = "Audio",
                    modifier = Modifier.testTag("import_audio")
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                TopBarAction(
                    label = "+ Import",
                    icon = Icons.Default.Add,
                    enabled = true,
                    onClick = onImportVideo,
                    testTag = "import_video",
                    highlighted = true
                )
                TopBarAction(
                    label = "Audio",
                    icon = Icons.Default.MusicNote,
                    enabled = true,
                    onClick = onImportAudio,
                    testTag = "import_audio"
                )
            }

            Box {
                IconButton48(
                    onClick = { menuExpanded = true },
                    contentDescription = "More actions",
                    modifier = Modifier.testTag("topbar_more")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = null,
                        tint = ColorOnSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = org.openflow.core.designsystem.ColorSurfaceContainerHigh
                ) {
                    Text(
                        text = projectName,
                        style = OpenFlowTypography.labelMedium,
                        color = ColorOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    MenuAction(
                        label = "Split",
                        icon = Icons.Default.ContentCut,
                        enabled = canSplit,
                        testTag = "topbar_split",
                        onClick = {
                            menuExpanded = false
                            onSplit()
                        }
                    )
                    MenuAction(
                        label = "Delete",
                        icon = Icons.Default.Delete,
                        enabled = canDelete,
                        testTag = "topbar_delete",
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                    MenuAction(
                        label = "Export",
                        icon = Icons.Default.FileUpload,
                        enabled = true,
                        testTag = "topbar_export",
                        onClick = {
                            menuExpanded = false
                            onExport()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AspectRatioChip(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ColorSurfaceContainerHigh)
            .border(1.dp, ColorOutlineVariant, RoundedCornerShape(12.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Change aspect ratio",
                onClick = onClick
            )
            .testTag("aspect_ratio_chip")
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = OpenFlowTypography.labelMedium,
            color = ColorOnSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun MenuAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, style = OpenFlowTypography.bodyMedium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) ColorOnSurface else ColorOutline,
                modifier = Modifier.size(18.dp)
            )
        },
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    )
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
            .clip(RoundedCornerShape(50))
            .background(if (highlighted) ColorPrimaryContainer else Color.Transparent)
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
                tint = when {
                    !enabled -> ColorOutline
                    highlighted -> ColorPrimary
                    else -> ColorOnSurface
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = OpenFlowTypography.labelMedium,
            color = if (enabled) (if (highlighted) ColorOnPrimaryContainer else ColorOnSurfaceVariant) else ColorOutline,
            maxLines = 1
        )
    }
}
