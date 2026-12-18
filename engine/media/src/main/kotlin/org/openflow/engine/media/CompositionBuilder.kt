package org.openflow.engine.media

import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import org.openflow.core.model.Clip
import org.openflow.core.model.Project
import org.openflow.core.model.TrackType
import org.openflow.engine.render.OpenFlowGlEffect
import org.openflow.engine.render.ShaderEffectRegistry

/**
 * Maps an OpenFlow [Project] timeline into a Media3 [Composition].
 * Video and audio tracks become independent sequences while clip timing,
 * source offsets, and enabled render effects are preserved per item.
 */
object CompositionBuilder {

    fun build(project: Project): Composition {
        val videoItems = mutableListOf<EditedMediaItem>()
        val audioItems = mutableListOf<EditedMediaItem>()

        project.tracks.sortedBy { it.zIndex }.forEach { track ->
            track.clips
                .sortedWith(compareBy<Clip> { it.startFrame }.thenBy { it.id })
                .forEach { clip ->
                    val uri = clip.sourceUri?.takeIf { it.isNotBlank() } ?: return@forEach
                    val item = buildEditedMediaItem(project, clip, uri, isAudioTrack = track.type == TrackType.Audio)
                    if (track.type == TrackType.Audio) {
                        audioItems += item
                    } else {
                        videoItems += item
                    }
                }
        }

        val sequences = buildList {
            if (videoItems.isNotEmpty()) add(EditedMediaItemSequence(videoItems))
            if (audioItems.isNotEmpty()) add(EditedMediaItemSequence(audioItems))
        }
        require(sequences.isNotEmpty()) { "Project has no clips with media sources to export" }
        return Composition.Builder(sequences).build()
    }

    private fun buildEditedMediaItem(
        project: Project,
        clip: Clip,
        uri: String,
        isAudioTrack: Boolean
    ): EditedMediaItem {
        val fps = project.fps.coerceAtLeast(1.0)
        val startMs = ((clip.sourceOffsetFrames / fps) * 1000.0).toLong().coerceAtLeast(0L)
        val endMs = (((clip.sourceOffsetFrames + clip.durationFrames) / fps) * 1000.0).toLong()
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs.coerceAtLeast(startMs + 1L))
                    .build()
            )
            .build()
        val videoEffects = if (isAudioTrack) {
            emptyList()
        } else {
            buildVideoEffects(clip)
        }
        return EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), videoEffects))
            .setRemoveVideo(isAudioTrack)
            .build()
    }

    private fun buildVideoEffects(clip: Clip) = clip.effects
        .filter { it.isEnabled }
        .mapNotNull { effect ->
            val descriptor = shaderDescriptors.firstOrNull { it.id == effect.id }
                ?: return@mapNotNull null
            OpenFlowGlEffect(
                descriptor = descriptor,
                uniforms = ShaderEffectRegistry.uniformsFor(effect)
            )
        }

    private val shaderDescriptors by lazy {
        ShaderEffectRegistry.builtInDescriptors()
    }
}
