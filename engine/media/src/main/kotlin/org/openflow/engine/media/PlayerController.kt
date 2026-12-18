package org.openflow.engine.media

import android.view.SurfaceView
import kotlinx.coroutines.flow.StateFlow
import org.openflow.core.model.Effect

/**
 * Controller interface defining video playback operations and observable state.
 */
interface PlayerController {
    val currentFrame: StateFlow<Long>
    val playbackState: StateFlow<PlaybackState>
    val isPlaying: StateFlow<Boolean>
    val videoDimensions: StateFlow<Pair<Int, Int>>

    /** True when this controller can render into an Android SurfaceView. */
    val supportsVideoSurface: Boolean get() = false

    fun prepare(uri: String)
    fun play()
    fun pause()
    fun seekToFrame(frame: Long, fps: Int)
    fun seekToMillisecond(ms: Long)
    fun setPlaybackSpeed(speed: Float)

    /** Attaches or detaches (null) the preview surface. No-op for controllers without video output. */
    fun setVideoSurfaceView(surfaceView: SurfaceView?) = Unit

    /** Updates the GL effects applied to the preview pipeline. No-op when unsupported. */
    fun setVideoEffects(effects: List<Effect>) = Unit

    fun release()
}
