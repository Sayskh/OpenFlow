package org.openflow.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorSecondary
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.DiamondKeyframeToggle
import org.openflow.core.designsystem.KeyframeState
import org.openflow.core.designsystem.OpenFlowTypography
import org.openflow.core.designsystem.ScrubField
import org.openflow.core.designsystem.TextStyleExpression
import org.openflow.core.model.Effect
import org.openflow.core.model.KeyframeEvaluator
import org.openflow.core.model.Transform
import org.openflow.core.plugin.PluginManifest

/**
 * InspectorPanel: edits the selected clip transform and toggles per-parameter keyframes.
 */
@Composable
fun InspectorPanel(
    transform: Transform,
    onTransformChange: (Transform) -> Unit,
    activeKeyframeParameters: Set<String>,
    animatedParameters: Set<String>,
    hasSelectedClip: Boolean,
    onToggleKeyframe: (String) -> Unit,
    availableEffects: List<PluginManifest> = emptyList(),
    effects: List<Effect> = emptyList(),
    onAddEffect: (String) -> Unit = {},
    onToggleEffect: (String) -> Unit = {},
    onRemoveEffect: (String) -> Unit = {},
    onReorderEffect: (String, Int) -> Unit = { _, _ -> },
    onEffectParameterChange: (String, String, Float) -> Unit = { _, _, _ -> },
    parameterExpressions: Set<String> = emptySet(),
    onEditExpression: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ColorSurfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Transform Properties",
            style = OpenFlowTypography.titleMedium,
            color = ColorOnSurface,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        InspectorRow(
            label = "Rotation (°)",
            parameterName = KeyframeEvaluator.ROTATION,
            keyframeLabel = "rotation",
            state = keyframeState(KeyframeEvaluator.ROTATION, activeKeyframeParameters, animatedParameters),
            hasSelectedClip = hasSelectedClip,
            onToggleKeyframe = onToggleKeyframe,
            hasExpression = KeyframeEvaluator.ROTATION in parameterExpressions,
            onEditExpression = onEditExpression
        ) {
            ScrubField(
                value = transform.rotation,
                onValueChange = { onTransformChange(transform.copy(rotation = it)) },
                min = -360f,
                max = 360f,
                decimalPlaces = 1,
                modifier = Modifier.testTag("inspector_${KeyframeEvaluator.ROTATION}_scrub")
            )
        }

        val scalePercent = transform.scaleX * 100f
        InspectorRow(
            label = "Scale (%)",
            parameterName = KeyframeEvaluator.SCALE_X,
            keyframeLabel = "scale",
            state = keyframeState(KeyframeEvaluator.SCALE_X, activeKeyframeParameters, animatedParameters),
            hasSelectedClip = hasSelectedClip,
            onToggleKeyframe = onToggleKeyframe,
            hasExpression = KeyframeEvaluator.SCALE_X in parameterExpressions,
            onEditExpression = onEditExpression
        ) {
            ScrubField(
                value = scalePercent,
                onValueChange = {
                    val scale = (it / 100f).coerceAtLeast(0.01f)
                    onTransformChange(transform.copy(scaleX = scale, scaleY = scale))
                },
                min = 1f,
                max = 1000f,
                decimalPlaces = 0,
                modifier = Modifier.testTag("inspector_${KeyframeEvaluator.SCALE_X}_scrub")
            )
        }

        InspectorRow(
            label = "Position X",
            parameterName = KeyframeEvaluator.POSITION_X,
            keyframeLabel = "position X",
            state = keyframeState(KeyframeEvaluator.POSITION_X, activeKeyframeParameters, animatedParameters),
            hasSelectedClip = hasSelectedClip,
            onToggleKeyframe = onToggleKeyframe,
            hasExpression = KeyframeEvaluator.POSITION_X in parameterExpressions,
            onEditExpression = onEditExpression
        ) {
            ScrubField(
                value = transform.positionX,
                onValueChange = { onTransformChange(transform.copy(positionX = it)) },
                decimalPlaces = 1,
                modifier = Modifier.testTag("inspector_${KeyframeEvaluator.POSITION_X}_scrub")
            )
        }

        InspectorRow(
            label = "Position Y",
            parameterName = KeyframeEvaluator.POSITION_Y,
            keyframeLabel = "position Y",
            state = keyframeState(KeyframeEvaluator.POSITION_Y, activeKeyframeParameters, animatedParameters),
            hasSelectedClip = hasSelectedClip,
            onToggleKeyframe = onToggleKeyframe,
            hasExpression = KeyframeEvaluator.POSITION_Y in parameterExpressions,
            onEditExpression = onEditExpression
        ) {
            ScrubField(
                value = transform.positionY,
                onValueChange = { onTransformChange(transform.copy(positionY = it)) },
                decimalPlaces = 1,
                modifier = Modifier.testTag("inspector_${KeyframeEvaluator.POSITION_Y}_scrub")
            )
        }

        InspectorRow(
            label = "Opacity (%)",
            parameterName = KeyframeEvaluator.OPACITY,
            keyframeLabel = "opacity",
            state = keyframeState(KeyframeEvaluator.OPACITY, activeKeyframeParameters, animatedParameters),
            hasSelectedClip = hasSelectedClip,
            onToggleKeyframe = onToggleKeyframe,
            hasExpression = KeyframeEvaluator.OPACITY in parameterExpressions,
            onEditExpression = onEditExpression
        ) {
            ScrubField(
                value = transform.opacity * 100f,
                onValueChange = {
                    onTransformChange(transform.copy(opacity = (it / 100f).coerceIn(0f, 1f)))
                },
                min = 0f,
                max = 100f,
                decimalPlaces = 0,
                modifier = Modifier.testTag("inspector_${KeyframeEvaluator.OPACITY}_scrub")
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Text(
            text = "Effects Rack",
            style = OpenFlowTypography.titleMedium,
            color = ColorOnSurface,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (availableEffects.isNotEmpty()) {
            Text(
                text = "Add effect",
                style = OpenFlowTypography.bodySmall,
                color = ColorOnSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                availableEffects.forEach { manifest ->
                    val alreadyAdded = effects.any { it.id == manifest.id }
                    IconButton(
                        onClick = { onAddEffect(manifest.id) },
                        enabled = hasSelectedClip && !alreadyAdded,
                        modifier = Modifier.testTag("add_effect_${manifest.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add ${manifest.name}",
                            tint = if (hasSelectedClip && !alreadyAdded) ColorPrimary else ColorOnSurfaceVariant
                        )
                    }
                }
            }
        }

        if (effects.isEmpty()) {
            Text(
                text = "No effects on this clip.",
                style = OpenFlowTypography.bodySmall,
                color = ColorOnSurfaceVariant,
                modifier = Modifier.testTag("effects_empty")
            )
        } else {
            effects.forEachIndexed { index, effect ->
                val manifest = availableEffects.firstOrNull { it.id == effect.id }
                EffectRow(
                    effect = effect,
                    manifest = manifest,
                    canMoveUp = index > 0,
                    canMoveDown = index < effects.lastIndex,
                    onToggle = { onToggleEffect(effect.id) },
                    onMoveUp = { onReorderEffect(effect.id, index - 1) },
                    onMoveDown = { onReorderEffect(effect.id, index + 1) },
                    onRemove = { onRemoveEffect(effect.id) },
                    onParameterChange = { key, value ->
                        onEffectParameterChange(effect.id, key, value)
                    }
                )
            }
        }
    }
}

@Composable
private fun EffectRow(
    effect: Effect,
    manifest: PluginManifest?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onParameterChange: (String, Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("effect_${effect.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = effect.name,
                style = OpenFlowTypography.bodyMedium,
                color = if (effect.isEnabled) ColorOnSurface else ColorOnSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = effect.isEnabled,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("effect_${effect.id}_toggle")
            )
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.testTag("effect_${effect.id}_up")
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${effect.name} up")
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.testTag("effect_${effect.id}_down")
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${effect.name} down")
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("effect_${effect.id}_remove")
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Remove ${effect.name}")
            }
        }
        manifest?.parameters?.forEach { definition ->
            val value = effect.parameters[definition.key] ?: definition.default ?: 0f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = definition.label,
                    style = OpenFlowTypography.bodySmall,
                    color = ColorOnSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                ScrubField(
                    value = value,
                    onValueChange = { onParameterChange(definition.key, it) },
                    min = definition.min ?: 0f,
                    max = definition.max ?: 100f,
                    decimalPlaces = 2,
                    modifier = Modifier.testTag("effect_${effect.id}_${definition.key}_scrub")
                )
            }
        }
    }
}

@Composable
private fun InspectorRow(
    label: String,
    parameterName: String,
    keyframeLabel: String,
    state: KeyframeState,
    hasSelectedClip: Boolean,
    onToggleKeyframe: (String) -> Unit,
    hasExpression: Boolean,
    onEditExpression: (String) -> Unit,
    field: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = OpenFlowTypography.bodySmall,
            color = ColorOnSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .pointerInput(parameterName, hasSelectedClip) {
                    detectTapGestures(
                        onLongPress = {
                            if (hasSelectedClip) onEditExpression(parameterName)
                        }
                    )
                }
                .testTag("expression_longpress_$parameterName")
        )
        field()
        TextButton(
            onClick = { onEditExpression(parameterName) },
            enabled = hasSelectedClip,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier
                .defaultMinSize(minWidth = 40.dp, minHeight = 48.dp)
                .testTag("expression_$parameterName")
        ) {
            Text(
                text = "fx",
                style = TextStyleExpression,
                color = if (hasSelectedClip && hasExpression) ColorSecondary else ColorOnSurfaceVariant
            )
        }
        DiamondKeyframeToggle(
            state = state,
            onToggle = { onToggleKeyframe(parameterName) },
            enabled = hasSelectedClip,
            contentDescription = "Toggle $keyframeLabel keyframe",
            modifier = Modifier
                .testTag("keyframe_$parameterName")
                .semantics { stateDescription = state.name }
        )
    }
}

private fun keyframeState(
    parameterName: String,
    activeKeyframeParameters: Set<String>,
    animatedParameters: Set<String>
): KeyframeState = when {
    parameterName in activeKeyframeParameters -> KeyframeState.ACTIVE
    parameterName in animatedParameters -> KeyframeState.INTERPOLATED
    else -> KeyframeState.INACTIVE
}
