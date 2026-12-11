package com.example.player.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.enhance.EnhanceRenderPlan
import com.example.domain.share.VideoExportState
import com.example.player.enhance.ClearPlayEnhanceGlEffect
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Exports a real GPU-enhanced MP4 copy of a local video using AndroidX Media3 Transformer
 * and ClearPlay's custom OpenGL ES shader (ClearPlayEnhanceGlEffect).
 *
 * Strictly honest: names and labels the export as "Upscaled from WxH", never "native 4K".
 * Saves into Movies/ClearPlay using zero-permission MediaStore (API 29+).
 */
@OptIn(UnstableApi::class)
class EnhancedVideoExporter(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null
    private var tempOutputFile: File? = null

    private val _state = MutableStateFlow(VideoExportState())
    val state: StateFlow<VideoExportState> = _state.asStateFlow()

    fun startExport(
        sourceUriString: String,
        title: String,
        sourceWidth: Int,
        sourceHeight: Int,
        renderPlan: EnhanceRenderPlan,
        onCompleted: () -> Unit,
    ) {
        if (_state.value.isExporting) return

        val safeTitle = title
            .replace(Regex("""[^A-Za-z0-9._-]+"""), "_")
            .trim('_')
            .take(28)
            .ifBlank { "ClearPlay" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val targetW = renderPlan.renderWidth.coerceAtLeast(sourceWidth).coerceAtLeast(1280)
        val targetH = renderPlan.renderHeight.coerceAtLeast(sourceHeight).coerceAtLeast(720)
        val displayName = "${safeTitle}_Enhanced_${targetH}p_$stamp.mp4"

        val cacheOut = File(context.cacheDir, "clearplay_export_$stamp.mp4")
        tempOutputFile = cacheOut

        val sourceLabel = if (sourceWidth > 0 && sourceHeight > 0) {
            "${sourceWidth}×${sourceHeight}"
        } else {
            "Original"
        }
        val targetLabel = "Upscaled from $sourceLabel → ${targetW}×${targetH}"

        _state.value = VideoExportState(
            isExporting = true,
            progressPercent = 0,
            targetLabel = targetLabel,
            sourceLabel = sourceLabel,
            outputDisplayName = displayName,
            outputUriString = null,
            errorMessage = null,
            completed = false,
        )

        val videoEffects = if (renderPlan.requiresGpuPipeline) {
            val exportParams = renderPlan.shaderParams.copy(compareEnabled = false)
            listOf(
                ClearPlayEnhanceGlEffect(
                    targetWidth = targetW,
                    targetHeight = targetH,
                    paramsRef = AtomicReference(exportParams),
                    onShaderError = {},
                ),
            )
        } else {
            emptyList()
        }

        val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(sourceUriString)))
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        progressJob?.cancel()
                        activeTransformer = null
                        scope.launch {
                            val savedUri = withContext(Dispatchers.IO) {
                                publishToMoviesClearPlay(cacheOut, displayName)
                            }
                            runCatching { cacheOut.delete() }
                            if (savedUri != null) {
                                _state.update {
                                    it.copy(
                                        isExporting = false,
                                        progressPercent = 100,
                                        outputUriString = savedUri,
                                        completed = true,
                                        errorMessage = null,
                                    )
                                }
                                onCompleted()
                            } else {
                                _state.update {
                                    it.copy(
                                        isExporting = false,
                                        errorMessage = "Export finished, but could not save to Movies/ClearPlay.",
                                    )
                                }
                            }
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        progressJob?.cancel()
                        activeTransformer = null
                        runCatching { cacheOut.delete() }
                        _state.update {
                            it.copy(
                                isExporting = false,
                                completed = false,
                                errorMessage = exportException.localizedMessage
                                    ?: "Hardware encoder could not export this format.",
                            )
                        }
                    }
                },
            )
            .build()

        activeTransformer = transformer
        runCatching {
            transformer.start(editedItem, cacheOut.absolutePath)
        }.onFailure { err ->
            activeTransformer = null
            runCatching { cacheOut.delete() }
            _state.update {
                it.copy(
                    isExporting = false,
                    errorMessage = err.localizedMessage ?: "Failed to start export.",
                )
            }
            return
        }

        val progressHolder = ProgressHolder()
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && activeTransformer != null) {
                delay(350)
                val stateCode = activeTransformer?.getProgress(progressHolder)
                if (stateCode == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _state.update {
                        it.copy(progressPercent = progressHolder.progress.coerceIn(0, 99))
                    }
                }
            }
        }
    }

    fun cancelExport() {
        progressJob?.cancel()
        progressJob = null
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        runCatching { tempOutputFile?.delete() }
        tempOutputFile = null
        _state.value = VideoExportState()
    }

    fun clearStatus() {
        if (!_state.value.isExporting) {
            _state.value = VideoExportState()
        }
    }

    private fun publishToMoviesClearPlay(sourceFile: File, displayName: String): String? {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClearPlay")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = runCatching {
                resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return null

            val copied = runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                true
            }.getOrDefault(false)

            if (copied) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                runCatching { resolver.update(uri, values, null, null) }
                uri.toString()
            } else {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.cacheDir,
                "ClearPlay",
            ).apply { mkdirs() }
            val dest = File(dir, displayName)
            runCatching {
                sourceFile.copyTo(dest, overwrite = true)
                Uri.fromFile(dest).toString()
            }.getOrNull()
        }
    }
}
