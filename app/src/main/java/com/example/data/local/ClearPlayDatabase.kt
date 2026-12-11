package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaMetadataEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        SafFolderEntity::class,
        SafFileEntity::class,
        SavedStreamEntity::class,
        MediaBookmarkEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ClearPlayDatabase : RoomDatabase() {
    abstract fun mediaMetadataDao(): MediaMetadataDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun safSourceDao(): SafSourceDao
    abstract fun savedStreamDao(): SavedStreamDao
    abstract fun mediaBookmarkDao(): MediaBookmarkDao

    companion object {
        @Volatile
        private var instance: ClearPlayDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE media_metadata ADD COLUMN totalWatchedMs INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mediaUriString` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_bookmarks_mediaUriString` ON `media_bookmarks` (`mediaUriString`)",
                )
            }
        }

        fun getInstance(context: Context): ClearPlayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClearPlayDatabase::class.java,
                    "clearplay_local.db",
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
