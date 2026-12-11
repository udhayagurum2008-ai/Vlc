package com.example.data.media

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.MediaBookmarkDao
import com.example.data.local.MediaBookmarkEntity
import com.example.data.local.MediaMetadataDao
import com.example.data.local.MediaMetadataEntity
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SafFileEntity
import com.example.data.local.SafFolderEntity
import com.example.data.local.SafSourceDao
import com.example.data.local.SavedStreamDao
import com.example.data.local.SavedStreamEntity
import com.example.domain.capability.CapabilityCalculator
import com.example.domain.model.MediaDetailedInfo
import com.example.domain.model.MediaFolder
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaType
import com.example.domain.model.PlaylistSummary
import com.example.domain.model.SavedStream
import com.example.domain.watchflow.MediaBookmark
import com.example.domain.watchflow.WatchFlowCalculator
import com.example.domain.watchflow.WatchRecordSnapshot
import com.example.domain.watchflow.WatchStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val SupportedVideoExtensions = setOf(
    "mp4", "mkv", "avi", "mov", "webm", "flv", "ts", "m2ts", "3gp", "mpeg", "mpg", "wmv", "m4v",
)

private val SupportedAudioExtensions = setOf(
    "mp3", "aac", "flac", "ogg", "opus", "wav", "m4a", "wma",
)

class MediaLibraryRepository(
    private val context: Context,
    private val metadataDao: MediaMetadataDao,
    private val playlistDao: PlaylistDao,
    private val safSourceDao: SafSourceDao,
    private val savedStreamDao: SavedStreamDao,
    private val bookmarkDao: MediaBookmarkDao,
) {

    val metadataMapFlow: Flow<Map<String, MediaMetadataEntity>> = metadataDao.observeAll()
        .map { list -> list.associateBy { it.uriString } }

    val watchStatsFlow: Flow<WatchStatsSummary> = combine(
        metadataDao.observeAll(),
        bookmarkDao.observeTotalCount(),
    ) { rows, bookmarkCount ->
        val snapshots = rows.map {
            WatchRecordSnapshot(
                uriString = it.uriString,
                lastPositionMs = it.lastPositionMs,
                durationMs = it.durationMs,
                playCount = it.playCount,
                totalWatchedMs = it.totalWatchedMs,
                isFavorite = it.isFavorite,
                isWatchLater = it.isWatchLater,
            )
        }
        WatchFlowCalculator.computeWatchStats(snapshots, bookmarkCount)
    }

    val safFoldersFlow: Flow<List<SafFolderEntity>> = safSourceDao.observeSafFolders()
    val safFilesFlow: Flow<List<SafFileEntity>> = safSourceDao.observeSafFiles()

    val playlistsFlow: Flow<List<PlaylistSummary>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistItems(),
    ) { playlists, items ->
        val byPlaylist = items.groupBy { it.playlistId }
        playlists.map { pl ->
            val plItems = byPlaylist[pl.id].orEmpty()
            PlaylistSummary(
                id = pl.id,
                name = pl.name,
                createdAtMs = pl.createdAtMs,
                itemCount = plItems.size,
                coverUriString = plItems.firstOrNull()?.mediaUriString,
            )
        }
    }

    val playlistItemsMapFlow: Flow<Map<Long, List<String>>> = playlistDao.observeAllPlaylistItems()
        .map { items -> items.groupBy({ it.playlistId }, { it.mediaUriString }) }

    val savedStreamsFlow: Flow<List<SavedStream>> = savedStreamDao.observeStreams().map { list ->
        list.map { entity ->
            SavedStream(
                id = entity.id,
                url = entity.url,
                title = entity.title,
                lastPlayedAtMs = entity.lastPlayedAtMs,
            )
        }
    }

    suspend fun scanDeviceVideos(
        safFolders: List<SafFolderEntity>,
        safFiles: List<SafFileEntity>,
        hasMediaPermission: Boolean,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, MediaItem>()

        if (hasMediaPermission) {
            queryMediaStoreVideos().forEach { item ->
                result[item.uriString] = item
            }
        }

        // Scan SAF folders added via OpenDocumentTree (works with zero media permission)
        safFolders.forEach { folder ->
            scanSafTree(Uri.parse(folder.treeUriString), folder.displayName, MediaType.VIDEO)
                .forEach { item -> result.putIfAbsent(item.uriString, item) }
        }

        // Include individually opened SAF video files
        safFiles.filter { isVideoFile(it.fileName, it.mimeType) }.forEach { safFile ->
            val item = buildSafMediaItem(safFile, MediaType.VIDEO)
            result.putIfAbsent(item.uriString, item)
        }

        result.values.toList()
    }

    suspend fun scanDeviceAudio(
        safFolders: List<SafFolderEntity>,
        safFiles: List<SafFileEntity>,
        hasAudioPermission: Boolean,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, MediaItem>()

        if (hasAudioPermission) {
            queryMediaStoreAudio().forEach { item ->
                result[item.uriString] = item
            }
        }

        safFolders.forEach { folder ->
            scanSafTree(Uri.parse(folder.treeUriString), folder.displayName, MediaType.AUDIO)
                .forEach { item -> result.putIfAbsent(item.uriString, item) }
        }

        safFiles.filter { isAudioFile(it.fileName, it.mimeType) }.forEach { safFile ->
            val item = buildSafMediaItem(safFile, MediaType.AUDIO)
            result.putIfAbsent(item.uriString, item)
        }

        result.values.toList()
    }

    private fun queryMediaStoreVideos(): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val displayName = cursor.getString(nameCol) ?: "Video $id"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val width = cursor.getInt(widthCol)
                    val height = cursor.getInt(heightCol)
                    val folderName = cursor.getString(bucketCol)?.takeIf { it.isNotBlank() } ?: "Videos"
                    val folderPath = if (relPathCol >= 0) {
                        cursor.getString(relPathCol)?.trimEnd('/') ?: folderName
                    } else {
                        folderName
                    }
                    items.add(
                        MediaItem(
                            id = "ms_v_$id",
                            uriString = uri.toString(),
                            title = title,
                            fileName = displayName,
                            folderName = folderName,
                            folderPath = folderPath,
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            width = width,
                            height = height,
                            mimeType = cursor.getString(mimeCol) ?: "video/*",
                            dateAddedSec = cursor.getLong(dateAddedCol),
                            dateModifiedSec = cursor.getLong(dateModCol),
                            mediaType = MediaType.VIDEO,
                            resolutionBadge = CapabilityCalculator.classifyResolution(width, height),
                        ),
                    )
                }
            }
        }
        return items
    }

    private fun queryMediaStoreAudio(): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val displayName = cursor.getString(nameCol) ?: "Audio $id"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val artist = cursor.getString(artistCol)?.takeUnless { it == "<unknown>" }.orEmpty()
                    val album = cursor.getString(albumCol)?.takeUnless { it == "<unknown>" }.orEmpty()
                    items.add(
                        MediaItem(
                            id = "ms_a_$id",
                            uriString = uri.toString(),
                            title = title,
                            fileName = displayName,
                            folderName = album.ifBlank { "Audio" },
                            folderPath = album.ifBlank { "Audio" },
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            mimeType = cursor.getString(mimeCol) ?: "audio/*",
                            dateAddedSec = cursor.getLong(dateAddedCol),
                            dateModifiedSec = cursor.getLong(dateModCol),
                            mediaType = MediaType.AUDIO,
                            artist = artist,
                            album = album,
                        ),
                    )
                }
            }
        }
        return items
    }

    private fun scanSafTree(
        treeUri: Uri,
        rootName: String,
        targetType: MediaType,
    ): List<MediaItem> {
        val root = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: return emptyList()
        val found = mutableListOf<MediaItem>()

        fun traverse(dir: DocumentFile, currentPath: String, depth: Int) {
            if (depth > 4) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (child in children) {
                val name = child.name ?: continue
                if (child.isDirectory) {
                    traverse(child, "$currentPath/$name", depth + 1)
                } else if (child.isFile) {
                    val mime = child.type.orEmpty()
                    val matches = when (targetType) {
                        MediaType.VIDEO -> isVideoFile(name, mime)
                        MediaType.AUDIO -> isAudioFile(name, mime)
                    }
                    if (matches) {
                        val folderName = currentPath.substringAfterLast('/')
                        found.add(
                            MediaItem(
                                id = "saf_${child.uri.toString().hashCode()}",
                                uriString = child.uri.toString(),
                                title = name.substringBeforeLast('.'),
                                fileName = name,
                                folderName = folderName.ifBlank { rootName },
                                folderPath = currentPath,
                                durationMs = 0L,
                                sizeBytes = child.length().coerceAtLeast(0L),
                                mimeType = mime.ifBlank {
                                    if (targetType == MediaType.VIDEO) "video/*" else "audio/*"
                                },
                                dateAddedSec = child.lastModified() / 1000L,
                                dateModifiedSec = child.lastModified() / 1000L,
                                mediaType = targetType,
                                isSafItem = true,
                            ),
                        )
                    }
                }
            }
        }

        traverse(root, rootName, 0)
        return found
    }

    private fun buildSafMediaItem(entity: SafFileEntity, type: MediaType): MediaItem {
        return MediaItem(
            id = "saf_f_${entity.uriString.hashCode()}",
            uriString = entity.uriString,
            title = entity.fileName.substringBeforeLast('.'),
            fileName = entity.fileName,
            folderName = "Opened Files",
            folderPath = "Opened Files",
            durationMs = 0L,
            sizeBytes = entity.sizeBytes,
            mimeType = entity.mimeType,
            dateAddedSec = entity.addedAtMs / 1000L,
            dateModifiedSec = entity.addedAtMs / 1000L,
            mediaType = type,
            isSafItem = true,
        )
    }

    fun groupFolders(videos: List<MediaItem>): List<MediaFolder> {
        return videos.groupBy { it.folderPath.ifBlank { it.folderName } }
            .map { (path, items) ->
                MediaFolder(
                    name = items.first().folderName.ifBlank { path.substringAfterLast('/') },
                    path = path,
                    itemCount = items.size,
                    totalDurationMs = items.sumOf { it.durationMs },
                    totalSizeBytes = items.sumOf { it.sizeBytes },
                    previewUriString = items.firstOrNull()?.uriString,
                    isSafFolder = items.any { it.isSafItem },
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun inspectDetailedInfo(item: MediaItem): MediaDetailedInfo = withContext(Dispatchers.IO) {
        val uri = Uri.parse(item.uriString)
        var videoCodec = "Unknown"
        val audioTracks = mutableListOf<String>()
        var frameRate: Float? = null
        var bitrate: Long? = null
        var isHdr = item.isHdr
        var resolvedWidth = item.width
        var resolvedHeight = item.height
        var resolvedDuration = item.durationMs

        val extractor = MediaExtractor()
        runCatching {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    videoCodec = friendlyCodecName(mime)
                    if (format.containsKey(MediaFormat.KEY_WIDTH)) {
                        resolvedWidth = format.getInteger(MediaFormat.KEY_WIDTH)
                    }
                    if (format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        resolvedHeight = format.getInteger(MediaFormat.KEY_HEIGHT)
                    }
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        frameRate = runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                            .getOrElse { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                    }
                    if (format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                        val transfer = format.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                        if (transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG) {
                            isHdr = true
                        }
                    }
                } else if (mime.startsWith("audio/")) {
                    val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        "${format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)}ch"
                    } else {
                        ""
                    }
                    val lang = if (format.containsKey(MediaFormat.KEY_LANGUAGE)) {
                        format.getString(MediaFormat.KEY_LANGUAGE)?.uppercase().orEmpty()
                    } else {
                        ""
                    }
                    val label = listOf(friendlyCodecName(mime), channels, lang)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    audioTracks.add(label)
                }
            }
        }
        runCatching { extractor.release() }

        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            if (resolvedDuration <= 0L) {
                resolvedDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            }
            if (resolvedWidth <= 0) {
                resolvedWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
            }
            if (resolvedHeight <= 0) {
                resolvedHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
            }
        }
        runCatching { retriever.release() }

        val container = item.fileName.substringAfterLast('.', "").uppercase().ifBlank {
            item.mimeType.substringAfterLast('/').uppercase().ifBlank { "MEDIA" }
        }

        val enrichedItem = item.copy(
            width = resolvedWidth,
            height = resolvedHeight,
            durationMs = resolvedDuration,
            isHdr = isHdr,
            resolutionBadge = CapabilityCalculator.classifyResolution(resolvedWidth, resolvedHeight),
        )

        MediaDetailedInfo(
            mediaItem = enrichedItem,
            videoCodec = if (item.mediaType == MediaType.AUDIO) "Audio only" else videoCodec,
            audioTracksSummary = if (audioTracks.isEmpty()) "Standard audio" else audioTracks.joinToString(" • "),
            frameRateFps = frameRate,
            bitrateBps = bitrate,
            isHdr = isHdr,
            containerFormat = container,
        )
    }

    suspend fun toggleFavorite(uriString: String) {
        val current = metadataDao.getByUri(uriString)
        if (current == null) {
            metadataDao.upsert(MediaMetadataEntity(uriString = uriString, isFavorite = true))
        } else {
            metadataDao.setFavorite(uriString, !current.isFavorite)
        }
    }

    suspend fun toggleWatchLater(uriString: String) {
        val current = metadataDao.getByUri(uriString)
        if (current == null) {
            metadataDao.upsert(MediaMetadataEntity(uriString = uriString, isWatchLater = true))
        } else {
            metadataDao.setWatchLater(uriString, !current.isWatchLater)
        }
    }

    suspend fun markAsWatched(uriString: String, durationMs: Long) {
        val current = metadataDao.getByUri(uriString)
        val effectiveDuration = durationMs.coerceAtLeast(current?.durationMs ?: 1L)
        val updated = (current ?: MediaMetadataEntity(uriString = uriString)).copy(
            lastPositionMs = effectiveDuration,
            durationMs = effectiveDuration,
            playCount = (current?.playCount ?: 0).coerceAtLeast(1),
            lastPlayedAtMs = System.currentTimeMillis(),
            isWatchLater = false,
        )
        metadataDao.upsert(updated)
    }

    suspend fun resetWatchProgress(uriString: String) {
        val current = metadataDao.getByUri(uriString)
        if (current != null) {
            metadataDao.resetProgress(uriString)
        }
    }

    suspend fun addWatchDuration(uriString: String, deltaMs: Long) {
        if (deltaMs <= 0L) return
        val current = metadataDao.getByUri(uriString)
        if (current == null) {
            metadataDao.upsert(
                MediaMetadataEntity(
                    uriString = uriString,
                    totalWatchedMs = deltaMs,
                    lastPlayedAtMs = System.currentTimeMillis(),
                ),
            )
        } else {
            metadataDao.addWatchDuration(uriString, deltaMs)
        }
    }

    fun observeBookmarksForMedia(uriString: String): Flow<List<MediaBookmark>> {
        return bookmarkDao.observeForMedia(uriString).map { entities ->
            entities.map { entity ->
                MediaBookmark(
                    id = entity.id,
                    mediaUriString = entity.mediaUriString,
                    positionMs = entity.positionMs,
                    label = entity.label,
                    createdAtMs = entity.createdAtMs,
                )
            }
        }
    }

    suspend fun addBookmark(uriString: String, positionMs: Long, label: String): Long {
        return bookmarkDao.insert(
            MediaBookmarkEntity(
                mediaUriString = uriString,
                positionMs = positionMs.coerceAtLeast(0L),
                label = label.trim().ifBlank { "Scene Bookmark" },
                createdAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }

    suspend fun recordPlaybackProgress(uriString: String, positionMs: Long, durationMs: Long) {
        val current = metadataDao.getByUri(uriString)
        val updated = (current ?: MediaMetadataEntity(uriString = uriString)).copy(
            lastPositionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(current?.durationMs ?: 0L),
            playCount = (current?.playCount ?: 0) + if (current == null || System.currentTimeMillis() - current.lastPlayedAtMs > 10_000L) 1 else 0,
            lastPlayedAtMs = System.currentTimeMillis(),
        )
        metadataDao.upsert(updated)
    }

    suspend fun getSavedMetadata(uriString: String): MediaMetadataEntity? {
        return metadataDao.getByUri(uriString)
    }

    suspend fun setPreferredEnhanceMode(uriString: String, mode: String) {
        val current = metadataDao.getByUri(uriString)
        if (current == null) {
            metadataDao.upsert(MediaMetadataEntity(uriString = uriString, preferredEnhanceMode = mode))
        } else {
            metadataDao.setPreferredEnhanceMode(uriString, mode)
        }
    }

    suspend fun addSafFolder(treeUri: Uri) {
        val name = runCatching {
            DocumentFile.fromTreeUri(context, treeUri)?.name
        }.getOrNull() ?: "External Folder"
        safSourceDao.upsertSafFolder(
            SafFolderEntity(
                treeUriString = treeUri.toString(),
                displayName = name,
            ),
        )
    }

    suspend fun addSafFile(uri: Uri): MediaItem? {
        val doc = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
        val fileName = doc?.name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Media File"
        val mime = doc?.type ?: context.contentResolver.getType(uri) ?: "video/*"
        val size = doc?.length() ?: 0L
        val entity = SafFileEntity(
            uriString = uri.toString(),
            fileName = fileName,
            mimeType = mime,
            sizeBytes = size,
        )
        safSourceDao.upsertSafFile(entity)
        val mediaType = if (isAudioFile(fileName, mime) && !isVideoFile(fileName, mime)) {
            MediaType.AUDIO
        } else {
            MediaType.VIDEO
        }
        return buildSafMediaItem(entity, mediaType)
    }

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addItemsToPlaylist(playlistId: Long, uriStrings: List<String>) {
        uriStrings.forEachIndexed { idx, uri ->
            playlistDao.addItemToPlaylist(
                PlaylistItemEntity(
                    playlistId = playlistId,
                    mediaUriString = uri,
                    sortPosition = idx,
                ),
            )
        }
    }

    suspend fun removeItemFromPlaylist(playlistId: Long, uriString: String) {
        playlistDao.removeItemFromPlaylist(playlistId, uriString)
    }

    suspend fun saveStream(url: String, title: String) {
        val cleanUrl = url.trim()
        val cleanTitle = title.trim().ifBlank {
            cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { cleanUrl }
        }
        savedStreamDao.insertStream(
            SavedStreamEntity(
                url = cleanUrl,
                title = cleanTitle,
                lastPlayedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteStream(id: Long) {
        savedStreamDao.deleteStream(id)
    }

    private fun isVideoFile(fileName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("video/", ignoreCase = true)) return true
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in SupportedVideoExtensions
    }

    private fun isAudioFile(fileName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("audio/", ignoreCase = true)) return true
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in SupportedAudioExtensions
    }

    private fun friendlyCodecName(mime: String): String = when (mime.lowercase()) {
        "video/avc" -> "H.264 / AVC"
        "video/hevc" -> "H.265 / HEVC"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/av01" -> "AV1"
        "video/mp4v-es" -> "MPEG-4"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/flac" -> "FLAC"
        "audio/opus" -> "OPUS"
        "audio/vorbis" -> "Vorbis"
        "audio/ac3" -> "Dolby Digital (AC-3)"
        "audio/eac3" -> "Dolby Digital Plus (E-AC-3)"
        "audio/raw" -> "PCM"
        else -> mime.substringAfter('/').uppercase()
    }
}
