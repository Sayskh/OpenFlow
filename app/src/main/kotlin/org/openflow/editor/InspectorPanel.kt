package org.openflow.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.DiamondKeyframeToggle
import org.openflow.core.designsystem.KeyframeState
import org.openflow.core.designsystem.OpenFlowTypography
import org.openflow.core.designsystem.ScrubField
import org.openflow.core.model.KeyframeEvaluator
import org.openflow.core.model.Transform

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
            onToggleKeyframe = onToggleKeyframe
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
            onToggleKeyframe = onToggleKeyframe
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
            onToggleKeyframe = onToggleKeyframe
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
            onToggleKeyframe = onToggleKeyframe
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
            onToggleKeyframe = onToggleKeyframe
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
            modifier = Modifier.weight(1f)
        )
        field()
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
