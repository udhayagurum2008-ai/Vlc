package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "media_metadata")
data class MediaMetadataEntity(
    @PrimaryKey val uriString: String,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val totalWatchedMs: Long = 0L,
    val isFavorite: Boolean = false,
    val isWatchLater: Boolean = false,
    val preferredEnhanceMode: String = "AUTO",
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaUriString"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["playlistId"])],
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaUriString: String,
    val addedAtMs: Long = System.currentTimeMillis(),
    val sortPosition: Int = 0,
)

@Entity(tableName = "saf_folders")
data class SafFolderEntity(
    @PrimaryKey val treeUriString: String,
    val displayName: String,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saf_files")
data class SafFileEntity(
    @PrimaryKey val uriString: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_streams")
data class SavedStreamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val title: String,
    val lastPlayedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "media_bookmarks",
    indices = [Index(value = ["mediaUriString"])],
)
data class MediaBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaUriString: String,
    val positionMs: Long,
    val label: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)
