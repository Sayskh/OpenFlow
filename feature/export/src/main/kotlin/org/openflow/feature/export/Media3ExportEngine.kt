package org.openflow.feature.export

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.openflow.core.model.Project
import org.openflow.engine.media.CompositionBuilder
import java.io.File

/**
 * Runs a Media3 Transformer export for a project and exposes observable progress.
 * All Transformer calls happen on the main thread (required by Media3).
 */
@OptIn(UnstableApi::class)
class Media3ExportEngine(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val _progress = MutableStateFlow(ExportProgress())
    val progress: StateFlow<ExportProgress> = _progress.asStateFlow()

    private var transformer: Transformer? = null
    private var pollJob: Job? = null
    private var outputFile: File? = null

    fun start(project: Project, config: ExportConfig): ExportProgress {
        if (_progress.value.isExporting) return _progress.value
        outputFile = null

        val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: context.filesDir
        if (!outputDir.exists()) outputDir.mkdirs()

        val freeBytes = runCatching { StatFs(outputDir.absolutePath).availableBytes }.getOrDefault(0L)
        val estimatedBytes = config.estimateBytes(project.durationSeconds)
        if (!ExportConfig.hasSufficientStorage(freeBytes, estimatedBytes)) {
            return fail("Not enough free storage for this export.")
        }

        val composition: Composition = try {
            CompositionBuilder.build(project)
        } catch (e: Exception) {
            return fail("Cannot export this timeline: ${e.message ?: "no media sources"}")
        }

        val file = File(outputDir, "openflow_export_${System.currentTimeMillis()}.mp4")
        outputFile = file

        val engine = Transformer.Builder(context)
            .setVideoMimeType(config.codec.mimeType)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    pollJob?.cancel()
                    _progress.value = ExportProgress(
                        isExporting = false,
                        progress = 1f,
                        outputPath = file.absolutePath
                    )
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    pollJob?.cancel()
                    _progress.value = ExportProgress(
                        isExporting = false,
                        errorMessage = "Export failed: ${exportException.errorCodeName}"
                    )
                }
            })
            .build()
        transformer = engine
        _progress.value = ExportProgress(isExporting = true, progress = 0f)

        try {
            engine.start(composition, file.absolutePath)
        } catch (e: Exception) {
            transformer = null
            return fail("Export failed to start: ${e.message ?: "unknown error"}")
        }

        pollJob?.cancel()
        pollJob = scope.launch {
            val holder = ProgressHolder()
            while (isActive && _progress.value.isExporting) {
                val state = runCatching { engine.getProgress(holder) }.getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _progress.value = _progress.value.copy(
                        progress = (holder.progress / 100f).coerceIn(0f, 1f)
                    )
                }
                delay(150)
            }
        }
        return _progress.value
    }

    fun cancel() {
        pollJob?.cancel()
        transformer?.let { runCatching { it.cancel() } }
        transformer = null
        if (_progress.value.isExporting) {
            _progress.value = _progress.value.copy(isExporting = false)
        }
    }

    fun reset() {
        pollJob?.cancel()
        transformer = null
        outputFile = null
        _progress.value = ExportProgress()
    }

    private fun fail(message: String): ExportProgress {
        _progress.value = ExportProgress(isExporting = false, errorMessage = message)
        return _progress.value
    }
}
