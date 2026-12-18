package org.openflow.feature.expression_editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.openflow.core.designsystem.ColorError
import org.openflow.core.designsystem.ColorErrorContainer
import org.openflow.core.designsystem.ColorOnErrorContainer
import org.openflow.core.designsystem.ColorOnSurface
import org.openflow.core.designsystem.ColorOnSurfaceVariant
import org.openflow.core.designsystem.ColorOutline
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorSecondary
import org.openflow.core.designsystem.ColorSurfaceContainer
import org.openflow.core.designsystem.ColorSurfaceContainerHigh
import org.openflow.core.designsystem.ColorSurfaceContainerLowest
import org.openflow.core.designsystem.OpenFlowTypography
import org.openflow.core.designsystem.TextStyleExpression
import org.openflow.engine.scripting.ExpressionEvalResult
import org.openflow.engine.scripting.ExpressionEvaluator
import org.openflow.engine.scripting.PureKotlinExpressionEvaluator

private const val EXPRESSION_EVAL_TIMEOUT_MS = 250L
private const val PREVIEW_TIME = 1.0
private const val PREVIEW_VALUE = 0.0

private sealed interface ExpressionUiStatus {
    data object Evaluating : ExpressionUiStatus
    data class Success(val value: Double, val elapsedNanos: Long) : ExpressionUiStatus
    data class Failure(val message: String, val position: Int) : ExpressionUiStatus
}

/**
 * Modal expression editor with monospaced code input, identifier/function chips,
 * live checked evaluation, timeout guard, and revert-to-last-valid support.
 */
@Composable
fun ExpressionEditorSheet(
    parameterName: String,
    initialExpression: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    evaluator: ExpressionEvaluator = remember { PureKotlinExpressionEvaluator() }
) {
    var fieldValue by remember(initialExpression) {
        mutableStateOf(
            TextFieldValue(
                text = initialExpression,
                selection = TextRange(initialExpression.length)
            )
        )
    }
    var status by remember { mutableStateOf<ExpressionUiStatus>(ExpressionUiStatus.Evaluating) }
    var lastValidExpression by remember { mutableStateOf(initialExpression) }
    val currentText = fieldValue.text

    LaunchedEffect(currentText, evaluator) {
        status = ExpressionUiStatus.Evaluating
        val outcome: ExpressionEvalResult = try {
            withTimeout(EXPRESSION_EVAL_TIMEOUT_MS) {
                withContext(Dispatchers.Default) {
                    evaluator.evaluateChecked(
                        expression = currentText,
                        time = PREVIEW_TIME,
                        value = PREVIEW_VALUE
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            status = ExpressionUiStatus.Failure("Evaluation timed out", 0)
            return@LaunchedEffect
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ExpressionEvalResult.Error(message = e.message ?: "Evaluation failed", position = 0)
        }

        status = when (outcome) {
            is ExpressionEvalResult.Success -> {
                lastValidExpression = currentText
                ExpressionUiStatus.Success(outcome.value, outcome.evalTimeNanos)
            }
            is ExpressionEvalResult.Error -> ExpressionUiStatus.Failure(outcome.message, outcome.position)
        }
    }

    fun insertAtCursor(token: String) {
        val text = fieldValue.text
        val selectionStart = fieldValue.selection.min.coerceIn(0, text.length)
        val selectionEnd = fieldValue.selection.max.coerceIn(selectionStart, text.length)
        val updatedText = text.replaceRange(selectionStart, selectionEnd, token)
        val cursorShift = if (token.endsWith("()")) token.length - 1 else token.length
        fieldValue = TextFieldValue(
            text = updatedText,
            selection = TextRange(selectionStart + cursorShift)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ColorSurfaceContainer)
            .padding(16.dp)
            .testTag("expression_editor"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Expression · $parameterName",
                style = OpenFlowTypography.titleMedium,
                color = ColorOnSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("expression_close")
            ) {
                Text("Close", color = ColorOnSurfaceVariant)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ColorSurfaceContainerLowest)
                .border(1.dp, ColorOutline, RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            BasicTextField(
                value = fieldValue,
                onValueChange = { fieldValue = it },
                textStyle = TextStyleExpression.copy(color = ColorOnSurface),
                cursorBrush = SolidColor(ColorPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expression_input")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "time" to "time",
                "value" to "value",
                "sin()" to "sin",
                "wiggle()" to "wiggle"
            ).forEach { (token, chipTag) ->
                ExpressionChip(
                    label = token,
                    tag = "expression_chip_$chipTag",
                    onClick = { insertAtCursor(token) }
                )
            }
        }

        val statusText = when (val current = status) {
            ExpressionUiStatus.Evaluating -> "[Console: evaluating...]"
            is ExpressionUiStatus.Success ->
                "[Console: OK] result=%.3f · %.2f ms".format(
                    current.value,
                    current.elapsedNanos / 1_000_000.0
                )
            is ExpressionUiStatus.Failure ->
                "[Console: ERROR] ${current.message} (position ${current.position})"
        }
        Text(
            text = statusText,
            style = TextStyleExpression,
            color = when (status) {
                is ExpressionUiStatus.Success -> ColorSecondary
                is ExpressionUiStatus.Failure -> ColorError
                ExpressionUiStatus.Evaluating -> ColorOnSurfaceVariant
            },
            modifier = Modifier.testTag("expression_status")
        )

        val failure = status as? ExpressionUiStatus.Failure
        if (failure != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ColorErrorContainer)
                    .padding(12.dp)
                    .testTag("expression_error_banner")
            ) {
                Text(
                    text = "${failure.message} at position ${failure.position}",
                    style = OpenFlowTypography.bodySmall,
                    color = ColorOnErrorContainer
                )
            }
        }

        Spacer(modifier = Modifier.defaultMinSize(minHeight = 2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    fieldValue = TextFieldValue(
                        text = lastValidExpression,
                        selection = TextRange(lastValidExpression.length)
                    )
                },
                modifier = Modifier.testTag("expression_revert")
            ) {
                Text("Revert", color = ColorOnSurfaceVariant)
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("expression_cancel")
            ) {
                Text("Cancel", color = ColorOnSurfaceVariant)
            }
            Button(
                onClick = { onApply(currentText) },
                enabled = status is ExpressionUiStatus.Success,
                modifier = Modifier.testTag("expression_apply")
            ) {
                Text("Apply")
            }
        }
    }
}

@Composable
private fun ExpressionChip(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ColorSurfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyleExpression,
            color = ColorOnSurface
        )
    }
}
