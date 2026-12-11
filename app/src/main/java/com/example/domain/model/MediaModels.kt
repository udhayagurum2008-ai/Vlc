package com.example.domain.model

enum class MediaType {
    VIDEO,
    AUDIO,
}

enum class ResolutionBadge(val label: String, val sortRank: Int) {
    UHD_8K("8K", 6),
    UHD_4K("4K", 5),
    QHD_2K("2K", 4),
    FHD("FHD", 3),
    HD("HD", 2),
    SD("SD", 1),
    UNKNOWN("", 0),
}

enum class LibraryTab {
    VIDEOS,
    SERIES,
    AUDIO,
    STREAMS,
    PLAYLISTS,
}

enum class VideoFilter {
    ALL,
    FOLDERS,
    RECENT,
    FAVORITES,
    WATCH_LATER,
    CONTINUE_WATCHING,
}

enum class LibrarySortOrder {
    DATE_ADDED,
    NAME,
    DURATION,
    SIZE,
    RESOLUTION,
}

enum class LibraryViewMode {
    GRID,
    LIST,
}

data class MediaItem(
    val id: String,
    val uriString: String,
    val title: String,
    val fileName: String,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "",
    val dateAddedSec: Long = 0L,
    val dateModifiedSec: Long = 0L,
    val mediaType: MediaType = MediaType.VIDEO,
    val isSafItem: Boolean = false,
    val artist: String = "",
    val album: String = "",
    // Local Room state joined into the model
    val lastPositionMs: Long = 0L,
    val playCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val totalWatchedMs: Long = 0L,
    val isFavorite: Boolean = false,
    val isWatchLater: Boolean = false,
    val preferredEnhanceMode: String = "AUTO",
    val isHdr: Boolean = false,
    val resolutionBadge: ResolutionBadge = ResolutionBadge.UNKNOWN,
) {
    val watchedFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isInProgress: Boolean
        get() = watchedFraction in 0.02f..0.94f

    val isEnhancedPreferred: Boolean
        get() = preferredEnhanceMode != "OFF" && preferredEnhanceMode != "AUTO"
}

data class MediaDetailedInfo(
    val mediaItem: MediaItem,
    val videoCodec: String,
    val audioTracksSummary: String,
    val frameRateFps: Float?,
    val bitrateBps: Long?,
    val isHdr: Boolean,
    val containerFormat: String,
)

data class MediaFolder(
    val name: String,
    val path: String,
    val itemCount: Int,
    val totalDurationMs: Long,
    val totalSizeBytes: Long,
    val previewUriString: String?,
    val isSafFolder: Boolean = false,
)

data class SeriesEpisode(
    val mediaItem: MediaItem,
    val seriesTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val episodeTitle: String,
)

data class SeriesGroup(
    val id: String,
    val title: String,
    val seasons: Map<Int, List<SeriesEpisode>>,
    val posterUriString: String?,
    val totalEpisodes: Int,
    val watchedEpisodes: Int,
    val continueEpisode: SeriesEpisode?,
) {
    val seasonNumbers: List<Int>
        get() = seasons.keys.sorted()
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val itemCount: Int,
    val coverUriString: String?,
)

data class SavedStream(
    val id: Long,
    val url: String,
    val title: String,
    val lastPlayedAtMs: Long,
)
