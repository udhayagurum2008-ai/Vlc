package com.example.player.capture

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.domain.watchflow.ScreenshotCaptureResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Captures a high-quality PNG frame of the currently playing video and stores it in
 * Pictures/ClearPlay via zero-permission MediaStore (API 29+) or app-specific Pictures
 * directory on API 26–28 (strictly Play Policy compliant, no storage permissions required).
 */
object FrameScreenshotCapturer {

    @OptIn(UnstableApi::class)
    suspend fun captureFrame(
        context: Context,
        playerView: PlayerView?,
        mediaUriString: String,
        positionMs: Long,
        title: String,
    ): ScreenshotCaptureResult {
        // 1. Prefer live rendered GPU/Surface frame via PixelCopy (captures enhanced output too!)
        val surfaceBitmap = captureFromPlayerView(playerView)

        // 2. Fallback to MediaMetadataRetriever for non-SurfaceView or paused/detached surfaces
        val bitmap = surfaceBitmap ?: withContext(Dispatchers.IO) {
            captureFromRetriever(context, mediaUriString, positionMs)
        } ?: return ScreenshotCaptureResult(
            success = false,
            message = "Unable to capture frame from this video source.",
        )

        return withContext(Dispatchers.IO) {
            saveBitmapToPictures(context, bitmap, title).also {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun captureFromPlayerView(playerView: PlayerView?): Bitmap? {
        val surface = playerView?.videoSurfaceView ?: return null
        if (surface is TextureView) {
            return withContext(Dispatchers.Main) {
                runCatching { surface.bitmap }.getOrNull()
            }
        }
        if (surface is SurfaceView && surface.width > 0 && surface.height > 0 && surface.holder.surface.isValid) {
            return withContext(Dispatchers.Main) {
                val width = surface.width.coerceAtMost(3840)
                val height = surface.height.coerceAtMost(2160)
                val target = runCatching {
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                }.getOrNull() ?: return@withContext null

                suspendCancellableCoroutine { cont ->
                    runCatching {
                        PixelCopy.request(
                            surface,
                            target,
                            { copyResult ->
                                if (cont.isActive) {
                                    if (copyResult == PixelCopy.SUCCESS) {
                                        cont.resume(target)
                                    } else {
                                        target.recycle()
                                        cont.resume(null)
                                    }
                                } else {
                                    target.recycle()
                                }
                            },
                            Handler(Looper.getMainLooper()),
                        )
                    }.onFailure {
                        target.recycle()
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }
        return null
    }

    private fun captureFromRetriever(
        context: Context,
        mediaUriString: String,
        positionMs: Long,
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(mediaUriString)
            if (mediaUriString.startsWith("http://") || mediaUriString.startsWith("https://")) {
                retriever.setDataSource(mediaUriString, emptyMap())
            } else {
                retriever.setDataSource(context, uri)
            }
            retriever.getFrameAtTime(
                (positionMs.coerceAtLeast(0L)) * 1_000L,
                MediaMetadataRetriever.OPTION_CLOSEST,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveBitmapToPictures(
        context: Context,
        bitmap: Bitmap,
        title: String,
    ): ScreenshotCaptureResult {
        val safeTitle = title
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .take(32)
            .ifBlank { "ClearPlay" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${safeTitle}_$stamp.png"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ClearPlay")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = runCatching {
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()

            if (insertedUri == null) {
                ScreenshotCaptureResult(
                    success = false,
                    message = "Could not create image in Pictures/ClearPlay.",
                )
            } else {
                val wrote = runCatching {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: false
                }.getOrDefault(false)

                if (wrote) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    runCatching { resolver.update(insertedUri, values, null, null) }
                    ScreenshotCaptureResult(
                        success = true,
                        savedUriString = insertedUri.toString(),
                        displayName = fileName,
                        message = "Saved to Pictures/ClearPlay/$fileName",
                    )
                } else {
                    runCatching { resolver.delete(insertedUri, null, null) }
                    ScreenshotCaptureResult(
                        success = false,
                        message = "Failed to encode screenshot PNG.",
                    )
                }
            }
        } else {
            // API 26–28: save to app-specific external Pictures directory (zero runtime permission needed)
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir,
                "ClearPlay",
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            val wrote = runCatching {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }.getOrDefault(false)
            if (wrote) {
                ScreenshotCaptureResult(
                    success = true,
                    savedUriString = Uri.fromFile(file).toString(),
                    displayName = fileName,
                    message = "Saved screenshot: $fileName",
                )
            } else {
                ScreenshotCaptureResult(
                    success = false,
                    message = "Failed to save screenshot file.",
                )
            }
        }
    }
}
