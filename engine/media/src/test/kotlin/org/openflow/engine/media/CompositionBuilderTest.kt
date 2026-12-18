package org.openflow.engine.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.openflow.core.model.Clip
import org.openflow.core.model.Effect
import org.openflow.core.model.EffectType
import org.openflow.core.model.Project
import org.openflow.core.model.Track
import org.openflow.core.model.TrackType
import org.openflow.engine.render.OpenFlowGlEffect
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompositionBuilderTest {

    @Test
    fun mapsMultiClipProjectAndEnabledEffectsToCompositionSequences() {
        val videoTrack = Track(
            id = "video",
            name = "Video",
            type = TrackType.Video,
            zIndex = 0,
            clips = listOf(
                Clip(
                    id = "clip_b",
                    trackId = "video",
                    startFrame = 60L,
                    durationFrames = 30L,
                    sourceUri = "content://video/b.mp4"
                ),
                Clip(
                    id = "clip_a",
                    trackId = "video",
                    startFrame = 0L,
                    durationFrames = 60L,
                    sourceOffsetFrames = 15L,
                    sourceUri = "content://video/a.mp4",
                    effects = listOf(
                        Effect(
                            id = "vignette",
                            name = "Vignette",
                            type = EffectType.Shader,
                            parameters = mapOf("radius" to 0.5f)
                        ),
                        Effect(
                            id = "color_adjust",
                            name = "Color Adjust",
                            type = EffectType.Shader,
                            isEnabled = false
                        )
                    )
                )
            )
        )
        val audioTrack = Track(
            id = "audio",
            name = "Audio",
            type = TrackType.Audio,
            zIndex = 1,
            clips = listOf(
                Clip(
                    id = "audio_1",
                    trackId = "audio",
                    startFrame = 0L,
                    durationFrames = 90L,
                    sourceUri = "content://audio/music.mp3"
                )
            )
        )
        val project = Project(
            id = "project",
            name = "Export Test",
            width = 1920,
            height = 1080,
            fps = 30.0,
            durationFrames = 90L,
            tracks = listOf(videoTrack, audioTrack)
        )

        val composition = CompositionBuilder.build(project)

        assertEquals(2, composition.sequences.size)
        val videoSequence = composition.sequences[0]
        assertEquals(2, videoSequence.editedMediaItems.size)
        val first = videoSequence.editedMediaItems[0]
        assertEquals("content://video/a.mp4", first.mediaItem.localConfiguration?.uri?.toString())
        assertEquals(500L, first.mediaItem.clippingConfiguration.startPositionMs)
        assertEquals(2500L, first.mediaItem.clippingConfiguration.endPositionMs)
        val effects = first.effects.videoEffects
        assertEquals(1, effects.size)
        val glEffect = effects[0] as OpenFlowGlEffect
        assertEquals("vignette", glEffect.descriptor.id)
        assertEquals(0.5f, glEffect.uniforms["radius"])

        val audioSequence = composition.sequences[1]
        assertEquals(1, audioSequence.editedMediaItems.size)
        assertEquals(
            "content://audio/music.mp3",
            audioSequence.editedMediaItems[0].mediaItem.localConfiguration?.uri?.toString()
        )
        assertTrue(audioSequence.editedMediaItems[0].removeVideo)
    }
}
