package org.openflow.core.model

import org.openflow.core.common.CubicBezier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyframeAndMutationTest {

    private fun projectWith(clip: Clip): Project = Project(
        id = "p1",
        name = "Test",
        width = 1920,
        height = 1080,
        fps = 30.0,
        durationFrames = 300,
        tracks = listOf(
            Track(id = clip.trackId, name = "Video", type = TrackType.Video, clips = listOf(clip))
        )
    )

    private fun baseClip() = Clip(
        id = "c1",
        trackId = "t1",
        startFrame = 10,
        durationFrames = 90,
        sourceOffsetFrames = 5,
        speed = 1f,
        transform = Transform(
            positionX = 100f,
            positionY = 200f,
            scaleX = 1.2f,
            scaleY = 0.8f,
            rotation = 5f,
            opacity = 0.5f
        )
    )

    @Test
    fun evaluateTransformInterpolatesLinearHoldBezierAndFallsBack() {
        val clip = baseClip().copy(
            keyframes = listOf(
                Keyframe(0, "positionX", 0f, InterpolationType.Linear),
                Keyframe(30, "positionX", 30f, InterpolationType.Linear),
                Keyframe(0, "opacity", 0.2f, InterpolationType.Hold),
                Keyframe(30, "opacity", 1.0f, InterpolationType.Hold),
                Keyframe(
                    0, "rotation", 0f, InterpolationType.Bezier,
                    handleOut = BezierHandle(0.25f, 0.1f)
                ),
                Keyframe(
                    60, "rotation", 90f, InterpolationType.Bezier,
                    handleIn = BezierHandle(0.25f, 1f)
                )
            )
        )

        val mid = KeyframeEvaluator.evaluateTransform(clip, 15)
        assertEquals(15f, mid.positionX, 0.001f)
        assertEquals(0.2f, mid.opacity, 0.001f)

        val bezierMid = KeyframeEvaluator.evaluateTransform(clip, 30)
        val expectedRotation = (CubicBezier.solve(0.5, 0.25, 0.1, 0.25, 1.0) * 90.0).toFloat()
        assertEquals(expectedRotation, bezierMid.rotation, 0.05f)

        // Fallback to clip.transform for parameters without keyframes.
        assertEquals(200f, mid.positionY, 0.001f)
        assertEquals(1.2f, mid.scaleX, 0.001f)
        assertEquals(0.8f, mid.scaleY, 0.001f)

        // Clamping outside keyframe range.
        val before = KeyframeEvaluator.evaluateTransform(clip, -10)
        assertEquals(0f, before.positionX, 0.001f)
        assertEquals(0.2f, before.opacity, 0.001f)
        val after = KeyframeEvaluator.evaluateTransform(clip, 120)
        assertEquals(30f, after.positionX, 0.001f)
        assertEquals(1.0f, after.opacity, 0.001f)
        assertEquals(90f, after.rotation, 0.001f)
    }

    @Test
    fun splitClipProducesValidNonOverlappingClipsWithSourceOffsets() {
        val project = projectWith(baseClip())
        val split = ProjectMutations.splitClip(project, "c1", 30)
        assertNotNull(split)
        val clips = split.tracks.single().clips.sortedBy { it.startFrame }
        assertEquals(2, clips.size)
        val left = clips[0]
        val right = clips[1]
        assertEquals(10, left.startFrame)
        assertEquals(20, left.durationFrames)
        assertEquals(5, left.sourceOffsetFrames)
        assertEquals(30, right.startFrame)
        assertEquals(70, right.durationFrames)
        assertEquals(25, right.sourceOffsetFrames)
        assertTrue(left.id != right.id)
        assertEquals(left.endFrame, right.startFrame)

        // Reject out-of-range and missing clips.
        assertNull(ProjectMutations.splitClip(project, "c1", 10))
        assertNull(ProjectMutations.splitClip(project, "c1", 100))
        assertNull(ProjectMutations.splitClip(project, "c1", 5))
        assertNull(ProjectMutations.splitClip(project, "missing", 30))
    }

    @Test
    fun moveTrimDeleteAndKeyframeMutationsPreserveBounds() {
        val project = projectWith(baseClip())

        val moved = ProjectMutations.moveClip(project, "c1", -25)
        assertEquals(0, moved.tracks.single().clips.single().startFrame)
        assertEquals(90, moved.tracks.single().clips.single().durationFrames)

        val trimmed = ProjectMutations.trimClip(project, "c1", -10, 0)
        val trimmedClip = trimmed.tracks.single().clips.single()
        assertEquals(0, trimmedClip.startFrame)
        assertTrue(trimmedClip.durationFrames >= 1)

        val deleted = ProjectMutations.deleteClip(project, "c1")
        assertTrue(deleted.tracks.single().clips.isEmpty())

        val inserted = ProjectMutations.upsertKeyframe(
            project = project,
            clipId = "c1",
            parameterName = "scaleX",
            frame = 20,
            value = 2f,
            interpolationType = InterpolationType.Linear
        )
        assertEquals(1, inserted.tracks.single().clips.single().keyframes.size)

        val updated = ProjectMutations.upsertKeyframe(
            project = inserted,
            clipId = "c1",
            parameterName = "scaleX",
            frame = 20,
            value = 3f
        )
        val updatedKf = updated.tracks.single().clips.single().keyframes.single()
        assertEquals(3f, updatedKf.value, 0.001f)

        val toggledOff = ProjectMutations.toggleKeyframe(
            project = updated,
            clipId = "c1",
            parameterName = "scaleX",
            frame = 20,
            value = 3f
        )
        assertTrue(toggledOff.tracks.single().clips.single().keyframes.isEmpty())

        val toggledOn = ProjectMutations.toggleKeyframe(
            project = toggledOff,
            clipId = "c1",
            parameterName = "scaleX",
            frame = 20,
            value = 4f
        )
        assertEquals(1, toggledOn.tracks.single().clips.single().keyframes.size)
        assertEquals(4f, toggledOn.tracks.single().clips.single().keyframes.single().value, 0.001f)
    }
}
