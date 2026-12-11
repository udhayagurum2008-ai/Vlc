package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaMetadataDao {
    @Query("SELECT * FROM media_metadata")
    fun observeAll(): Flow<List<MediaMetadataEntity>>

    @Query("SELECT * FROM media_metadata WHERE uriString = :uriString LIMIT 1")
    suspend fun getByUri(uriString: String): MediaMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaMetadataEntity)

    @Query("UPDATE media_metadata SET isFavorite = :favorite WHERE uriString = :uriString")
    suspend fun setFavorite(uriString: String, favorite: Boolean)

    @Query("UPDATE media_metadata SET isWatchLater = :watchLater WHERE uriString = :uriString")
    suspend fun setWatchLater(uriString: String, watchLater: Boolean)

    @Query("UPDATE media_metadata SET lastPositionMs = 0 WHERE uriString = :uriString")
    suspend fun resetProgress(uriString: String)

    @Query("UPDATE media_metadata SET totalWatchedMs = totalWatchedMs + :deltaMs WHERE uriString = :uriString")
    suspend fun addWatchDuration(uriString: String, deltaMs: Long)

    @Query("UPDATE media_metadata SET preferredEnhanceMode = :mode WHERE uriString = :uriString")
    suspend fun setPreferredEnhanceMode(uriString: String, mode: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY sortPosition ASC, addedAtMs ASC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItemToPlaylist(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaUriString = :uriString")
    suspend fun removeItemFromPlaylist(playlistId: Long, uriString: String)
}

@Dao
interface SafSourceDao {
    @Query("SELECT * FROM saf_folders ORDER BY addedAtMs DESC")
    fun observeSafFolders(): Flow<List<SafFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSafFolder(folder: SafFolderEntity)

    @Query("DELETE FROM saf_folders WHERE treeUriString = :treeUriString")
    suspend fun deleteSafFolder(treeUriString: String)

    @Query("SELECT * FROM saf_files ORDER BY addedAtMs DESC")
    fun observeSafFiles(): Flow<List<SafFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSafFile(file: SafFileEntity)

    @Query("DELETE FROM saf_files WHERE uriString = :uriString")
    suspend fun deleteSafFile(uriString: String)
}

@Dao
interface SavedStreamDao {
    @Query("SELECT * FROM saved_streams ORDER BY lastPlayedAtMs DESC")
    fun observeStreams(): Flow<List<SavedStreamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStream(stream: SavedStreamEntity): Long

    @Query("DELETE FROM saved_streams WHERE id = :id")
    suspend fun deleteStream(id: Long)
}

@Dao
interface MediaBookmarkDao {
    @Query("SELECT * FROM media_bookmarks WHERE mediaUriString = :mediaUriString ORDER BY positionMs ASC")
    fun observeForMedia(mediaUriString: String): Flow<List<MediaBookmarkEntity>>

    @Query("SELECT COUNT(*) FROM media_bookmarks")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: MediaBookmarkEntity): Long

    @Query("DELETE FROM media_bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
