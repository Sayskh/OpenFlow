package org.openflow.core.model

import org.openflow.core.common.CubicBezier

/**
 * Deterministic keyframe evaluator for animatable clip transform parameters.
 */
object KeyframeEvaluator {

    const val POSITION_X = "positionX"
    const val POSITION_Y = "positionY"
    const val SCALE_X = "scaleX"
    const val SCALE_Y = "scaleY"
    const val ROTATION = "rotation"
    const val OPACITY = "opacity"

    fun evaluateTransform(clip: Clip, frame: Long): Transform {
        val base = clip.transform
        return base.copy(
            positionX = evaluateParameter(clip, POSITION_X, base.positionX, frame),
            positionY = evaluateParameter(clip, POSITION_Y, base.positionY, frame),
            scaleX = evaluateParameter(clip, SCALE_X, base.scaleX, frame),
            scaleY = evaluateParameter(clip, SCALE_Y, base.scaleY, frame),
            rotation = evaluateParameter(clip, ROTATION, base.rotation, frame),
            opacity = evaluateParameter(clip, OPACITY, base.opacity, frame)
        )
    }

    fun evaluateParameter(
        clip: Clip,
        parameterName: String,
        fallback: Float,
        frame: Long
    ): Float {
        val keyframes = clip.keyframes
            .filter { it.parameterName == parameterName }
            .sortedBy { it.frame }
        if (keyframes.isEmpty()) return fallback

        val first = keyframes.first()
        if (frame <= first.frame) return first.value
        val last = keyframes.last()
        if (frame >= last.frame) return last.value

        var previous = keyframes.first()
        var next = keyframes.last()
        for (index in 0 until keyframes.size - 1) {
            val a = keyframes[index]
            val b = keyframes[index + 1]
            if (frame >= a.frame && frame <= b.frame) {
                previous = a
                next = b
                break
            }
        }

        val span = (next.frame - previous.frame).toFloat()
        if (span <= 0f) return next.value
        val t = ((frame - previous.frame) / span).coerceIn(0f, 1f)

        return when (previous.interpolationType) {
            InterpolationType.Hold -> previous.value
            InterpolationType.Linear -> lerp(previous.value, next.value, t)
            InterpolationType.Bezier -> {
                val p1x = previous.handleOut?.x ?: 0.33f
                val p1y = previous.handleOut?.y ?: 0.33f
                val p2x = next.handleIn?.x ?: 0.67f
                val p2y = next.handleIn?.y ?: 0.67f
                val eased = CubicBezier.solve(
                    t.toDouble(),
                    p1x.toDouble(),
                    p1y.toDouble(),
                    p2x.toDouble(),
                    p2y.toDouble()
                ).toFloat()
                lerp(previous.value, next.value, eased)
            }
        }
    }

    private fun lerp(start: Float, end: Float, t: Float): Float {
        return start + (end - start) * t
    }
}
