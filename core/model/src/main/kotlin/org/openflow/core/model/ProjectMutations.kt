package org.openflow.core.model

/**
 * Immutable timeline editing operations over [Project].
 */
object ProjectMutations {

    fun splitClip(project: Project, clipId: String, splitFrame: Long): Project? {
        var changed = false
        val updatedTracks = project.tracks.map { track ->
            val clip = track.clips.firstOrNull { it.id == clipId }
            if (clip == null || splitFrame <= clip.startFrame || splitFrame >= clip.endFrame) {
                track
            } else {
                changed = true
                val leftDuration = splitFrame - clip.startFrame
                val leftClip = clip.copy(
                    durationFrames = leftDuration,
                    keyframes = clip.keyframes.filter { it.frame < splitFrame }
                )
                val rightId = uniqueClipId(project, "${clip.id}_split_$splitFrame")
                val rightClip = clip.copy(
                    id = rightId,
                    startFrame = splitFrame,
                    durationFrames = clip.endFrame - splitFrame,
                    sourceOffsetFrames = clip.sourceOffsetFrames +
                        (leftDuration * clip.speed).toLong(),
                    keyframes = clip.keyframes.filter { it.frame >= splitFrame }
                )
                val index = track.clips.indexOfFirst { it.id == clipId }
                val newClips = track.clips.toMutableList().apply {
                    removeAt(index)
                    add(index, leftClip)
                    add(index + 1, rightClip)
                }
                track.copy(clips = newClips)
            }
        }
        return if (changed) project.copy(tracks = updatedTracks) else null
    }

    fun moveClip(project: Project, clipId: String, newStartFrame: Long): Project {
        return updateClip(project, clipId) { clip ->
            clip.copy(startFrame = newStartFrame.coerceAtLeast(0L))
        }
    }

    fun trimClip(
        project: Project,
        clipId: String,
        newStartFrame: Long,
        newDurationFrames: Long
    ): Project {
        return updateClip(project, clipId) { clip ->
            val start = newStartFrame.coerceAtLeast(0L)
            val duration = newDurationFrames.coerceAtLeast(1L)
            val deltaFrames = start - clip.startFrame
            val adjustedSource = (
                clip.sourceOffsetFrames + (deltaFrames * clip.speed).toLong()
                ).coerceAtLeast(0L)
            clip.copy(
                startFrame = start,
                durationFrames = duration,
                sourceOffsetFrames = adjustedSource
            )
        }
    }

    fun deleteClip(project: Project, clipId: String): Project {
        return project.copy(
            tracks = project.tracks.map { track ->
                if (track.clips.any { it.id == clipId }) {
                    track.copy(clips = track.clips.filterNot { it.id == clipId })
                } else {
                    track
                }
            }
        )
    }

    fun upsertKeyframe(
        project: Project,
        clipId: String,
        parameterName: String,
        frame: Long,
        value: Float,
        interpolationType: InterpolationType = InterpolationType.Linear,
        handleIn: BezierHandle? = null,
        handleOut: BezierHandle? = null
    ): Project {
        return updateClip(project, clipId) { clip ->
            val existing = clip.keyframes.filterNot {
                it.parameterName == parameterName && it.frame == frame
            }
            val newKeyframe = Keyframe(
                frame = frame,
                parameterName = parameterName,
                value = value,
                interpolationType = interpolationType,
                handleIn = handleIn,
                handleOut = handleOut
            )
            clip.copy(keyframes = (existing + newKeyframe).sortedBy { it.frame })
        }
    }

    fun toggleKeyframe(
        project: Project,
        clipId: String,
        parameterName: String,
        frame: Long,
        value: Float,
        interpolationType: InterpolationType = InterpolationType.Linear,
        handleIn: BezierHandle? = null,
        handleOut: BezierHandle? = null
    ): Project {
        val clip = project.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } ?: return project
        val exists = clip.keyframes.any {
            it.parameterName == parameterName && it.frame == frame
        }
        if (exists) {
            return updateClip(project, clipId) { current ->
                current.copy(
                    keyframes = current.keyframes.filterNot {
                        it.parameterName == parameterName && it.frame == frame
                    }
                )
            }
        }
        return upsertKeyframe(
            project = project,
            clipId = clipId,
            parameterName = parameterName,
            frame = frame,
            value = value,
            interpolationType = interpolationType,
            handleIn = handleIn,
            handleOut = handleOut
        )
    }

    private fun updateClip(project: Project, clipId: String, transform: (Clip) -> Clip): Project {
        return project.copy(
            tracks = project.tracks.map { track ->
                if (track.clips.any { it.id == clipId }) {
                    track.copy(
                        clips = track.clips.map { clip ->
                            if (clip.id == clipId) transform(clip) else clip
                        }
                    )
                } else {
                    track
                }
            }
        )
    }

    private fun uniqueClipId(project: Project, base: String): String {
        val existing = project.tracks.flatMap { it.clips }.map { it.id }.toSet()
        if (base !in existing) return base
        var suffix = 2
        while ("${base}_$suffix" in existing) suffix++
        return "${base}_$suffix"
    }
}
