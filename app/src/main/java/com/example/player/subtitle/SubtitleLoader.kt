package com.example.player.subtitle

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.SafFolderEntity
import com.example.domain.subtitle.SubtitleParser
import com.example.domain.subtitle.SubtitleTrackData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val SubtitleExtensions = setOf("srt", "ass", "ssa", "vtt", "sub")

class SubtitleLoader(private val context: Context) {

    suspend fun loadFromUri(uri: Uri): SubtitleTrackData? = withContext(Dispatchers.IO) {
        val fileName = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.name
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "subtitle.srt"

        val content = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull() ?: return@withContext null

        SubtitleParser.parse(content, fileName)
    }

    /**
     * Auto-detects sidecar subtitle files with the same base name as the video
     * inside user-added SAF folders or direct file paths.
     */
    suspend fun autoDetectSidecarSubtitle(
        videoUriString: String,
        videoFileName: String,
        safFolders: List<SafFolderEntity>,
    ): SubtitleTrackData? = withContext(Dispatchers.IO) {
        val baseName = videoFileName.substringBeforeLast('.').trim()
        if (baseName.isBlank()) return@withContext null

        // 1. Check direct file:// sibling if applicable
        val uri = Uri.parse(videoUriString)
        if (uri.scheme == "file") {
            val videoFile = uri.path?.let { File(it) }
            val parent = videoFile?.parentFile
            if (parent != null && parent.isDirectory) {
                for (ext in SubtitleExtensions) {
                    val candidate = File(parent, "$baseName.$ext")
                    if (candidate.exists() && candidate.isFile) {
                        val text = runCatching { candidate.readText(Charsets.UTF_8) }.getOrNull()
                        if (!text.isNullOrBlank()) {
                            return@withContext SubtitleParser.parse(text, candidate.name)
                        }
                    }
                }
            }
        }

        // 2. Check registered SAF folders for matching sidecar subtitle file
        for (folder in safFolders) {
            val root = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(folder.treeUriString)) }.getOrNull()
                ?: continue
            val match = findSidecarInTree(root, baseName, depth = 0)
            if (match != null) {
                val loaded = loadFromUri(match.uri)
                if (loaded != null) return@withContext loaded
            }
        }

        null
    }

    private fun findSidecarInTree(dir: DocumentFile, targetBaseName: String, depth: Int): DocumentFile? {
        if (depth > 3) return null
        val files = runCatching { dir.listFiles() }.getOrNull() ?: return null
        for (file in files) {
            val name = file.name ?: continue
            if (file.isFile) {
                val ext = name.substringAfterLast('.', "").lowercase()
                val fileBase = name.substringBeforeLast('.').trim()
                if (ext in SubtitleExtensions &&
                    (fileBase.equals(targetBaseName, ignoreCase = true) ||
                        fileBase.startsWith("$targetBaseName.", ignoreCase = true))
                ) {
                    return file
                }
            } else if (file.isDirectory) {
                val nested = findSidecarInTree(file, targetBaseName, depth + 1)
                if (nested != null) return nested
            }
        }
        return null
    }
}
