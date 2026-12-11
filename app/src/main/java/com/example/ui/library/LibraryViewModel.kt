package com.example.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.capability.DeviceCapabilityChecker
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.media.MediaLibraryRepository
import com.example.data.media.ThumbnailCacheManager
import com.example.di.AppContainer
import com.example.domain.capability.DeviceCapabilityReport
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.LibraryTab
import com.example.domain.model.LibraryViewMode
import com.example.domain.model.MediaDetailedInfo
import com.example.domain.model.MediaFolder
import com.example.domain.model.MediaItem
import com.example.domain.model.PlaylistSummary
import com.example.domain.model.SavedStream
import com.example.domain.model.SeriesGroup
import com.example.domain.model.VideoFilter
import com.example.domain.series.SeriesDetector
import com.example.domain.share.CastRouteStatus
import com.example.domain.share.SyncWatchState
import com.example.domain.share.WifiServerState
import com.example.domain.watchflow.WatchStatsSummary
import com.example.network.sync.SyncWatchController
import com.example.network.wifi.ClearPlayWifiServer
import com.example.player.cast.CastDeviceMonitor
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val preferences: UserPreferences = UserPreferences(),
    val preferencesLoaded: Boolean = false,
    val selectedTab: LibraryTab = LibraryTab.VIDEOS,
    val selectedVideoFilter: VideoFilter = VideoFilter.ALL,
    val selectedFolderPath: String? = null,
    val selectedSeriesId: String? = null,
    val selectedPlaylistId: Long? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isLoadingLibrary: Boolean = false,
    val hasMediaPermission: Boolean = false,
    val permissionPermanentlyDenied: Boolean = false,
    val videos: List<MediaItem> = emptyList(),
    val filteredVideos: List<MediaItem> = emptyList(),
    val continueWatchingVideos: List<MediaItem> = emptyList(),
    val folders: List<MediaFolder> = emptyList(),
    val seriesGroups: List<SeriesGroup> = emptyList(),
    val audioTracks: List<MediaItem> = emptyList(),
    val filteredAudio: List<MediaItem> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val playlistItemsMap: Map<Long, List<String>> = emptyMap(),
    val savedStreams: List<SavedStream> = emptyList(),
    val watchStats: WatchStatsSummary = WatchStatsSummary(),
    val selectedItemUris: Set<String> = emptySet(),
    val capabilityReport: DeviceCapabilityReport? = null,
    val isScanningCapabilities: Boolean = false,
    val thumbnailCacheBytes: Long = 0L,
    val inspectingItem: MediaItem? = null,
    val inspectedDetails: MediaDetailedInfo? = null,
    val isInspectingDetails: Boolean = false,
) {
    val isMultiSelectActive: Boolean get() = selectedItemUris.isNotEmpty()
}

class LibraryViewModel(
    private val mediaRepository: MediaLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val capabilityChecker: DeviceCapabilityChecker,
    val thumbnailCacheManager: ThumbnailCacheManager,
    private val wifiServer: ClearPlayWifiServer,
    private val syncWatchController: SyncWatchController,
    private val castDeviceMonitor: CastDeviceMonitor,
) : ViewModel() {

    val wifiServerState: StateFlow<WifiServerState> = wifiServer.state
    val syncWatchState: StateFlow<SyncWatchState> = syncWatchController.state

    private val _castRouteStatus = MutableStateFlow(CastRouteStatus())
    val castRouteStatus: StateFlow<CastRouteStatus> = _castRouteStatus.asStateFlow()

    private val _rawVideos = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _rawAudio = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _localState = MutableStateFlow(LocalUiControls())

    private data class LocalUiControls(
        val selectedTab: LibraryTab = LibraryTab.VIDEOS,
        val selectedVideoFilter: VideoFilter = VideoFilter.ALL,
        val selectedFolderPath: String? = null,
        val selectedSeriesId: String? = null,
        val selectedPlaylistId: Long? = null,
        val searchQuery: String = "",
        val isSearchActive: Boolean = false,
        val isLoadingLibrary: Boolean = false,
        val hasMediaPermission: Boolean = false,
        val permissionPermanentlyDenied: Boolean = false,
        val selectedItemUris: Set<String> = emptySet(),
        val capabilityReport: DeviceCapabilityReport? = null,
        val isScanningCapabilities: Boolean = false,
        val thumbnailCacheBytes: Long = 0L,
        val inspectingItem: MediaItem? = null,
        val inspectedDetails: MediaDetailedInfo? = null,
        val isInspectingDetails: Boolean = false,
        val preferencesLoaded: Boolean = false,
    )

    private val preferencesState: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserPreferences(),
        )

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.first()
            _localState.update { it.copy(preferencesLoaded = true) }
        }

        // Re-scan whenever SAF folders or files change
        viewModelScope.launch {
            combine(
                mediaRepository.safFoldersFlow,
                mediaRepository.safFilesFlow,
            ) { folders, files -> folders to files }
                .collect { (folders, files) ->
                    rescanMedia(
                        safFolders = folders,
                        safFiles = files,
                        hasPermission = _localState.value.hasMediaPermission,
                    )
                }
        }

        // Combine all streams into a unified LibraryUiState
        viewModelScope.launch {
            combine(
                preferencesRepository.preferencesFlow,
                _localState,
                _rawVideos,
                _rawAudio,
                mediaRepository.metadataMapFlow,
            ) { prefs, controls, rawVideos, rawAudio, metadataMap ->
                val enrichedVideos = rawVideos.map { item ->
                    val meta = metadataMap[item.uriString]
                    if (meta != null) {
                        item.copy(
                            lastPositionMs = meta.lastPositionMs,
                            durationMs = if (item.durationMs > 0L) item.durationMs else meta.durationMs,
                            playCount = meta.playCount,
                            lastPlayedAtMs = meta.lastPlayedAtMs,
                            totalWatchedMs = meta.totalWatchedMs,
                            isFavorite = meta.isFavorite,
                            isWatchLater = meta.isWatchLater,
                            preferredEnhanceMode = meta.preferredEnhanceMode,
                        )
                    } else {
                        item
                    }
                }

                val enrichedAudio = rawAudio.map { item ->
                    val meta = metadataMap[item.uriString]
                    if (meta != null) {
                        item.copy(
                            lastPositionMs = meta.lastPositionMs,
                            playCount = meta.playCount,
                            lastPlayedAtMs = meta.lastPlayedAtMs,
                            isFavorite = meta.isFavorite,
                        )
                    } else {
                        item
                    }
                }

                val sortedVideos = sortMediaItems(
                    items = enrichedVideos,
                    sortOrder = prefs.librarySortOrder,
                    ascending = prefs.librarySortAscending,
                )

                val query = controls.searchQuery.trim().lowercase()
                val filteredVideos = sortedVideos.filter { item ->
                    val matchesFilter = when (controls.selectedVideoFilter) {
                        VideoFilter.ALL -> true
                        VideoFilter.FOLDERS -> controls.selectedFolderPath == null ||
                            item.folderPath == controls.selectedFolderPath
                        VideoFilter.RECENT -> item.lastPlayedAtMs > 0L || item.dateAddedSec > 0L
                        VideoFilter.FAVORITES -> item.isFavorite
                        VideoFilter.WATCH_LATER -> item.isWatchLater
                        VideoFilter.CONTINUE_WATCHING -> item.isInProgress
                    }
                    val matchesQuery = query.isEmpty() ||
                        item.title.lowercase().contains(query) ||
                        item.fileName.lowercase().contains(query) ||
                        item.folderName.lowercase().contains(query) ||
                        item.resolutionBadge.label.lowercase().contains(query)
                    matchesFilter && matchesQuery
                }.let { list ->
                    when (controls.selectedVideoFilter) {
                        VideoFilter.CONTINUE_WATCHING -> list.sortedByDescending { it.lastPlayedAtMs }
                        VideoFilter.RECENT -> list.sortedByDescending {
                            maxOf(it.lastPlayedAtMs, it.dateAddedSec * 1000L)
                        }
                        else -> list
                    }
                }

                val continueWatchingList = enrichedVideos
                    .filter { it.isInProgress }
                    .sortedByDescending { it.lastPlayedAtMs }
                    .take(12)

                val filteredAudio = enrichedAudio.filter { item ->
                    query.isEmpty() ||
                        item.title.lowercase().contains(query) ||
                        item.artist.lowercase().contains(query) ||
                        item.album.lowercase().contains(query)
                }

                val allSeries = SeriesDetector.groupSeries(enrichedVideos).let { groups ->
                    if (query.isEmpty()) {
                        groups
                    } else {
                        groups.filter { s ->
                            s.title.lowercase().contains(query) ||
                                s.seasons.values.flatten().any { ep ->
                                    ep.episodeTitle.lowercase().contains(query)
                                }
                        }
                    }
                }

                val allFolders = mediaRepository.groupFolders(enrichedVideos).let { folders ->
                    if (query.isEmpty()) {
                        folders
                    } else {
                        folders.filter { it.name.lowercase().contains(query) }
                    }
                }

                LibraryUiState(
                    preferences = prefs,
                    preferencesLoaded = controls.preferencesLoaded,
                    selectedTab = controls.selectedTab,
                    selectedVideoFilter = controls.selectedVideoFilter,
                    selectedFolderPath = controls.selectedFolderPath,
                    selectedSeriesId = controls.selectedSeriesId,
                    selectedPlaylistId = controls.selectedPlaylistId,
                    searchQuery = controls.searchQuery,
                    isSearchActive = controls.isSearchActive,
                    isLoadingLibrary = controls.isLoadingLibrary,
                    hasMediaPermission = controls.hasMediaPermission,
                    permissionPermanentlyDenied = controls.permissionPermanentlyDenied,
                    videos = sortedVideos,
                    filteredVideos = filteredVideos,
                    continueWatchingVideos = continueWatchingList,
                    folders = allFolders,
                    seriesGroups = allSeries,
                    audioTracks = enrichedAudio,
                    filteredAudio = filteredAudio,
                    playlists = _uiState.value.playlists,
                    playlistItemsMap = _uiState.value.playlistItemsMap,
                    savedStreams = _uiState.value.savedStreams,
                    watchStats = _uiState.value.watchStats,
                    selectedItemUris = controls.selectedItemUris,
                    capabilityReport = controls.capabilityReport,
                    isScanningCapabilities = controls.isScanningCapabilities,
                    thumbnailCacheBytes = controls.thumbnailCacheBytes,
                    inspectingItem = controls.inspectingItem,
                    inspectedDetails = controls.inspectedDetails,
                    isInspectingDetails = controls.isInspectingDetails,
                )
            }.collect { newState ->
                _uiState.value = newState
                if (wifiServer.state.value.isRunning) {
                    wifiServer.updateSharedMedia(newState.videos + newState.audioTracks)
                }
            }
        }

        // Observe playlists, streams & local watch stats
        viewModelScope.launch {
            combine(
                mediaRepository.playlistsFlow,
                mediaRepository.playlistItemsMapFlow,
                mediaRepository.savedStreamsFlow,
                mediaRepository.watchStatsFlow,
            ) { playlists, itemsMap, streams, stats ->
                QuadWatchData(playlists, itemsMap, streams, stats)
            }.collect { data ->
                _uiState.update {
                    it.copy(
                        playlists = data.playlists,
                        playlistItemsMap = data.itemsMap,
                        savedStreams = data.streams,
                        watchStats = data.stats,
                    )
                }
            }
        }

        runCapabilityCheck()
        refreshCacheSize()
    }

    fun updateMediaPermissionState(granted: Boolean, permanentlyDenied: Boolean = false) {
        val changed = _localState.value.hasMediaPermission != granted
        _localState.update {
            it.copy(
                hasMediaPermission = granted,
                permissionPermanentlyDenied = permanentlyDenied && !granted,
            )
        }
        if (changed || granted) {
            refreshLibrary()
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            val safFolders = mediaRepository.safFoldersFlow.first()
            val safFiles = mediaRepository.safFilesFlow.first()
            rescanMedia(
                safFolders = safFolders,
                safFiles = safFiles,
                hasPermission = _localState.value.hasMediaPermission,
            )
        }
    }

    private suspend fun rescanMedia(
        safFolders: List<com.example.data.local.SafFolderEntity>,
        safFiles: List<com.example.data.local.SafFileEntity>,
        hasPermission: Boolean,
    ) {
        _localState.update { it.copy(isLoadingLibrary = true) }
        val videos = mediaRepository.scanDeviceVideos(safFolders, safFiles, hasPermission)
        val audio = mediaRepository.scanDeviceAudio(safFolders, safFiles, hasPermission)
        _rawVideos.value = videos
        _rawAudio.value = audio
        _localState.update { it.copy(isLoadingLibrary = false) }
        refreshCacheSize()
    }

    fun runCapabilityCheck() {
        viewModelScope.launch {
            _localState.update { it.copy(isScanningCapabilities = true) }
            val report = capabilityChecker.inspectDevice()
            _localState.update {
                it.copy(
                    capabilityReport = report,
                    isScanningCapabilities = false,
                )
            }
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = thumbnailCacheManager.calculateCacheSizeBytes()
            _localState.update { it.copy(thumbnailCacheBytes = bytes) }
        }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            thumbnailCacheManager.clearCache()
            refreshCacheSize()
        }
    }

    fun selectTab(tab: LibraryTab) {
        _localState.update {
            it.copy(
                selectedTab = tab,
                selectedFolderPath = null,
                selectedSeriesId = null,
                selectedPlaylistId = null,
                selectedItemUris = emptySet(),
            )
        }
    }

    fun selectVideoFilter(filter: VideoFilter) {
        _localState.update {
            it.copy(
                selectedVideoFilter = filter,
                selectedFolderPath = null,
            )
        }
    }

    fun openFolder(folderPath: String) {
        _localState.update {
            it.copy(
                selectedVideoFilter = VideoFilter.FOLDERS,
                selectedFolderPath = folderPath,
            )
        }
    }

    fun closeFolder() {
        _localState.update { it.copy(selectedFolderPath = null) }
    }

    fun openSeries(seriesId: String) {
        _localState.update { it.copy(selectedSeriesId = seriesId) }
    }

    fun closeSeries() {
        _localState.update { it.copy(selectedSeriesId = null) }
    }

    fun openPlaylist(playlistId: Long) {
        _localState.update { it.copy(selectedPlaylistId = playlistId) }
    }

    fun closePlaylist() {
        _localState.update { it.copy(selectedPlaylistId = null) }
    }

    fun setSearchActive(active: Boolean) {
        _localState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _localState.update { it.copy(searchQuery = query) }
    }

    fun toggleViewMode() {
        val next = if (preferencesState.value.libraryViewMode == LibraryViewMode.GRID) {
            LibraryViewMode.LIST
        } else {
            LibraryViewMode.GRID
        }
        viewModelScope.launch { preferencesRepository.setLibraryViewMode(next) }
    }

    fun setSortOrder(order: LibrarySortOrder) {
        val current = preferencesState.value
        val ascending = if (current.librarySortOrder == order) !current.librarySortAscending else (order == LibrarySortOrder.NAME)
        viewModelScope.launch { preferencesRepository.setLibrarySortOrder(order, ascending) }
    }

    fun toggleSelection(uriString: String) {
        _localState.update { state ->
            val next = if (uriString in state.selectedItemUris) {
                state.selectedItemUris - uriString
            } else {
                state.selectedItemUris + uriString
            }
            state.copy(selectedItemUris = next)
        }
    }

    fun clearSelection() {
        _localState.update { it.copy(selectedItemUris = emptySet()) }
    }

    fun toggleFavorite(uriString: String) {
        viewModelScope.launch { mediaRepository.toggleFavorite(uriString) }
    }

    fun toggleWatchLater(uriString: String) {
        viewModelScope.launch {
            mediaRepository.toggleWatchLater(uriString)
            _localState.update { state ->
                val cur = state.inspectingItem
                if (cur != null && cur.uriString == uriString) {
                    state.copy(inspectingItem = cur.copy(isWatchLater = !cur.isWatchLater))
                } else {
                    state
                }
            }
        }
    }

    fun markAsWatched(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.markAsWatched(item.uriString, item.durationMs)
            _localState.update { state ->
                val cur = state.inspectingItem
                if (cur != null && cur.uriString == item.uriString) {
                    state.copy(inspectingItem = cur.copy(lastPositionMs = item.durationMs, isWatchLater = false))
                } else {
                    state
                }
            }
        }
    }

    fun resetWatchProgress(uriString: String) {
        viewModelScope.launch {
            mediaRepository.resetWatchProgress(uriString)
            _localState.update { state ->
                val cur = state.inspectingItem
                if (cur != null && cur.uriString == uriString) {
                    state.copy(inspectingItem = cur.copy(lastPositionMs = 0L))
                } else {
                    state
                }
            }
        }
    }

    fun toggleFavoriteForSelection() {
        val selected = _localState.value.selectedItemUris.toList()
        viewModelScope.launch {
            selected.forEach { mediaRepository.toggleFavorite(it) }
            clearSelection()
        }
    }

    fun recordPlaybackProgress(uriString: String, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            mediaRepository.recordPlaybackProgress(uriString, positionMs, durationMs)
        }
    }

    fun addSafFolder(treeUri: Uri) {
        viewModelScope.launch { mediaRepository.addSafFolder(treeUri) }
    }

    fun addSafFile(uri: Uri, onReadyToPlay: (MediaItem) -> Unit) {
        viewModelScope.launch {
            val item = mediaRepository.addSafFile(uri)
            if (item != null) onReadyToPlay(item)
        }
    }

    fun inspectItem(item: MediaItem) {
        _localState.update {
            it.copy(
                inspectingItem = item,
                inspectedDetails = null,
                isInspectingDetails = true,
            )
        }
        viewModelScope.launch {
            val details = mediaRepository.inspectDetailedInfo(item)
            _localState.update {
                if (it.inspectingItem?.uriString == item.uriString) {
                    it.copy(inspectedDetails = details, isInspectingDetails = false)
                } else {
                    it
                }
            }
        }
    }

    fun dismissInspector() {
        _localState.update {
            it.copy(
                inspectingItem = null,
                inspectedDetails = null,
                isInspectingDetails = false,
            )
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { mediaRepository.createPlaylist(name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            mediaRepository.deletePlaylist(playlistId)
            if (_localState.value.selectedPlaylistId == playlistId) {
                closePlaylist()
            }
        }
    }

    fun addUrisToPlaylist(playlistId: Long, uris: List<String>) {
        viewModelScope.launch {
            mediaRepository.addItemsToPlaylist(playlistId, uris)
            clearSelection()
        }
    }

    fun removeUriFromPlaylist(playlistId: Long, uri: String) {
        viewModelScope.launch { mediaRepository.removeItemFromPlaylist(playlistId, uri) }
    }

    fun saveStream(url: String, title: String) {
        if (url.isBlank()) return
        viewModelScope.launch { mediaRepository.saveStream(url, title) }
    }

    fun deleteStream(id: Long) {
        viewModelScope.launch { mediaRepository.deleteStream(id) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setOpeningAnimationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setOpeningAnimationEnabled(enabled) }
    }

    fun setReduceMotionOverride(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReduceMotionOverride(enabled) }
    }

    fun setDefaultEnhanceMode(mode: String) {
        viewModelScope.launch { preferencesRepository.setDefaultEnhanceMode(mode) }
    }

    fun setBatterySaverEnhanceEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBatterySaverEnhanceEnabled(enabled) }
    }

    fun setShowLiveEnhanceChip(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowLiveEnhanceChip(enabled) }
    }

    fun setAutoPlayNextEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoPlayNextEnabled(enabled) }
    }

    fun setSkipIntroSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setSkipIntroSeconds(seconds) }
    }

    fun setAppLanguageTag(tag: String) {
        viewModelScope.launch { preferencesRepository.setAppLanguageTag(tag) }
    }

    // ── Phase 6: Share Hub, Wi-Fi Transfer, Cast & Sync Watch ───────────────────

    fun refreshCastRoutes() {
        _castRouteStatus.value = castDeviceMonitor.inspectRoutes()
    }

    fun openSystemCastSettings() {
        castDeviceMonitor.openSystemCastSettings()
    }

    fun toggleWifiServer() {
        if (wifiServer.state.value.isRunning) {
            wifiServer.stop()
        } else {
            val allMedia = _uiState.value.videos + _uiState.value.audioTracks
            wifiServer.start(
                mediaItems = allMedia,
                onMediaUploaded = { refreshLibrary() },
            )
        }
    }

    fun hostSyncWatch() {
        syncWatchController.startHosting()
    }

    fun scanSyncWatchRooms() {
        syncWatchController.startDiscovery()
    }

    fun joinSyncWatchInput(rawHost: String) {
        syncWatchController.joinRoom(rawHost)
    }

    fun joinSyncWatchRoom(host: String, port: Int, code: String) {
        syncWatchController.joinRoom(host, port, code)
    }

    fun leaveSyncWatch() {
        syncWatchController.stopSession()
        syncWatchController.stopDiscovery()
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesRepository.setOnboardingCompleted(true) }
    }

    fun resetOnboarding() {
        viewModelScope.launch { preferencesRepository.setOnboardingCompleted(false) }
    }

    fun findMediaItemByUri(uriString: String): MediaItem? {
        val state = _uiState.value
        return state.videos.firstOrNull { it.uriString == uriString }
            ?: state.audioTracks.firstOrNull { it.uriString == uriString }
    }

    private fun sortMediaItems(
        items: List<MediaItem>,
        sortOrder: LibrarySortOrder,
        ascending: Boolean,
    ): List<MediaItem> {
        val sorted = when (sortOrder) {
            LibrarySortOrder.DATE_ADDED -> items.sortedBy { it.dateAddedSec }
            LibrarySortOrder.NAME -> items.sortedBy { it.title.lowercase() }
            LibrarySortOrder.DURATION -> items.sortedBy { it.durationMs }
            LibrarySortOrder.SIZE -> items.sortedBy { it.sizeBytes }
            LibrarySortOrder.RESOLUTION -> items.sortedBy { it.resolutionBadge.sortRank }
        }
        return if (ascending) sorted else sorted.reversed()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LibraryViewModel(
                        mediaRepository = container.mediaLibraryRepository,
                        preferencesRepository = container.preferencesRepository,
                        capabilityChecker = container.deviceCapabilityChecker,
                        thumbnailCacheManager = container.thumbnailCacheManager,
                        wifiServer = container.wifiServer,
                        syncWatchController = container.syncWatchController,
                        castDeviceMonitor = container.castDeviceMonitor,
                    ) as T
                }
            }
    }

    private data class QuadWatchData(
        val playlists: List<PlaylistSummary>,
        val itemsMap: Map<Long, List<String>>,
        val streams: List<SavedStream>,
        val stats: WatchStatsSummary,
    )
}
