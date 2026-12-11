package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Custom ClearPlay thumbnail cache built on MediaMetadataRetriever with two-tier
 * caching (in-memory LRU + JPEG files in app cacheDir) and bounded concurrency.
 */
class ThumbnailCacheManager(private val context: Context) {

    private val cacheDir: File by lazy {
        File(context.cacheDir, "clearplay_thumbs").apply { mkdirs() }
    }

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt().coerceIn(8 * 1024, 32 * 1024),
    ) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.byteCount / 1024
    }

    private val extractionSemaphore = Semaphore(permits = 2)

    suspend fun getVideoThumbnail(
        uriString: String,
        dateModifiedSec: Long = 0L,
        targetWidthPx: Int = 480,
        targetHeightPx: Int = 270,
    ): Bitmap? {
        val key = buildCacheKey(uriString, dateModifiedSec)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            // Check persistent disk cache first
            val diskFile = File(cacheDir, "$key.jpg")
            if (diskFile.exists() && diskFile.length() > 0L) {
                val decoded = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
                if (decoded != null) {
                    memoryCache.put(key, decoded)
                    return@withContext decoded
                }
            }

            // Extract frame via MediaMetadataRetriever with bounded parallelism
            extractionSemaphore.withPermit {
                memoryCache.get(key)?.let { return@withPermit it }
                val extracted = extractFrame(
                    uri = Uri.parse(uriString),
                    targetWidth = targetWidthPx,
                    targetHeight = targetHeightPx,
                )
                if (extracted != null) {
                    memoryCache.put(key, extracted)
                    runCatching {
                        FileOutputStream(diskFile).use { out ->
                            extracted.compress(Bitmap.CompressFormat.JPEG, 84, out)
                        }
                    }
                }
                extracted
            }
        }
    }

    private fun extractFrame(uri: Uri, targetWidth: Int, targetHeight: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            // Sample ~15% into the video (or 2 s minimum when longer than 15 s) to skip black intros
            val sampleTimeUs = when {
                durationMs > 20_000L -> (durationMs * 150L).coerceAtMost(30_000_000L)
                durationMs > 4_000L -> 2_000_000L
                else -> 0L
            }

            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    sampleTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetWidth,
                    targetHeight,
                )
            } else {
                retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }

            frame ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private val seekPreviewCache = LruCache<String, Bitmap>(24)

    /**
     * Extracts a lightweight scaled frame near [positionMs] for the player seek bar preview bubble.
     * Buckets requests to 2-second intervals so scrubbing stays fast and responsive.
     */
    suspend fun getSeekPreviewFrame(
        uriString: String,
        positionMs: Long,
    ): Bitmap? {
        if (uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true) ||
            uriString.startsWith("rtsp://", ignoreCase = true)
        ) {
            return null
        }
        val bucketSec = (positionMs / 2000L).coerceAtLeast(0L)
        val cacheKey = "${uriString.hashCode()}_$bucketSec"
        seekPreviewCache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uriString))
                val timeUs = (bucketSec * 2_000_000L).coerceAtLeast(0L)
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        256,
                        144,
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (frame != null) {
                    seekPreviewCache.put(cacheKey, frame)
                }
                frame
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    suspend fun calculateCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) return@withContext 0L
        cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        seekPreviewCache.evictAll()
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun buildCacheKey(uriString: String, modifiedSec: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$uriString|$modifiedSec".toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
