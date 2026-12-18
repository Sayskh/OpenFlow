package org.openflow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.openflow.core.designsystem.ColorOnPrimary
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorOutlineVariant
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorPrimaryContainer
import org.openflow.core.designsystem.ColorSurface
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.ColorSurfaceContainerHigh
import org.openflow.core.designsystem.ColorSurfaceContainerLowest
import org.openflow.core.designsystem.IconButton48
import org.openflow.core.designsystem.OpenFlowTypography
import org.openflow.core.model.Project
import org.openflow.feature.preview.AspectRatioPreset

/**
 * Landing screen: lists saved projects and lets the editor create a fresh
 * project with a chosen canvas aspect ratio before entering the timeline.
 */
@Composable
fun ProjectHomeScreen(
    projects: List<Project>,
    onCreateProject: (String, AspectRatioPreset) -> Unit,
    onOpenProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewProject by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Project?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ColorSurface)
            .testTag("home_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 20.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ColorPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = ColorOnPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OpenFlow",
                        style = OpenFlowTypography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = ColorOnSurface
                    )
                    Text(
                        text = if (projects.isEmpty()) "Mobile video editor" else "${projects.size} project${if (projects.size == 1) "" else "s"} · tap to open",
                        style = OpenFlowTypography.bodySmall,
                        color = ColorOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { showNewProject = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ColorPrimary,
                        contentColor = ColorOnPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_new_project")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Project", style = OpenFlowTypography.labelLarge)
                }
            }

            if (projects.isEmpty()) {
                EmptyProjects(onNewProject = { showNewProject = true })
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(projects, key = { it.id }) { project ->
                        ProjectCard(
                            project = project,
                            onOpen = { onOpenProject(project.id) },
                            onDelete = { pendingDelete = project }
                        )
                    }
                }
            }
        }
    }

    if (showNewProject) {
        NewProjectDialog(
            onDismiss = { showNewProject = false },
            onCreate = { name, preset ->
                showNewProject = false
                onCreateProject(name, preset)
            }
        )
    }

    pendingDelete?.let { project ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete project?", style = OpenFlowTypography.headlineSmall) },
            text = {
                Text(
                    text = "\"${project.name}\" will be removed from this device.",
                    style = OpenFlowTypography.bodyLarge,
                    color = ColorOnSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteProject(project.id)
                    },
                    modifier = Modifier.testTag("confirm_delete_project")
                ) {
                    Text("Delete", color = ColorPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
            containerColor = ColorSurfaceContainerHigh
        )
    }
}

@Composable
private fun EmptyProjects(onNewProject: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(ColorPrimaryContainer)
                .border(1.dp, ColorPrimary.copy(alpha = 0.35f), RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = ColorPrimary,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Start your first edit",
            style = OpenFlowTypography.headlineSmall,
            color = ColorOnSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Create a project, choose its aspect ratio, then import clips onto the timeline.",
            style = OpenFlowTypography.bodyLarge,
            color = ColorOnSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onNewProject,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = ColorPrimary,
                contentColor = ColorOnPrimary
            ),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            modifier = Modifier
                .heightIn(min = 52.dp)
                .testTag("home_empty_new_project")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Create Project", style = OpenFlowTypography.labelLarge)
        }
        Spacer(modifier = Modifier.height(28.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeaturePill(icon = Icons.Default.ViewTimeline, label = "Timeline")
            FeaturePill(icon = Icons.Default.AutoGraph, label = "Keyframes")
            FeaturePill(icon = Icons.Default.Tune, label = "Effects")
        }
    }
}

@Composable
private fun FeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ColorSurfaceContainer)
            .border(1.dp, ColorOutlineVariant, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ColorOnSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = OpenFlowTypography.labelMedium,
            color = ColorOnSurfaceVariant
        )
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val ratioLabel = AspectRatioPreset.labelFor(project.width, project.height)
    val clipCount = project.tracks.sumOf { it.clips.size }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ColorSurfaceContainer)
            .border(1.dp, ColorOutlineVariant.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Open ${project.name}",
                onClick = onOpen
            )
            .testTag("home_project_${project.id}")
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(ColorSurfaceContainerLowest)
                .border(1.dp, ColorOutlineVariant.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .aspectRatio((project.width.toFloat() / project.height.coerceAtLeast(1)).coerceIn(0.4f, 2.5f))
                    .clip(RoundedCornerShape(5.dp))
                    .background(ColorPrimaryContainer)
                    .border(1.dp, ColorPrimary.copy(alpha = 0.7f), RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = ColorPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(9.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = OpenFlowTypography.titleMedium,
                    color = ColorOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$ratioLabel · ${project.width}×${project.height} · $clipCount clip${if (clipCount == 1) "" else "s"}",
                    style = OpenFlowTypography.bodySmall,
                    color = ColorOnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton48(
                onClick = onDelete,
                contentDescription = "Delete ${project.name}",
                modifier = Modifier.testTag("home_delete_${project.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = ColorOnSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, AspectRatioPreset) -> Unit
) {
    var name by remember { mutableStateOf("Untitled Project") }
    var selectedPreset by remember { mutableStateOf(AspectRatioPreset.RATIO_9_16) }

    EditorDialogFrame(
        onDismiss = onDismiss,
        testTag = "new_project_dialog"
    ) {
        Text(
            text = "New Project",
            style = OpenFlowTypography.headlineSmall,
            color = ColorOnSurface
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Project name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("new_project_name")
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Canvas aspect ratio",
            style = OpenFlowTypography.titleMedium,
            color = ColorOnSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Sets the preview frame and timeline output format.",
            style = OpenFlowTypography.bodySmall,
            color = ColorOnSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        AspectRatioOptionGrid(
            selected = selectedPreset,
            onSelect = { selectedPreset = it },
            tagPrefix = "new_project_ratio"
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("new_project_cancel")
            ) {
                Text("Cancel", color = ColorOnSurfaceVariant)
            }
            Button(
                onClick = {
                    val resolvedName = name.trim().ifBlank { "Untitled Project" }
                    onCreate(resolvedName, selectedPreset)
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ColorPrimary,
                    contentColor = ColorOnPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("new_project_create")
            ) {
                Text("Create", style = OpenFlowTypography.labelLarge)
            }
        }
    }
}

@Composable
fun AspectRatioPickerDialog(
    width: Int,
    height: Int,
    onDismiss: () -> Unit,
    onSelect: (AspectRatioPreset) -> Unit
) {
    val selected = AspectRatioPreset.fromDimensions(width, height)
    EditorDialogFrame(
        onDismiss = onDismiss,
        testTag = "aspect_picker_dialog"
    ) {
        Text(
            text = "Canvas Ratio",
            style = OpenFlowTypography.headlineSmall,
            color = ColorOnSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Change the project's output framing. Clips and timeline timing are kept.",
            style = OpenFlowTypography.bodySmall,
            color = ColorOnSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        AspectRatioOptionGrid(
            selected = selected,
            onSelect = onSelect,
            tagPrefix = "aspect_option"
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("aspect_picker_cancel")
            ) {
                Text("Close", color = ColorOnSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EditorDialogFrame(
    onDismiss: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ColorSurfaceContainerHigh,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ColorOutlineVariant, RoundedCornerShape(24.dp))
                    .testTag(testTag)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun AspectRatioOptionGrid(
    selected: AspectRatioPreset?,
    onSelect: (AspectRatioPreset) -> Unit,
    tagPrefix: String
) {
    val presets = AspectRatioPreset.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.chunked(2).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPresets.forEach { preset ->
                    val isSelected = preset == selected
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) ColorPrimaryContainer else ColorSurfaceContainer)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) ColorPrimary else ColorOutlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable(
                                role = Role.RadioButton,
                                onClickLabel = "Select ${preset.label}",
                                onClick = { onSelect(preset) }
                            )
                            .testTag("${tagPrefix}_${preset.label.replace(":", "_")}")
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = preset.label,
                            style = OpenFlowTypography.titleMedium,
                            color = ColorOnSurface
                        )
                        Text(
                            text = "${preset.description} · ${preset.defaultWidth}×${preset.defaultHeight}",
                            style = OpenFlowTypography.bodySmall,
                            color = ColorOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowPresets.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
