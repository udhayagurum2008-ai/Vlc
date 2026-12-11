package com.example.ui.player

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.data.capability.DeviceCapabilityChecker
import com.example.data.local.PreferencesRepository
import com.example.data.media.MediaLibraryRepository
import com.example.data.media.ThumbnailCacheManager
import com.example.di.AppContainer
import com.example.domain.capability.DeviceCapabilityReport
import com.example.domain.enhance.CustomEnhanceSettings
import com.example.domain.enhance.EnhanceCalculator
import com.example.domain.enhance.EnhanceMode
import com.example.domain.enhance.EnhanceRenderPlan
import com.example.domain.enhance.ExternalDisplayInfo
import com.example.domain.enhance.PerformanceGuard
import com.example.domain.enhance.PerformanceGuardState
import com.example.domain.enhance.PerformanceTelemetry
import com.example.domain.enhance.ResolutionCeiling
import com.example.domain.enhance.StatsForNerdsSnapshot
import com.example.domain.player.AspectRatioMode
import com.example.domain.player.ChapterMarker
import com.example.domain.player.LoopMode
import com.example.domain.player.PlaybackMachineState
import com.example.domain.player.PlaybackQueueItem
import com.example.domain.player.PlaybackStateMachine
import com.example.domain.player.PlayerEngineType
import com.example.domain.player.PlayerTrackInfo
import com.example.domain.player.RotationLockMode
import com.example.domain.player.SleepTimerOption
import com.example.domain.subtitle.SubtitleTrackData
import com.example.player.display.ExternalDisplayMonitor
import com.example.player.engine.ClearPlayPlayerHolder
import com.example.player.enhance.DecoderTelemetrySnapshot
import com.example.player.enhance.DeviceTelemetryReader
import com.example.player.enhance.EnhancePipelineController
import com.example.domain.cinema.AudioEqPreset
import com.example.domain.cinema.AudioHardwareCapabilities
import com.example.domain.cinema.CinemaAudioSettings
import com.example.domain.cinema.CinemaCalculator
import com.example.domain.cinema.CinemaPicturePreset
import com.example.domain.cinema.CinemaPictureSettings
import com.example.domain.cinema.HdrToneMapMode
import com.example.domain.cinema.RefreshRateMatchResult
import com.example.player.audio.CinemaAudioController
import com.example.player.service.ClearPlayPlaybackService
import com.example.player.subtitle.SubtitleLoader
import com.example.domain.share.SyncWatchProtocol
import com.example.domain.share.SyncWatchRole
import com.example.domain.share.SyncWatchState
import com.example.domain.share.VideoExportState
import com.example.domain.watchflow.MediaBookmark
import com.example.domain.watchflow.ScreenshotCaptureResult
import com.example.domain.watchflow.SkipIntroState
import com.example.domain.watchflow.UpNextCountdownState
import com.example.domain.watchflow.WatchFlowCalculator
import com.example.network.sync.SyncWatchController
import com.example.player.export.EnhancedVideoExporter
import com.example.ui.util.FormatUtils
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val machine: PlaybackMachineState = PlaybackMachineState(),
    val engineType: PlayerEngineType = PlayerEngineType.HARDWARE,
    val isBuffering: Boolean = false,
    val bufferedPositionMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoFrameRateFps: Float = 24f,
    val preferredEnhanceMode: String = "AUTO",
    val enhanceMode: EnhanceMode = EnhanceMode.AUTO,
    val globalDefaultEnhanceMode: EnhanceMode = EnhanceMode.AUTO,
    val customEnhance: CustomEnhanceSettings = CustomEnhanceSettings(),
    val enhanceRenderPlan: EnhanceRenderPlan = EnhanceCalculator.buildRenderPlan(
        mode = EnhanceMode.AUTO,
        customSettings = CustomEnhanceSettings(),
        sourceWidth = 0,
        sourceHeight = 0,
        phoneScreenWidth = 1080,
        phoneScreenHeight = 2400,
        externalDisplay = null,
        useExternalDisplayTarget = true,
        capabilityReport = null,
        performanceGuardCeiling = ResolutionCeiling.UHD_2160P,
        batterySaverEnabled = false,
        compareEnabled = false,
        compareSplitX = 0.5f,
    ),
    val compareEnabled: Boolean = false,
    val compareSplitX: Float = 0.5f,
    val batterySaverEnhanceEnabled: Boolean = false,
    val showLiveEnhanceChip: Boolean = true,
    val externalDisplay: ExternalDisplayInfo? = null,
    val useExternalDisplayTarget: Boolean = true,
    val performanceGuardState: PerformanceGuardState = PerformanceGuardState(),
    val shaderFallbackActive: Boolean = false,
    val showStatsForNerds: Boolean = false,
    val statsForNerds: StatsForNerdsSnapshot = StatsForNerdsSnapshot(),
    val cinemaPicture: CinemaPictureSettings = CinemaPictureSettings(),
    val isSourceHdr: Boolean = false,
    val hdrStatusText: String = "Checking display HDR support…",
    val refreshRateMatch: RefreshRateMatchResult = RefreshRateMatchResult(
        isSupportedOnDevice = false,
        matchedModeId = null,
        matchedRefreshRateHz = 60f,
        statusText = "Checking display refresh rates…",
    ),
    val cinemaAudio: CinemaAudioSettings = CinemaAudioSettings(),
    val audioHardwareCaps: AudioHardwareCapabilities = AudioHardwareCapabilities(),
    val audioTracks: List<PlayerTrackInfo> = emptyList(),
    val embeddedSubtitleTracks: List<PlayerTrackInfo> = emptyList(),
    val externalSubtitleTrack: SubtitleTrackData? = null,
    val activeExternalSubtitleText: String = "",
    val subtitlesDisabled: Boolean = false,
    val subtitleDelayMs: Long = 0L,
    val subtitleSizeScale: Float = 1.0f,
    val chapters: List<ChapterMarker> = emptyList(),
    val bookmarks: List<MediaBookmark> = emptyList(),
    val isCurrentFavorite: Boolean = false,
    val isCurrentWatchLater: Boolean = false,
    val autoPlayNextEnabled: Boolean = true,
    val upNextCountdownSec: Int = WatchFlowCalculator.DEFAULT_UP_NEXT_COUNTDOWN_SEC,
    val skipIntroSeconds: Int = WatchFlowCalculator.DEFAULT_SKIP_INTRO_SEC,
    val upNextState: UpNextCountdownState = UpNextCountdownState(),
    val skipIntroState: SkipIntroState = SkipIntroState(),
    val lastScreenshotResult: ScreenshotCaptureResult? = null,
    val syncWatchState: SyncWatchState = SyncWatchState(),
    val videoExportState: VideoExportState = VideoExportState(),
    val seekPreviewBitmap: Bitmap? = null,
    val seekPreviewPositionMs: Long? = null,
    val resumedFromMs: Long? = null,
    val statusBannerMessage: String? = null,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false,
)

@OptIn(UnstableApi::class)
class PlayerViewModel(
    private val appContext: Context,
    private val playerHolder: ClearPlayPlayerHolder,
    private val mediaRepository: MediaLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val capabilityChecker: DeviceCapabilityChecker,
    private val thumbnailCacheManager: ThumbnailCacheManager,
    private val subtitleLoader: SubtitleLoader,
    private val externalDisplayMonitor: ExternalDisplayMonitor,
    private val deviceTelemetryReader: DeviceTelemetryReader,
    private val cinemaAudioController: CinemaAudioController,
    private val syncWatchController: SyncWatchController,
    private val enhancedVideoExporter: EnhancedVideoExporter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val exoPlayer: ExoPlayer
        get() = playerHolder.getOrCreatePlayer()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var pollingJob: Job? = null
    private var previewJob: Job? = null
    private var bookmarksJob: Job? = null
    private var lastSavedTickMs: Long = 0L
    private var lastGuardTickMs: Long = 0L
    private var lastNonOffEnhanceMode: EnhanceMode = EnhanceMode.AUTO
    private var capabilityReport: DeviceCapabilityReport? = null
    private var phoneScreenSize: Pair<Int, Int> = externalDisplayMonitor.getPrimaryDisplaySize()
    private var latestDecoderTelemetry = DecoderTelemetrySnapshot()
    private var lastRecentDroppedCount: Int = 0
    private var upNextDismissedForIndex: Int = -1
    private var skipIntroDismissedForIndex: Int = -1
    private var upNextCountdownAccumMs: Long = 0L

    private val enhancePipeline by lazy {
        EnhancePipelineController(
            exoPlayer = exoPlayer,
            onShaderFallback = {
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    _uiState.update {
                        it.copy(
                            shaderFallbackActive = true,
                            compareEnabled = false,
                            statusBannerMessage = appContext.getString(R.string.enhance_shader_fallback),
                        )
                    }
                    recomputeEnhancePlan(reprepareIfPlaying = false)
                }
            },
            onTelemetryUpdated = { snap ->
                latestDecoderTelemetry = snap
                val hdrChanged = snap.isSourceHdr != _uiState.value.isSourceHdr
                val detectedEngine = if (snap.isSoftwareDecoder) {
                    PlayerEngineType.COMPATIBILITY
                } else {
                    PlayerEngineType.HARDWARE
                }
                _uiState.update {
                    it.copy(
                        videoFrameRateFps = if (snap.videoFps > 1f) snap.videoFps else it.videoFrameRateFps,
                        isSourceHdr = snap.isSourceHdr,
                        engineType = detectedEngine,
                    )
                }
                if (hdrChanged) {
                    recomputeEnhancePlan(reprepareIfPlaying = false)
                }
                refreshStatsSnapshot()
            },
            onAudioSessionIdChanged = { sessionId ->
                cinemaAudioController.attachToAudioSession(sessionId)
                refreshAudioHardwareCapabilities()
            },
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(machine = it.machine.copy(isPlaying = isPlaying)) }
            broadcastHostSyncIfNeeded()
            if (!isPlaying) {
                persistCurrentPosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val duration = exoPlayer.duration.takeIf { it > 0L } ?: _uiState.value.machine.durationMs
            _uiState.update { state ->
                val chapters = if (state.chapters.isEmpty() && duration > 0L) {
                    PlaybackStateMachine.generateFallbackChapters(duration)
                } else {
                    state.chapters
                }
                state.copy(
                    isBuffering = buffering,
                    machine = state.machine.copy(durationMs = duration),
                    chapters = chapters,
                )
            }

            if (playbackState == Player.STATE_ENDED) {
                onMediaEnded()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val changed = videoSize.width != _uiState.value.videoWidth ||
                    videoSize.height != _uiState.value.videoHeight
                _uiState.update {
                    it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                }
                if (changed) {
                    recomputeEnhancePlan(reprepareIfPlaying = false)
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            parseTracks(tracks)
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            val index = exoPlayer.currentMediaItemIndex
            val queue = _uiState.value.machine.queue
            if (index in queue.indices && index != _uiState.value.machine.currentIndex) {
                upNextDismissedForIndex = -1
                skipIntroDismissedForIndex = -1
                upNextCountdownAccumMs = 0L
                _uiState.update { state ->
                    state.copy(
                        machine = PlaybackStateMachine.clearAbRepeat(
                            state.machine.copy(currentIndex = index, positionMs = 0L),
                        ),
                        externalSubtitleTrack = null,
                        activeExternalSubtitleText = "",
                        chapters = emptyList(),
                        bookmarks = emptyList(),
                        upNextState = UpNextCountdownState(),
                        skipIntroState = SkipIntroState(),
                        errorMessage = null,
                    )
                }
                observeBookmarksForUri(queue[index].uriString)
                loadMetadataAndSidecarsForItem(queue[index])
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val isNetwork = error.errorCode in setOf(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isNetworkError = isNetwork,
                    errorMessage = error.localizedMessage ?: "Playback failed",
                )
            }
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        // Ensure analytics listener is attached eagerly
        enhancePipeline
        startPollingLoop()
        ensureMediaSessionServiceConnected()

        viewModelScope.launch {
            capabilityReport = capabilityChecker.inspectDevice()
            phoneScreenSize = externalDisplayMonitor.getPrimaryDisplaySize()
            val sessionId = exoPlayer.audioSessionId
            if (sessionId > 0) {
                cinemaAudioController.attachToAudioSession(sessionId)
            }
            refreshAudioHardwareCapabilities()
            recomputeEnhancePlan(reprepareIfPlaying = false)
        }

        viewModelScope.launch {
            var appliedInitialCinemaPrefs = false
            preferencesRepository.preferencesFlow.collect { prefs ->
                val globalMode = EnhanceMode.fromStored(prefs.defaultEnhanceMode)
                _uiState.update { state ->
                    val nextPicture = if (!appliedInitialCinemaPrefs) {
                        CinemaCalculator.picturePresetValues(
                            CinemaPicturePreset.fromStored(prefs.defaultPicturePreset),
                        ).copy(matchRefreshRateEnabled = prefs.matchRefreshRateEnabled)
                    } else {
                        state.cinemaPicture.copy(matchRefreshRateEnabled = prefs.matchRefreshRateEnabled)
                    }
                    val nextAudio = if (!appliedInitialCinemaPrefs) {
                        val eqPreset = AudioEqPreset.fromStored(prefs.defaultAudioEqPreset)
                        state.cinemaAudio.copy(
                            preset = eqPreset,
                            customBandGainsDb = CinemaCalculator.presetEqBandsDb(eqPreset),
                        )
                    } else {
                        state.cinemaAudio
                    }
                    state.copy(
                        globalDefaultEnhanceMode = globalMode,
                        batterySaverEnhanceEnabled = prefs.batterySaverEnhanceEnabled,
                        showLiveEnhanceChip = prefs.showLiveEnhanceChip,
                        cinemaPicture = nextPicture,
                        cinemaAudio = nextAudio,
                        autoPlayNextEnabled = prefs.autoPlayNextEnabled,
                        upNextCountdownSec = prefs.upNextCountdownSec,
                        skipIntroSeconds = prefs.skipIntroSeconds,
                    )
                }
                if (!appliedInitialCinemaPrefs) {
                    appliedInitialCinemaPrefs = true
                    applyCinemaAudio(_uiState.value.cinemaAudio)
                }
                recomputeEnhancePlan(reprepareIfPlaying = true)
            }
        }

        viewModelScope.launch {
            externalDisplayMonitor.externalDisplay.collect { extDisplay ->
                val previous = _uiState.value.externalDisplay
                _uiState.update { it.copy(externalDisplay = extDisplay) }
                if (extDisplay != null && previous?.displayId != extDisplay.displayId) {
                    _uiState.update {
                        it.copy(
                            statusBannerMessage = appContext.getString(
                                R.string.enhance_external_display_detected,
                                extDisplay.name,
                                extDisplay.resolutionLabel,
                            ),
                        )
                    }
                }
                recomputeEnhancePlan(reprepareIfPlaying = true)
            }
        }

        // Phase 6: Sync Watch state & incoming host sync commands
        viewModelScope.launch {
            syncWatchController.state.collect { sync ->
                _uiState.update { it.copy(syncWatchState = sync) }
            }
        }
        viewModelScope.launch {
            syncWatchController.incomingCommands.collect { cmd ->
                if (_uiState.value.syncWatchState.role != SyncWatchRole.GUEST) return@collect
                val localPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (SyncWatchProtocol.shouldCorrectDrift(localPos, cmd.positionMs)) {
                    exoPlayer.seekTo(cmd.positionMs)
                }
                if (kotlin.math.abs(_uiState.value.machine.baseSpeed - cmd.speed) > 0.05f) {
                    setSpeed(cmd.speed)
                }
                if (cmd.isPlaying && !exoPlayer.isPlaying) {
                    exoPlayer.play()
                } else if (!cmd.isPlaying && exoPlayer.isPlaying) {
                    exoPlayer.pause()
                }
            }
        }

        // Phase 6: Enhanced MP4 export progress
        viewModelScope.launch {
            enhancedVideoExporter.state.collect { exportState ->
                _uiState.update { it.copy(videoExportState = exportState) }
            }
        }
    }

    private fun ensureMediaSessionServiceConnected() {
        if (controllerFuture != null) return
        runCatching {
            val token = SessionToken(appContext, ComponentName(appContext, ClearPlayPlaybackService::class.java))
            controllerFuture = MediaController.Builder(appContext, token).buildAsync()
        }
    }

    fun startPlayback(queue: List<PlaybackQueueItem>, startIndex: Int = 0) {
        if (queue.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, queue.lastIndex)
        val targetItem = queue[safeIndex]

        // If already playing this exact URI, just keep playing without restarting
        val existingUri = _uiState.value.machine.currentItem?.uriString
        if (existingUri == targetItem.uriString &&
            exoPlayer.playbackState != Player.STATE_IDLE &&
            exoPlayer.playbackState != Player.STATE_ENDED
        ) {
            _uiState.update {
                it.copy(machine = it.machine.copy(queue = queue, currentIndex = safeIndex))
            }
            return
        }

        val mediaItems = queue.map { playerHolder.buildMediaItem(it) }
        val isAudioOnly = targetItem.isAudioOnly
        playerHolder.isBackgroundAudioAllowed = isAudioOnly || _uiState.value.machine.backgroundAudioEnabled

        upNextDismissedForIndex = -1
        skipIntroDismissedForIndex = -1
        upNextCountdownAccumMs = 0L
        observeBookmarksForUri(targetItem.uriString)

        _uiState.update { state ->
            state.copy(
                machine = PlaybackStateMachine.clearAbRepeat(
                    state.machine.copy(
                        queue = queue,
                        currentIndex = safeIndex,
                        positionMs = 0L,
                        durationMs = targetItem.durationMs,
                        backgroundAudioEnabled = isAudioOnly || state.machine.backgroundAudioEnabled,
                    ),
                ),
                videoWidth = targetItem.width,
                videoHeight = targetItem.height,
                externalSubtitleTrack = null,
                activeExternalSubtitleText = "",
                subtitlesDisabled = false,
                chapters = PlaybackStateMachine.generateFallbackChapters(targetItem.durationMs),
                upNextState = UpNextCountdownState(),
                skipIntroState = SkipIntroState(),
                lastScreenshotResult = null,
                resumedFromMs = null,
                statusBannerMessage = null,
                errorMessage = null,
                isNetworkError = false,
            )
        }

        viewModelScope.launch {
            enhancePipeline.resetForNewMedia()
            val saved = mediaRepository.getSavedMetadata(targetItem.uriString)
            val resumeMs = if (saved != null && !targetItem.isStream) {
                PlaybackStateMachine.resolveResumePosition(
                    savedPosMs = saved.lastPositionMs,
                    durationMs = targetItem.durationMs.takeIf { it > 0L } ?: saved.durationMs,
                )
            } else {
                0L
            }

            val resolvedMode = if (saved != null && saved.preferredEnhanceMode.isNotBlank()) {
                val perVideo = EnhanceMode.fromStored(saved.preferredEnhanceMode)
                if (perVideo == EnhanceMode.AUTO) _uiState.value.globalDefaultEnhanceMode else perVideo
            } else {
                _uiState.value.globalDefaultEnhanceMode
            }
            if (resolvedMode != EnhanceMode.OFF) {
                lastNonOffEnhanceMode = resolvedMode
            }

            _uiState.update {
                it.copy(
                    preferredEnhanceMode = resolvedMode.name,
                    enhanceMode = resolvedMode,
                    isCurrentFavorite = saved?.isFavorite ?: false,
                    isCurrentWatchLater = saved?.isWatchLater ?: false,
                    compareEnabled = false,
                    shaderFallbackActive = false,
                    performanceGuardState = PerformanceGuardState(),
                    resumedFromMs = resumeMs.takeIf { pos -> pos > 0L },
                )
            }

            // Attach GPU Enhance shader BEFORE prepare() for instant zero-glitch startup
            recomputeEnhancePlan(reprepareIfPlaying = false)

            exoPlayer.setMediaItems(mediaItems, safeIndex, resumeMs)
            exoPlayer.playbackParameters = PlaybackParameters(_uiState.value.machine.effectiveSpeed)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true

            loadMetadataAndSidecarsForItem(targetItem)
        }
    }

    private fun loadMetadataAndSidecarsForItem(item: PlaybackQueueItem) {
        if (item.isStream) return
        viewModelScope.launch {
            val saved = mediaRepository.getSavedMetadata(item.uriString)
            _uiState.update {
                it.copy(
                    isCurrentFavorite = saved?.isFavorite ?: false,
                    isCurrentWatchLater = saved?.isWatchLater ?: false,
                )
            }
            if (saved != null && saved.preferredEnhanceMode.isNotBlank()) {
                val perVideo = EnhanceMode.fromStored(saved.preferredEnhanceMode)
                val resolved = if (perVideo == EnhanceMode.AUTO) _uiState.value.globalDefaultEnhanceMode else perVideo
                if (resolved != _uiState.value.enhanceMode) {
                    _uiState.update {
                        it.copy(
                            preferredEnhanceMode = resolved.name,
                            enhanceMode = resolved,
                        )
                    }
                    recomputeEnhancePlan(reprepareIfPlaying = true)
                }
            }
            val safFolders = mediaRepository.safFoldersFlow.first()
            val sidecar = subtitleLoader.autoDetectSidecarSubtitle(
                videoUriString = item.uriString,
                videoFileName = item.fileName.ifBlank { item.title },
                safFolders = safFolders,
            )
            if (sidecar != null) {
                // Disable embedded text track so external sidecar renders cleanly without doubling
                setEmbeddedSubtitlesEnabled(false)
                _uiState.update {
                    it.copy(
                        externalSubtitleTrack = sidecar,
                        subtitlesDisabled = false,
                        statusBannerMessage = "Auto-loaded subtitle: ${sidecar.fileName}",
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun seekTo(positionMs: Long) {
        val duration = exoPlayer.duration.takeIf { it > 0L } ?: _uiState.value.machine.durationMs
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        _uiState.update { it.copy(machine = it.machine.copy(positionMs = clamped)) }
        updateExternalSubtitleCue(clamped)
        broadcastHostSyncIfNeeded(overridePosMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        val target = exoPlayer.currentPosition + deltaMs
        seekTo(target)
    }

    fun startOver() {
        seekTo(0L)
        _uiState.update { it.copy(resumedFromMs = null) }
    }

    fun dismissResumeNotice() {
        _uiState.update { it.copy(resumedFromMs = null) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun stepFrame(forward: Boolean) {
        exoPlayer.pause()
        val state = _uiState.value
        val target = PlaybackStateMachine.computeFrameStepPosition(
            currentPosMs = exoPlayer.currentPosition,
            durationMs = state.machine.durationMs,
            fps = state.videoFrameRateFps,
            forward = forward,
        )
        seekTo(target)
    }

    fun playNext() {
        val next = PlaybackStateMachine.nextIndex(_uiState.value.machine) ?: return
        persistCurrentPosition()
        exoPlayer.seekToDefaultPosition(next)
        exoPlayer.play()
    }

    fun playPrevious() {
        if (exoPlayer.currentPosition > 4_000L) {
            seekTo(0L)
            return
        }
        val prev = PlaybackStateMachine.previousIndex(_uiState.value.machine) ?: return
        persistCurrentPosition()
        exoPlayer.seekToDefaultPosition(prev)
        exoPlayer.play()
    }

    // ── Phase 5: Watch Flow Actions ─────────────────────────────────────────────

    private fun observeBookmarksForUri(uriString: String) {
        bookmarksJob?.cancel()
        bookmarksJob = viewModelScope.launch {
            mediaRepository.observeBookmarksForMedia(uriString).collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
    }

    fun addBookmarkAtCurrentPosition(label: String) {
        val item = _uiState.value.machine.currentItem ?: return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        viewModelScope.launch {
            mediaRepository.addBookmark(item.uriString, pos, label)
            _uiState.update {
                it.copy(
                    statusBannerMessage = appContext.getString(
                        R.string.watch_flow_bookmark_saved,
                        FormatUtils.formatDuration(pos),
                    ),
                )
            }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            mediaRepository.deleteBookmark(id)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val queue = _uiState.value.machine.queue
        if (index !in queue.indices) return
        if (index == _uiState.value.machine.currentIndex) return
        persistCurrentPosition()
        upNextDismissedForIndex = -1
        skipIntroDismissedForIndex = -1
        upNextCountdownAccumMs = 0L
        _uiState.update { it.copy(upNextState = UpNextCountdownState()) }
        exoPlayer.seekToDefaultPosition(index)
        exoPlayer.play()
    }

    fun playNextFromUpNext() {
        val next = PlaybackStateMachine.nextIndex(_uiState.value.machine) ?: return
        upNextCountdownAccumMs = 0L
        _uiState.update { it.copy(upNextState = UpNextCountdownState()) }
        persistCurrentPosition()
        exoPlayer.seekToDefaultPosition(next)
        exoPlayer.play()
    }

    fun cancelUpNext() {
        upNextDismissedForIndex = _uiState.value.machine.currentIndex
        upNextCountdownAccumMs = 0L
        _uiState.update { it.copy(upNextState = UpNextCountdownState()) }
    }

    fun triggerSkipIntro() {
        val skip = _uiState.value.skipIntroState
        if (!skip.isVisible) return
        skipIntroDismissedForIndex = _uiState.value.machine.currentIndex
        seekTo(skip.targetPositionMs)
        _uiState.update {
            it.copy(
                skipIntroState = SkipIntroState(isVisible = false, skipSeconds = it.skipIntroSeconds),
                statusBannerMessage = "Skipped intro (+${skip.skipSeconds}s)",
            )
        }
    }

    fun dismissSkipIntro() {
        skipIntroDismissedForIndex = _uiState.value.machine.currentIndex
        _uiState.update {
            it.copy(skipIntroState = SkipIntroState(isVisible = false, skipSeconds = it.skipIntroSeconds))
        }
    }

    fun toggleAutoPlayNext() {
        val next = !_uiState.value.autoPlayNextEnabled
        _uiState.update {
            it.copy(
                autoPlayNextEnabled = next,
                upNextState = if (!next) UpNextCountdownState() else it.upNextState,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setAutoPlayNextEnabled(next)
        }
    }

    fun toggleCurrentFavorite() {
        val item = _uiState.value.machine.currentItem ?: return
        if (item.isStream) return
        val next = !_uiState.value.isCurrentFavorite
        _uiState.update {
            it.copy(
                isCurrentFavorite = next,
                statusBannerMessage = if (next) "Added to Favorites" else "Removed from Favorites",
            )
        }
        viewModelScope.launch {
            mediaRepository.toggleFavorite(item.uriString)
        }
    }

    fun toggleCurrentWatchLater() {
        val item = _uiState.value.machine.currentItem ?: return
        if (item.isStream) return
        val next = !_uiState.value.isCurrentWatchLater
        _uiState.update {
            it.copy(
                isCurrentWatchLater = next,
                statusBannerMessage = if (next) {
                    appContext.getString(R.string.watch_flow_in_watch_later)
                } else {
                    "Removed from Watch Later"
                },
            )
        }
        viewModelScope.launch {
            mediaRepository.toggleWatchLater(item.uriString)
        }
    }

    fun onScreenshotCaptured(result: ScreenshotCaptureResult) {
        _uiState.update {
            it.copy(
                lastScreenshotResult = result,
                statusBannerMessage = if (result.success) {
                    appContext.getString(R.string.watch_flow_screenshot_saved)
                } else {
                    result.message.ifBlank { appContext.getString(R.string.watch_flow_screenshot_failed) }
                },
            )
        }
    }

    fun dismissScreenshotResult() {
        _uiState.update { it.copy(lastScreenshotResult = null) }
    }

    // ── Phase 6: Sync Watch & Enhanced Video Export Actions ─────────────────────

    private fun broadcastHostSyncIfNeeded(overridePosMs: Long? = null) {
        if (syncWatchController.state.value.role != SyncWatchRole.HOST) return
        val pos = overridePosMs ?: exoPlayer.currentPosition.coerceAtLeast(0L)
        syncWatchController.broadcastPlaybackState(
            positionMs = pos,
            isPlaying = exoPlayer.isPlaying,
            speed = _uiState.value.machine.effectiveSpeed,
        )
    }

    fun startEnhancedVideoExport() {
        val state = _uiState.value
        val item = state.machine.currentItem ?: return
        if (item.isStream || item.isAudioOnly) {
            _uiState.update {
                it.copy(statusBannerMessage = "Export is supported for local video files only.")
            }
            return
        }
        enhancedVideoExporter.startExport(
            sourceUriString = item.uriString,
            title = item.title,
            sourceWidth = state.videoWidth,
            sourceHeight = state.videoHeight,
            renderPlan = state.enhanceRenderPlan,
            onCompleted = {
                _uiState.update {
                    it.copy(statusBannerMessage = appContext.getString(R.string.export_enhanced_done))
                }
            },
        )
    }

    fun cancelEnhancedVideoExport() {
        enhancedVideoExporter.cancelExport()
    }

    fun dismissVideoExportStatus() {
        enhancedVideoExporter.clearStatus()
    }

    fun setSpeed(speed: Float) {
        _uiState.update { state ->
            val updated = PlaybackStateMachine.setSpeed(state.machine, speed)
            exoPlayer.playbackParameters = PlaybackParameters(updated.effectiveSpeed)
            state.copy(machine = updated)
        }
        broadcastHostSyncIfNeeded()
    }

    fun setBoost2x(boosted: Boolean) {
        _uiState.update { state ->
            val updated = PlaybackStateMachine.setBoost2x(state.machine, boosted)
            exoPlayer.playbackParameters = PlaybackParameters(updated.effectiveSpeed)
            state.copy(machine = updated)
        }
    }

    fun cycleLoopMode() {
        _uiState.update { state ->
            val updated = PlaybackStateMachine.cycleLoopMode(state.machine)
            exoPlayer.repeatMode = when (updated.loopMode) {
                LoopMode.OFF -> Player.REPEAT_MODE_OFF
                LoopMode.ONE -> Player.REPEAT_MODE_ONE
                LoopMode.ALL -> Player.REPEAT_MODE_ALL
            }
            state.copy(machine = updated)
        }
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        _uiState.update { it.copy(machine = it.machine.copy(aspectRatioMode = mode)) }
    }

    fun setCustomAspectRatio(ratio: Float) {
        _uiState.update {
            it.copy(
                machine = it.machine.copy(
                    aspectRatioMode = AspectRatioMode.CUSTOM,
                    customAspectRatio = ratio.coerceIn(0.8f, 3.0f),
                ),
            )
        }
    }

    fun setRotationLockMode(mode: RotationLockMode) {
        _uiState.update { it.copy(machine = it.machine.copy(rotationLockMode = mode)) }
    }

    fun toggleLocked() {
        _uiState.update { it.copy(machine = it.machine.copy(isLocked = !it.machine.isLocked)) }
    }

    fun setAbPointA() {
        _uiState.update { state ->
            state.copy(machine = PlaybackStateMachine.setAbPointA(state.machine, exoPlayer.currentPosition))
        }
    }

    fun setAbPointB() {
        _uiState.update { state ->
            state.copy(machine = PlaybackStateMachine.setAbPointB(state.machine, exoPlayer.currentPosition))
        }
    }

    fun clearAbRepeat() {
        _uiState.update { state ->
            state.copy(machine = PlaybackStateMachine.clearAbRepeat(state.machine))
        }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        _uiState.update { state ->
            state.copy(machine = PlaybackStateMachine.configureSleepTimer(state.machine, option))
        }
    }

    fun toggleBackgroundAudio() {
        val next = !_uiState.value.machine.backgroundAudioEnabled
        playerHolder.isBackgroundAudioAllowed = next
        _uiState.update { it.copy(machine = it.machine.copy(backgroundAudioEnabled = next)) }
    }

    fun selectAudioTrack(track: PlayerTrackInfo) {
        val groups = exoPlayer.currentTracks.groups
        val group = groups.getOrNull(track.groupIndex) ?: return
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(override)
            .build()
    }

    fun selectEmbeddedSubtitleTrack(track: PlayerTrackInfo) {
        val groups = exoPlayer.currentTracks.groups
        val group = groups.getOrNull(track.groupIndex) ?: return
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(override)
            .build()
        _uiState.update {
            it.copy(
                externalSubtitleTrack = null,
                activeExternalSubtitleText = "",
                subtitlesDisabled = false,
            )
        }
    }

    fun disableAllSubtitles() {
        setEmbeddedSubtitlesEnabled(false)
        _uiState.update {
            it.copy(
                externalSubtitleTrack = null,
                activeExternalSubtitleText = "",
                subtitlesDisabled = true,
            )
        }
    }

    fun loadExternalSubtitle(uri: Uri) {
        viewModelScope.launch {
            val parsed = subtitleLoader.loadFromUri(uri)
            if (parsed != null) {
                setEmbeddedSubtitlesEnabled(false)
                _uiState.update {
                    it.copy(
                        externalSubtitleTrack = parsed,
                        subtitlesDisabled = false,
                        statusBannerMessage = "Loaded subtitle: ${parsed.fileName} (${parsed.cues.size} lines)",
                    )
                }
                updateExternalSubtitleCue(exoPlayer.currentPosition)
            } else {
                _uiState.update {
                    it.copy(statusBannerMessage = "Could not parse subtitle file.")
                }
            }
        }
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        _uiState.update { it.copy(subtitleDelayMs = delayMs.coerceIn(-10_000L, 10_000L)) }
        updateExternalSubtitleCue(exoPlayer.currentPosition)
    }

    fun setSubtitleSizeScale(scale: Float) {
        _uiState.update { it.copy(subtitleSizeScale = scale.coerceIn(0.7f, 2.0f)) }
    }

    fun setPreferredEnhanceMode(mode: String) {
        setEnhanceMode(EnhanceMode.fromStored(mode))
    }

    fun setEnhanceMode(mode: EnhanceMode) {
        if (mode != EnhanceMode.OFF) {
            lastNonOffEnhanceMode = mode
        }
        val uri = _uiState.value.machine.currentItem?.uriString
        _uiState.update {
            it.copy(
                enhanceMode = mode,
                preferredEnhanceMode = mode.name,
                compareEnabled = if (mode == EnhanceMode.OFF) false else it.compareEnabled,
                performanceGuardState = if (mode != EnhanceMode.OFF && it.performanceGuardState.currentCeiling == ResolutionCeiling.OFF) {
                    PerformanceGuardState()
                } else {
                    it.performanceGuardState
                },
            )
        }
        recomputeEnhancePlan(reprepareIfPlaying = true)
        if (uri != null && _uiState.value.machine.currentItem?.isStream != true) {
            viewModelScope.launch {
                mediaRepository.setPreferredEnhanceMode(uri, mode.name)
            }
        }
    }

    fun quickToggleEnhance() {
        val current = _uiState.value.enhanceMode
        val next = if (current == EnhanceMode.OFF) {
            lastNonOffEnhanceMode.takeIf { it != EnhanceMode.OFF } ?: EnhanceMode.AUTO
        } else {
            EnhanceMode.OFF
        }
        setEnhanceMode(next)
    }

    fun updateCustomEnhance(settings: CustomEnhanceSettings) {
        val resolutionChanged = settings.targetCeiling != _uiState.value.customEnhance.targetCeiling
        _uiState.update {
            it.copy(
                enhanceMode = EnhanceMode.CUSTOM,
                preferredEnhanceMode = EnhanceMode.CUSTOM.name,
                customEnhance = settings,
            )
        }
        if (resolutionChanged) {
            recomputeEnhancePlan(reprepareIfPlaying = true)
        } else {
            recomputeEnhancePlan(reprepareIfPlaying = false)
        }
    }

    fun toggleCompare() {
        val state = _uiState.value
        if (state.machine.currentItem?.isAudioOnly == true) return
        if (state.enhanceMode == EnhanceMode.OFF) {
            // Turn Enhance on automatically when user taps Compare so they immediately see the split
            val targetMode = lastNonOffEnhanceMode.takeIf { it != EnhanceMode.OFF } ?: EnhanceMode.AUTO
            _uiState.update {
                it.copy(
                    enhanceMode = targetMode,
                    preferredEnhanceMode = targetMode.name,
                    compareEnabled = true,
                )
            }
            recomputeEnhancePlan(reprepareIfPlaying = true)
            return
        }
        _uiState.update { it.copy(compareEnabled = !it.compareEnabled) }
        recomputeEnhancePlan(reprepareIfPlaying = false)
    }

    fun setCompareSplitX(splitX: Float) {
        val clamped = splitX.coerceIn(0.05f, 0.95f)
        _uiState.update { it.copy(compareSplitX = clamped) }
        val updatedParams = _uiState.value.enhanceRenderPlan.shaderParams.copy(
            compareEnabled = _uiState.value.compareEnabled,
            compareSplitX = clamped,
        )
        enhancePipeline.updateLiveUniforms(updatedParams)
    }

    fun toggleBatterySaverEnhance() {
        val next = !_uiState.value.batterySaverEnhanceEnabled
        _uiState.update { it.copy(batterySaverEnhanceEnabled = next) }
        viewModelScope.launch {
            preferencesRepository.setBatterySaverEnhanceEnabled(next)
        }
        recomputeEnhancePlan(reprepareIfPlaying = true)
    }

    fun setGlobalDefaultEnhanceMode(mode: EnhanceMode) {
        viewModelScope.launch {
            preferencesRepository.setDefaultEnhanceMode(mode.name)
            _uiState.update {
                it.copy(
                    globalDefaultEnhanceMode = mode,
                    statusBannerMessage = appContext.getString(R.string.enhance_global_default_saved),
                )
            }
        }
    }

    fun toggleUseExternalDisplayTarget() {
        _uiState.update { it.copy(useExternalDisplayTarget = !it.useExternalDisplayTarget) }
        recomputeEnhancePlan(reprepareIfPlaying = true)
    }

    fun toggleStatsForNerds() {
        _uiState.update { it.copy(showStatsForNerds = !it.showStatsForNerds) }
        refreshStatsSnapshot()
    }

    fun resetPerformanceGuard() {
        _uiState.update { it.copy(performanceGuardState = PerformanceGuardState()) }
        recomputeEnhancePlan(reprepareIfPlaying = true)
    }

    // ── Phase 4: Cinema Picture Actions ─────────────────────────────────────────

    fun selectCinemaPicturePreset(preset: CinemaPicturePreset) {
        val current = _uiState.value.cinemaPicture
        val updated = if (preset == CinemaPicturePreset.CUSTOM) {
            current.copy(preset = CinemaPicturePreset.CUSTOM)
        } else {
            CinemaCalculator.picturePresetValues(preset).copy(
                deinterlaceEnabled = current.deinterlaceEnabled,
                hdrToneMapMode = current.hdrToneMapMode,
                matchRefreshRateEnabled = current.matchRefreshRateEnabled,
            )
        }
        updateCinemaPicture(updated)
        viewModelScope.launch { preferencesRepository.setDefaultPicturePreset(preset.name) }
    }

    fun updateCinemaPicture(settings: CinemaPictureSettings) {
        val prevNeedsGpu = _uiState.value.enhanceRenderPlan.requiresGpuPipeline
        _uiState.update { it.copy(cinemaPicture = settings) }
        val nextNeedsGpu = _uiState.value.enhanceRenderPlan.isActive || settings.requiresGpuPass
        // Only rebuild pipeline if transitioning between GPU-detached and GPU-attached; sliders move at 60fps!
        recomputeEnhancePlan(reprepareIfPlaying = prevNeedsGpu != nextNeedsGpu)
    }

    fun setHdrToneMapMode(mode: HdrToneMapMode) {
        val current = _uiState.value.cinemaPicture
        updateCinemaPicture(current.copy(hdrToneMapMode = mode))
    }

    fun toggleMatchRefreshRate() {
        val next = !_uiState.value.cinemaPicture.matchRefreshRateEnabled
        _uiState.update {
            it.copy(cinemaPicture = it.cinemaPicture.copy(matchRefreshRateEnabled = next))
        }
        viewModelScope.launch {
            preferencesRepository.setMatchRefreshRateEnabled(next)
        }
    }

    fun updateRefreshRateMatchResult(result: RefreshRateMatchResult) {
        _uiState.update { it.copy(refreshRateMatch = result) }
    }

    fun resetCinemaPicture() {
        val keepRefresh = _uiState.value.cinemaPicture.matchRefreshRateEnabled
        updateCinemaPicture(CinemaPictureSettings(matchRefreshRateEnabled = keepRefresh))
    }

    // ── Phase 4: Cinema Sound Actions ───────────────────────────────────────────

    fun selectAudioEqPreset(preset: AudioEqPreset) {
        val current = _uiState.value.cinemaAudio
        val updated = if (preset == AudioEqPreset.CUSTOM) {
            current.copy(preset = AudioEqPreset.CUSTOM)
        } else {
            current.copy(
                preset = preset,
                customBandGainsDb = CinemaCalculator.presetEqBandsDb(preset),
                clearVoiceEnabled = preset == AudioEqPreset.CLEAR_VOICE || current.clearVoiceEnabled,
                nightModeEnabled = preset == AudioEqPreset.NIGHT_MODE || current.nightModeEnabled,
            )
        }
        applyCinemaAudio(updated)
        viewModelScope.launch { preferencesRepository.setDefaultAudioEqPreset(preset.name) }
    }

    fun setCustomEqBandGain(bandIndex: Int, gainDb: Float) {
        val current = _uiState.value.cinemaAudio
        val bands = CinemaCalculator.computeEffectiveEqBandsDb(current).toMutableList()
        if (bandIndex in bands.indices) {
            bands[bandIndex] = gainDb.coerceIn(-12f, 12f)
        }
        applyCinemaAudio(
            current.copy(
                preset = AudioEqPreset.CUSTOM,
                customBandGainsDb = bands,
            ),
        )
    }

    fun setVolumeBoostPercent(percent: Int) {
        applyCinemaAudio(_uiState.value.cinemaAudio.copy(volumeBoostPercent = percent.coerceIn(0, 100)))
    }

    fun toggleClearVoice() {
        val current = _uiState.value.cinemaAudio
        applyCinemaAudio(current.copy(clearVoiceEnabled = !current.clearVoiceEnabled))
    }

    fun toggleNightModeAudio() {
        val current = _uiState.value.cinemaAudio
        applyCinemaAudio(current.copy(nightModeEnabled = !current.nightModeEnabled))
    }

    fun toggleMonoDownmix() {
        val current = _uiState.value.cinemaAudio
        applyCinemaAudio(current.copy(monoDownmixEnabled = !current.monoDownmixEnabled))
    }

    fun setAudioDelayMs(delayMs: Long) {
        val snapped = ((delayMs / 25L) * 25L).coerceIn(0L, 1_000L)
        applyCinemaAudio(_uiState.value.cinemaAudio.copy(audioDelayMs = snapped))
    }

    fun resetCinemaAudio() {
        applyCinemaAudio(CinemaAudioSettings())
        viewModelScope.launch { preferencesRepository.setDefaultAudioEqPreset(AudioEqPreset.FLAT.name) }
    }

    fun refreshAudioHardwareCapabilities() {
        val sessionId = exoPlayer.audioSessionId
        if (sessionId > 0) {
            cinemaAudioController.attachToAudioSession(sessionId)
        }
        _uiState.update {
            it.copy(audioHardwareCaps = cinemaAudioController.inspectHardwareCapabilities())
        }
    }

    private fun applyCinemaAudio(settings: CinemaAudioSettings) {
        _uiState.update { it.copy(cinemaAudio = settings) }
        val sessionId = exoPlayer.audioSessionId
        if (sessionId > 0) {
            cinemaAudioController.attachToAudioSession(sessionId)
        }
        cinemaAudioController.applySettings(settings)
        playerHolder.audioProcessor.updateSettings(
            monoDownmix = settings.monoDownmixEnabled,
            nightModeLimiter = settings.nightModeEnabled || settings.preset == AudioEqPreset.NIGHT_MODE,
            delayMs = settings.audioDelayMs,
        )
    }

    private fun recomputeEnhancePlan(reprepareIfPlaying: Boolean) {
        val state = _uiState.value
        val displayCap = capabilityReport?.display
        val (hdrToneStrength, hdrStatus) = CinemaCalculator.resolveHdrToneMap(
            isSourceHdr = state.isSourceHdr,
            isDisplayHdrSupported = displayCap?.isHdrSupported ?: false,
            displayHdrTypes = displayCap?.hdrTypes ?: emptyList(),
            mode = state.cinemaPicture.hdrToneMapMode,
        )

        val plan = EnhanceCalculator.buildRenderPlan(
            mode = state.enhanceMode,
            customSettings = state.customEnhance,
            sourceWidth = state.videoWidth,
            sourceHeight = state.videoHeight,
            phoneScreenWidth = phoneScreenSize.first,
            phoneScreenHeight = phoneScreenSize.second,
            externalDisplay = state.externalDisplay,
            useExternalDisplayTarget = state.useExternalDisplayTarget,
            capabilityReport = capabilityReport,
            performanceGuardCeiling = state.performanceGuardState.currentCeiling,
            batterySaverEnabled = state.batterySaverEnhanceEnabled,
            compareEnabled = state.compareEnabled,
            compareSplitX = state.compareSplitX,
            cinemaPicture = state.cinemaPicture,
            hdrToneMapStrength = hdrToneStrength,
        )
        val isAudioOnly = state.machine.currentItem?.isAudioOnly == true
        enhancePipeline.applyRenderPlan(
            plan = plan,
            isAudioOnly = isAudioOnly,
            reprepareIfPlaying = reprepareIfPlaying,
        )
        _uiState.update {
            it.copy(
                enhanceRenderPlan = plan,
                hdrStatusText = hdrStatus,
            )
        }
        refreshStatsSnapshot()
    }

    private fun refreshStatsSnapshot() {
        val state = _uiState.value
        val plan = state.enhanceRenderPlan
        val health = deviceTelemetryReader.readSnapshot()
        val tel = latestDecoderTelemetry
        val bufferAhead = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
        val gpuStatus = when {
            state.shaderFallbackActive -> "Fallback (Hardware Scale)"
            enhancePipeline.isShaderActive() && plan.isActive -> "ON (EASU + CAS + Picture)"
            enhancePipeline.isShaderActive() -> "ON (Cinema Picture)"
            else -> "OFF"
        }
        val displayLabel = if (plan.isUsingExternalDisplay && state.externalDisplay != null) {
            state.externalDisplay.name
        } else {
            "Phone"
        }

        _uiState.update {
            it.copy(
                statsForNerds = StatsForNerdsSnapshot(
                    engineLabel = it.engineType.label,
                    decoderName = tel.decoderName,
                    videoCodec = tel.videoCodec,
                    audioCodec = tel.audioCodec,
                    sourceWidth = it.videoWidth,
                    sourceHeight = it.videoHeight,
                    sourceFps = it.videoFrameRateFps,
                    enhancedWidth = if (plan.isActive) plan.renderWidth else it.videoWidth,
                    enhancedHeight = if (plan.isActive) plan.renderHeight else it.videoHeight,
                    displayWidth = plan.activeScreenWidth,
                    displayHeight = plan.activeScreenHeight,
                    displayLabel = displayLabel,
                    videoBitrateBps = tel.videoBitrateBps,
                    audioBitrateBps = tel.audioBitrateBps,
                    totalDroppedFrames = tel.totalDroppedFrames,
                    recentDroppedFrames = lastRecentDroppedCount,
                    bufferAheadMs = bufferAhead,
                    gpuEffectStatus = gpuStatus,
                    thermalStatusLabel = health.thermalLevel.label,
                    batteryPercent = health.batteryPercent,
                    isCharging = health.isCharging,
                    performanceGuardCeiling = it.performanceGuardState.currentCeiling,
                ),
            )
        }
    }

    fun requestSeekPreview(targetPositionMs: Long?) {
        previewJob?.cancel()
        if (targetPositionMs == null) {
            _uiState.update { it.copy(seekPreviewBitmap = null, seekPreviewPositionMs = null) }
            return
        }
        val uri = _uiState.value.machine.currentItem?.uriString ?: return
        _uiState.update { it.copy(seekPreviewPositionMs = targetPositionMs) }
        previewJob = viewModelScope.launch {
            val bmp = thumbnailCacheManager.getSeekPreviewFrame(uri, targetPositionMs)
            _uiState.update { state ->
                if (state.seekPreviewPositionMs != null) {
                    state.copy(seekPreviewBitmap = bmp)
                } else {
                    state
                }
            }
        }
    }

    fun onUserLeavingPlayerScreen() {
        persistCurrentPosition()
        if (!_uiState.value.machine.backgroundAudioEnabled && !playerHolder.isBackgroundAudioAllowed) {
            exoPlayer.pause()
        }
    }

    private fun setEmbeddedSubtitlesEnabled(enabled: Boolean) {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
    }

    private fun parseTracks(tracks: Tracks) {
        val audioList = mutableListOf<PlayerTrackInfo>()
        val subList = mutableListOf<PlayerTrackInfo>()
        var detectedFps = _uiState.value.videoFrameRateFps

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        if (fmt.frameRate > 1f) {
                            detectedFps = fmt.frameRate
                        }
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language?.uppercase() ?: "UND"
                        val ch = if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                        val codec = fmt.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty()
                        val label = fmt.label?.takeIf { it.isNotBlank() }
                            ?: listOf("Track ${audioList.size + 1}", lang, ch, codec)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                        audioList.add(
                            PlayerTrackInfo(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                language = lang,
                                codec = codec,
                                channelCount = fmt.channelCount.coerceAtLeast(0),
                                isSelected = group.isTrackSelected(i),
                            ),
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language?.uppercase() ?: "UND"
                        val codec = fmt.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty()
                        val label = fmt.label?.takeIf { it.isNotBlank() }
                            ?: listOf("Subtitle ${subList.size + 1}", lang, codec)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                        subList.add(
                            PlayerTrackInfo(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                language = lang,
                                codec = codec,
                                isSelected = group.isTrackSelected(i),
                            ),
                        )
                    }
                }
            }
        }

        _uiState.update {
            it.copy(
                audioTracks = audioList,
                embeddedSubtitleTracks = subList,
                videoFrameRateFps = detectedFps,
            )
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var lastTime = System.currentTimeMillis()
            while (true) {
                delay(250)
                val now = System.currentTimeMillis()
                val elapsed = (now - lastTime).coerceIn(0L, 1000L)
                lastTime = now

                val player = exoPlayer
                if (player.playbackState == Player.STATE_IDLE) continue

                val pos = player.currentPosition.coerceAtLeast(0L)
                val buffered = player.bufferedPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it > 0L } ?: _uiState.value.machine.durationMs

                // A-B Repeat automatic jump
                val jumpToA = PlaybackStateMachine.resolveAbRepeatJump(_uiState.value.machine, pos)
                if (jumpToA != null) {
                    player.seekTo(jumpToA)
                }

                // Sleep timer countdown
                if (player.isPlaying) {
                    val (updatedMachine, shouldPause) = PlaybackStateMachine.tickSleepTimer(
                        _uiState.value.machine,
                        elapsed,
                    )
                    if (shouldPause) {
                        player.pause()
                        _uiState.update {
                            it.copy(
                                machine = updatedMachine.copy(positionMs = pos, durationMs = dur),
                                bufferedPositionMs = buffered,
                                statusBannerMessage = "Sleep timer paused playback",
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                machine = updatedMachine.copy(positionMs = pos, durationMs = dur),
                                bufferedPositionMs = buffered,
                            )
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            machine = it.machine.copy(positionMs = pos, durationMs = dur),
                            bufferedPositionMs = buffered,
                        )
                    }
                }

                updateExternalSubtitleCue(pos)
                evaluateWatchFlowOverlays(pos = pos, dur = dur, elapsedMs = elapsed, isPlaying = player.isPlaying)

                // Save resume position & record watch time every 3 seconds while playing
                if (player.isPlaying && now - lastSavedTickMs >= 3_000L) {
                    lastSavedTickMs = now
                    persistCurrentPosition()
                    broadcastHostSyncIfNeeded(overridePosMs = pos)
                    val currentItem = _uiState.value.machine.currentItem
                    if (currentItem != null && !currentItem.isStream) {
                        viewModelScope.launch {
                            mediaRepository.addWatchDuration(currentItem.uriString, 3_000L)
                        }
                    }
                }

                if (now - lastGuardTickMs >= 3_000L) {
                    lastGuardTickMs = now
                    val droppedInWindow = enhancePipeline.consumeWindowDroppedFrames()
                    lastRecentDroppedCount = droppedInWindow

                    val state = _uiState.value
                    if (player.isPlaying && state.enhanceRenderPlan.isActive) {
                        val health = deviceTelemetryReader.readSnapshot()
                        val decision = PerformanceGuard.evaluate(
                            state = state.performanceGuardState,
                            telemetry = PerformanceTelemetry(
                                droppedFramesInWindow = droppedInWindow,
                                windowDurationMs = 3_000L,
                                thermalLevel = health.thermalLevel,
                                batteryPercent = health.batteryPercent,
                                isCharging = health.isCharging,
                                batterySaverEnabled = state.batterySaverEnhanceEnabled,
                            ),
                        )
                        val ceilingChanged = decision.newState.currentCeiling != state.performanceGuardState.currentCeiling
                        _uiState.update {
                            it.copy(
                                performanceGuardState = decision.newState,
                                statusBannerMessage = if (decision.steppedDown) {
                                    appContext.getString(R.string.enhance_perf_guard_lowered)
                                } else {
                                    it.statusBannerMessage
                                },
                            )
                        }
                        if (ceilingChanged) {
                            recomputeEnhancePlan(reprepareIfPlaying = true)
                        }
                    }

                    if (_uiState.value.showStatsForNerds) {
                        refreshStatsSnapshot()
                    }
                }
            }
        }
    }

    private fun updateExternalSubtitleCue(positionMs: Long) {
        val state = _uiState.value
        val track = state.externalSubtitleTrack
        val text = if (track != null && !state.subtitlesDisabled) {
            track.activeCuesAt(positionMs, state.subtitleDelayMs)
                .joinToString("\n") { it.text }
        } else {
            ""
        }
        if (text != state.activeExternalSubtitleText) {
            _uiState.update { it.copy(activeExternalSubtitleText = text) }
        }
    }

    private fun onMediaEnded() {
        persistCurrentPosition()
        val state = _uiState.value
        if (state.machine.sleepTimerOption == SleepTimerOption.END_OF_VIDEO) {
            exoPlayer.pause()
            _uiState.update {
                it.copy(
                    machine = it.machine.copy(
                        sleepTimerOption = SleepTimerOption.OFF,
                        sleepRemainingMs = 0L,
                        isPlaying = false,
                    ),
                    statusBannerMessage = "Sleep timer paused at end of video",
                )
            }
        }
    }

    private fun persistCurrentPosition() {
        val item = _uiState.value.machine.currentItem ?: return
        if (item.isStream) return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.takeIf { it > 0L } ?: item.durationMs
        viewModelScope.launch {
            mediaRepository.recordPlaybackProgress(item.uriString, pos, dur)
        }
    }

    private fun evaluateWatchFlowOverlays(
        pos: Long,
        dur: Long,
        elapsedMs: Long,
        isPlaying: Boolean,
    ) {
        val state = _uiState.value
        val machine = state.machine
        val currentIdx = machine.currentIndex
        val isAudioOnly = machine.currentItem?.isAudioOnly == true

        // 1. Smart Skip Intro pill
        val skipState = WatchFlowCalculator.resolveSkipIntroState(
            positionMs = pos,
            durationMs = dur,
            skipIntroSeconds = state.skipIntroSeconds,
            alreadyDismissedOrUsed = skipIntroDismissedForIndex == currentIdx,
            isAudioOnly = isAudioOnly,
        )
        if (skipState != state.skipIntroState) {
            _uiState.update { it.copy(skipIntroState = skipState) }
        }

        // 2. Floating Up Next countdown card
        val nextIdx = PlaybackStateMachine.nextIndex(machine)
        val hasNext = nextIdx != null && nextIdx != currentIdx
        val shouldShow = WatchFlowCalculator.shouldShowUpNext(
            positionMs = pos,
            durationMs = dur,
            hasNextItem = hasNext,
            autoPlayNextEnabled = state.autoPlayNextEnabled,
            dismissedForCurrentIndex = upNextDismissedForIndex == currentIdx,
            isLoopOne = machine.loopMode == LoopMode.ONE,
        )

        if (shouldShow && nextIdx != null) {
            val nextItem = machine.queue.getOrNull(nextIdx)
            val currentUpNext = state.upNextState
            if (!currentUpNext.isVisible || currentUpNext.triggeredForIndex != currentIdx) {
                val remSec = ((dur - pos) / 1_000L).toInt().coerceAtLeast(1)
                val initialCountdown = minOf(state.upNextCountdownSec, remSec).coerceAtLeast(3)
                upNextCountdownAccumMs = 0L
                _uiState.update {
                    it.copy(
                        upNextState = UpNextCountdownState(
                            isVisible = true,
                            nextItem = nextItem,
                            secondsRemaining = initialCountdown,
                            totalSeconds = initialCountdown,
                            triggeredForIndex = currentIdx,
                        ),
                    )
                }
            } else if (isPlaying) {
                upNextCountdownAccumMs += elapsedMs
                if (upNextCountdownAccumMs >= 1_000L) {
                    val ticks = (upNextCountdownAccumMs / 1_000L).toInt()
                    upNextCountdownAccumMs %= 1_000L
                    val nextSec = (currentUpNext.secondsRemaining - ticks).coerceAtLeast(0)
                    if (nextSec <= 0) {
                        playNextFromUpNext()
                    } else {
                        _uiState.update {
                            it.copy(upNextState = currentUpNext.copy(secondsRemaining = nextSec))
                        }
                    }
                }
            }
        } else if (state.upNextState.isVisible) {
            upNextCountdownAccumMs = 0L
            _uiState.update { it.copy(upNextState = UpNextCountdownState()) }
        }
    }

    override fun onCleared() {
        pollingJob?.cancel()
        previewJob?.cancel()
        bookmarksJob?.cancel()
        persistCurrentPosition()
        enhancePipeline.release()
        cinemaAudioController.releaseEffects()
        exoPlayer.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        fun factory(appContext: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PlayerViewModel(
                        appContext = appContext.applicationContext,
                        playerHolder = container.playerHolder,
                        mediaRepository = container.mediaLibraryRepository,
                        preferencesRepository = container.preferencesRepository,
                        capabilityChecker = container.deviceCapabilityChecker,
                        thumbnailCacheManager = container.thumbnailCacheManager,
                        subtitleLoader = container.subtitleLoader,
                        externalDisplayMonitor = container.externalDisplayMonitor,
                        deviceTelemetryReader = container.deviceTelemetryReader,
                        cinemaAudioController = container.cinemaAudioController,
                        syncWatchController = container.syncWatchController,
                        enhancedVideoExporter = container.enhancedVideoExporter,
                    ) as T
                }
            }
    }
}
