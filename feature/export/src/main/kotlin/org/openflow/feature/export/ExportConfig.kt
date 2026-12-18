package org.openflow.feature.export

/** Output resolution presets for Media3 export. */
enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    P720("720p", 1280, 720),
    P1080("1080p", 1920, 1080),
    P4K("4K", 3840, 2160)
}

/** Output frame rate presets. */
enum class ExportFps(val label: String, val fps: Int) {
    FPS_30("30", 30),
    FPS_60("60", 60)
}

/** Supported video codecs and their Media3 MIME types. */
enum class ExportCodec(val label: String, val mimeType: String) {
    H264("H.264", "video/avc"),
    H265("H.265", "video/hevc")
}

/** Export settings selected in the export sheet. */
data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.P1080,
    val fps: ExportFps = ExportFps.FPS_30,
    val codec: ExportCodec = ExportCodec.H264,
    val bitrateMbps: Int = 12
) {
    /** Estimated output size in bytes from duration and bitrate. */
    fun estimateBytes(durationSeconds: Double): Long {
        val safeDuration = durationSeconds.coerceAtLeast(0.0)
        return (safeDuration * bitrateMbps * 1_000_000.0 / 8.0).toLong()
    }

    companion object {
        /** Extra headroom required on top of the estimated output size. */
        const val SAFETY_BUFFER_BYTES: Long = 256L * 1024L * 1024L

        fun hasSufficientStorage(freeBytes: Long, estimatedBytes: Long): Boolean =
            freeBytes >= estimatedBytes + SAFETY_BUFFER_BYTES
    }
}

/** Progress and terminal state of a running export. */
data class ExportProgress(
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val outputPath: String? = null,
    val errorMessage: String? = null
)
