package org.openflow.feature.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.openflow.core.designsystem.ColorOutlineVariant
import org.openflow.core.designsystem.ColorPrimary
import org.openflow.core.designsystem.ColorSafeMargin80
import org.openflow.core.designsystem.ColorSafeMargin90
import org.openflow.core.designsystem.ColorSurfaceContainerLowest
import org.openflow.core.designsystem.ColorSurfaceDim
import kotlin.math.roundToInt

enum class AspectRatioPreset(
    val ratio: Float,
    val label: String,
    val defaultWidth: Int,
    val defaultHeight: Int,
    val description: String
) {
    RATIO_9_16(9f / 16f, "9:16", 1080, 1920, "Portrait"),
    RATIO_16_9(16f / 9f, "16:9", 1920, 1080, "Landscape"),
    RATIO_1_1(1f / 1f, "1:1", 1080, 1080, "Square"),
    RATIO_4_5(4f / 5f, "4:5", 1080, 1350, "Social"),
    RATIO_4_3(4f / 3f, "4:3", 1440, 1080, "Classic"),
    RATIO_21_9(21f / 9f, "21:9", 2520, 1080, "Cinema");

    companion object {
        fun fromDimensions(width: Int, height: Int): AspectRatioPreset? {
            val safeWidth = width.coerceAtLeast(1)
            val safeHeight = height.coerceAtLeast(1)
            val target = safeWidth.toFloat() / safeHeight.toFloat()
            return entries.firstOrNull { preset ->
                (preset.defaultWidth == safeWidth && preset.defaultHeight == safeHeight) ||
                    kotlin.math.abs(preset.ratio - target) < 0.005f
            }
        }

        fun labelFor(width: Int, height: Int): String {
            fromDimensions(width, height)?.let { return it.label }
            val safeWidth = width.coerceAtLeast(1)
            val safeHeight = height.coerceAtLeast(1)
            val divisor = gcd(safeWidth, safeHeight)
            return "${safeWidth / divisor}:${safeHeight / divisor}"
        }

        private fun gcd(a: Int, b: Int): Int {
            var x = a
            var y = b
            while (y != 0) {
                val remainder = x % y
                x = y
                y = remainder
            }
            return x.coerceAtLeast(1)
        }
    }
}

data class TransformBoxState(
    val x: Float = 0.2f,
    val y: Float = 0.2f,
    val width: Float = 0.6f,
    val height: Float = 0.6f
)

/**
 * PreviewViewport: Compose view with aspect ratio constraint, safe-zone guides, and interactive transform bounding box.
 */
@Composable
fun PreviewViewport(
    aspectRatioPreset: AspectRatioPreset = AspectRatioPreset.RATIO_16_9,
    aspectRatio: Float? = null,
    showSafeGuides: Boolean = true,
    showTransformBox: Boolean = true,
    transformState: TransformBoxState = TransformBoxState(),
    onTransformChange: (TransformBoxState) -> Unit = {},
    modifier: Modifier = Modifier,
    videoContent: @Composable () -> Unit = {}
) {
    val resolvedRatio = aspectRatio?.takeIf { it > 0f } ?: aspectRatioPreset.ratio
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ColorSurfaceDim),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(resolvedRatio)
                .background(ColorSurfaceContainerLowest)
                .testTag("preview_frame")
                .semantics {
                    stateDescription = String.format(java.util.Locale.US, "aspect=%.4f", resolvedRatio)
                }
        ) {
            // Video renderer slot
            videoContent()

            // Safe Zone Overlay (Action Safe 90%, Title Safe 80%)
            if (showSafeGuides) {
                SafeZoneOverlay()
            }

            // Transform Bounding Box with 4 corner resize handles
            if (showTransformBox) {
                TransformBoundingBox(
                    transform = transformState,
                    onTransformChange = onTransformChange
                )
            }
        }
    }
}

@Composable
private fun SafeZoneOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // 90% Action Safe
        val margin90X = w * 0.05f
        val margin90Y = h * 0.05f
        drawRect(
            color = ColorSafeMargin90,
            topLeft = Offset(margin90X, margin90Y),
            size = Size(w * 0.9f, h * 0.9f),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        )

        // 80% Title Safe
        val margin80X = w * 0.10f
        val margin80Y = h * 0.10f
        drawRect(
            color = ColorSafeMargin80,
            topLeft = Offset(margin80X, margin80Y),
            size = Size(w * 0.8f, h * 0.8f),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        )

        // Center crosshair
        val cx = w / 2f
        val cy = h / 2f
        val chLen = 16.dp.toPx()
        drawLine(
            color = ColorSafeMargin80,
            start = Offset(cx - chLen, cy),
            end = Offset(cx + chLen, cy),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = ColorSafeMargin80,
            start = Offset(cx, cy - chLen),
            end = Offset(cx, cy + chLen),
            strokeWidth = 1.dp.toPx()
        )
    }
}

internal enum class HandleCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

internal fun applyHandleDrag(
    base: TransformBoxState,
    corner: HandleCorner,
    deltaX: Float,
    deltaY: Float,
    parentW: Float,
    parentH: Float,
    minSizePx: Float
): TransformBoxState {
    val left = base.x * parentW
    val top = base.y * parentH
    val right = (base.x + base.width) * parentW
    val bottom = (base.y + base.height) * parentH
    var newLeft = left
    var newTop = top
    var newRight = right
    var newBottom = bottom
    when (corner) {
        HandleCorner.TOP_LEFT -> {
            newLeft = (left + deltaX).coerceIn(0f, (right - minSizePx).coerceAtLeast(0f))
            newTop = (top + deltaY).coerceIn(0f, (bottom - minSizePx).coerceAtLeast(0f))
        }
        HandleCorner.TOP_RIGHT -> {
            newRight = (right + deltaX).coerceIn((left + minSizePx).coerceAtMost(parentW), parentW)
            newTop = (top + deltaY).coerceIn(0f, (bottom - minSizePx).coerceAtLeast(0f))
        }
        HandleCorner.BOTTOM_LEFT -> {
            newLeft = (left + deltaX).coerceIn(0f, (right - minSizePx).coerceAtLeast(0f))
            newBottom = (bottom + deltaY).coerceIn((top + minSizePx).coerceAtMost(parentH), parentH)
        }
        HandleCorner.BOTTOM_RIGHT -> {
            newRight = (right + deltaX).coerceIn((left + minSizePx).coerceAtMost(parentW), parentW)
            newBottom = (bottom + deltaY).coerceIn((top + minSizePx).coerceAtMost(parentH), parentH)
        }
    }
    return TransformBoxState(
        x = newLeft / parentW,
        y = newTop / parentH,
        width = (newRight - newLeft) / parentW,
        height = (newBottom - newTop) / parentH
    )
}

@Composable
private fun TransformBoundingBox(
    transform: TransformBoxState,
    onTransformChange: (TransformBoxState) -> Unit
) {
    val currentTransform by rememberUpdatedState(transform)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)
    var boxDragState by remember { mutableStateOf<TransformBoxState?>(null) }
    var handleDragState by remember { mutableStateOf<TransformBoxState?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val parentW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val parentH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val minSizePx = with(density) { 48.dp.toPx() }

        val boxLeft = (transform.x * parentW).coerceAtLeast(0f)
        val boxTop = (transform.y * parentH).coerceAtLeast(0f)
        val boxW = (transform.width * parentW).coerceIn(minSizePx, (parentW - boxLeft).coerceAtLeast(minSizePx))
        val boxH = (transform.height * parentH).coerceIn(minSizePx, (parentH - boxTop).coerceAtLeast(minSizePx))

        val boxWidthDp = with(density) { boxW.toDp() }
        val boxHeightDp = with(density) { boxH.toDp() }
        val handleTouchRadiusPx = minSizePx / 2f

        val onHandleDrag: (HandleCorner) -> (Float, Float) -> Unit = { corner ->
            { dx, dy ->
                val base = handleDragState ?: currentTransform
                val next = applyHandleDrag(base, corner, dx, dy, parentW, parentH, minSizePx)
                handleDragState = next
                currentOnTransformChange(next)
            }
        }
        val onHandleDragStart = { handleDragState = currentTransform }
        val onHandleDragEnd = { handleDragState = null }

        // Move Bounding Box Container
        Box(
            modifier = Modifier
                .offset { IntOffset(boxLeft.roundToInt(), boxTop.roundToInt()) }
                .size(
                    width = boxWidthDp,
                    height = boxHeightDp
                )
                .border(width = 1.5.dp, color = ColorPrimary)
                .testTag("preview_transform_box")
                .pointerInput(parentW, parentH) {
                    detectDragGestures(
                        onDragStart = { boxDragState = currentTransform },
                        onDragEnd = { boxDragState = null },
                        onDragCancel = { boxDragState = null },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val base = boxDragState ?: currentTransform
                            val newX = (base.x + dragAmount.x / parentW)
                                .coerceIn(0f, (1f - base.width).coerceAtLeast(0f))
                            val newY = (base.y + dragAmount.y / parentH)
                                .coerceIn(0f, (1f - base.height).coerceAtLeast(0f))
                            val next = base.copy(x = newX, y = newY)
                            boxDragState = next
                            currentOnTransformChange(next)
                        }
                    )
                }
        )

        CornerHandle(
            centerOffset = Offset(boxLeft, boxTop),
            touchRadiusPx = handleTouchRadiusPx,
            testTag = "handle_tl",
            onDragStart = onHandleDragStart,
            onDragEnd = onHandleDragEnd,
            onDrag = onHandleDrag(HandleCorner.TOP_LEFT)
        )
        CornerHandle(
            centerOffset = Offset(boxLeft + boxW, boxTop),
            touchRadiusPx = handleTouchRadiusPx,
            testTag = "handle_tr",
            onDragStart = onHandleDragStart,
            onDragEnd = onHandleDragEnd,
            onDrag = onHandleDrag(HandleCorner.TOP_RIGHT)
        )
        CornerHandle(
            centerOffset = Offset(boxLeft, boxTop + boxH),
            touchRadiusPx = handleTouchRadiusPx,
            testTag = "handle_bl",
            onDragStart = onHandleDragStart,
            onDragEnd = onHandleDragEnd,
            onDrag = onHandleDrag(HandleCorner.BOTTOM_LEFT)
        )
        CornerHandle(
            centerOffset = Offset(boxLeft + boxW, boxTop + boxH),
            touchRadiusPx = handleTouchRadiusPx,
            testTag = "handle_br",
            onDragStart = onHandleDragStart,
            onDragEnd = onHandleDragEnd,
            onDrag = onHandleDrag(HandleCorner.BOTTOM_RIGHT)
        )
    }
}

@Composable
private fun CornerHandle(
    centerOffset: Offset,
    touchRadiusPx: Float,
    testTag: String,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Float, Float) -> Unit
) {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDrag by rememberUpdatedState(onDrag)

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (centerOffset.x - touchRadiusPx).roundToInt(),
                    (centerOffset.y - touchRadiusPx).roundToInt()
                )
            }
            .size(48.dp)
            .testTag(testTag)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.x, dragAmount.y)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(ColorPrimary)
                .border(2.dp, ColorSurfaceDim, CircleShape)
        )
    }
}
