package com.example.di

import android.content.Context
import com.example.data.capability.DeviceCapabilityChecker
import com.example.data.local.ClearPlayDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.media.MediaLibraryRepository
import com.example.data.media.ThumbnailCacheManager
import com.example.network.sync.SyncWatchController
import com.example.network.wifi.ClearPlayWifiServer
import com.example.player.audio.CinemaAudioController
import com.example.player.cast.CastDeviceMonitor
import com.example.player.display.ExternalDisplayMonitor
import com.example.player.engine.ClearPlayPlayerHolder
import com.example.player.enhance.DeviceTelemetryReader
import com.example.player.export.EnhancedVideoExporter
import com.example.player.subtitle.SubtitleLoader

/**
 * Clean constructor-injection dependency container for ClearPlay.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: ClearPlayDatabase by lazy {
        ClearPlayDatabase.getInstance(appContext)
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(appContext)
    }

    val deviceCapabilityChecker: DeviceCapabilityChecker by lazy {
        DeviceCapabilityChecker(appContext)
    }

    val thumbnailCacheManager: ThumbnailCacheManager by lazy {
        ThumbnailCacheManager(appContext)
    }

    val mediaLibraryRepository: MediaLibraryRepository by lazy {
        MediaLibraryRepository(
            context = appContext,
            metadataDao = database.mediaMetadataDao(),
            playlistDao = database.playlistDao(),
            safSourceDao = database.safSourceDao(),
            savedStreamDao = database.savedStreamDao(),
            bookmarkDao = database.mediaBookmarkDao(),
        )
    }

    val playerHolder: ClearPlayPlayerHolder by lazy {
        ClearPlayPlayerHolder(appContext)
    }

    val subtitleLoader: SubtitleLoader by lazy {
        SubtitleLoader(appContext)
    }

    val externalDisplayMonitor: ExternalDisplayMonitor by lazy {
        ExternalDisplayMonitor(appContext)
    }

    val deviceTelemetryReader: DeviceTelemetryReader by lazy {
        DeviceTelemetryReader(appContext)
    }

    val cinemaAudioController: CinemaAudioController by lazy {
        CinemaAudioController(appContext)
    }

    val wifiServer: ClearPlayWifiServer by lazy {
        ClearPlayWifiServer(appContext)
    }

    val syncWatchController: SyncWatchController by lazy {
        SyncWatchController(appContext)
    }

    val castDeviceMonitor: CastDeviceMonitor by lazy {
        CastDeviceMonitor(appContext)
    }

    val enhancedVideoExporter: EnhancedVideoExporter by lazy {
        EnhancedVideoExporter(appContext)
    }
}
