package com.example.ui.player

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.domain.cinema.CinemaPicturePreset
import com.example.domain.enhance.EnhanceMode
import com.example.domain.player.AspectRatioMode
import com.example.domain.player.PlayerEngineType
import com.example.domain.player.RotationLockMode
import com.example.domain.share.SyncWatchRole
import com.example.player.capture.FrameScreenshotCapturer
import com.example.player.display.DisplayRefreshRateController
import com.example.ui.components.WhatEnhanceCantDoSheet
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.CinemaBlackBackground
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HighlightAmber
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClearPlayPlayerScreen(
    viewModel: PlayerViewModel,
    isInPipMode: Boolean,
    onRequestPip: (videoWidth: Int, videoHeight: Int) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf(PlayerActiveSheet.NONE) }
    var showHonestLimits by remember { mutableStateOf(false) }
    var hudState by remember { mutableStateOf<GestureHudState>(GestureHudState.None) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Pinch-to-zoom & pan transform state
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Scrubbing seek bar state
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }

    // Brightness & volume tracking
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var brightnessFraction by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: 0.5f
        mutableFloatStateOf(if (current in 0f..1f) current else 0.5f)
    }
    var volumeFraction by remember {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf(cur.toFloat() / max.toFloat())
    }

    // Cumulative double-tap seek tracker
    var doubleTapCount by remember { mutableIntStateOf(0) }
    var doubleTapForward by remember { mutableStateOf(true) }
    var doubleTapToken by remember { mutableIntStateOf(0) }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.loadExternalSubtitle(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.toggleBackgroundAudio()
    }

    fun exitPlayer() {
        viewModel.onUserLeavingPlayerScreen()
        onBack()
    }

    BackHandler { exitPlayer() }

    // Manage immersive system bars & keep screen on while playing
    DisposableEffect(activity, view) {
        val window = activity?.window
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            val w = activity?.window
            if (w != null) {
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val attrs = w.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = attrs
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
            }
            DisplayRefreshRateController.restoreDefault(activity)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Apply display refresh-rate matching (when supported on device & enabled)
    LaunchedEffect(activity, uiState.videoFrameRateFps, uiState.cinemaPicture.matchRefreshRateEnabled) {
        val result = DisplayRefreshRateController.inspectAndApply(
            activity = activity,
            videoFps = uiState.videoFrameRateFps,
            matchEnabled = uiState.cinemaPicture.matchRefreshRateEnabled,
        )
        viewModel.updateRefreshRateMatchResult(result)
    }

    // Apply rotation lock preference
    LaunchedEffect(uiState.machine.rotationLockMode) {
        activity?.requestedOrientation = when (uiState.machine.rotationLockMode) {
            RotationLockMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            RotationLockMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            RotationLockMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    // Auto-hide controls after 3.5 seconds while playing
    LaunchedEffect(controlsVisible, uiState.machine.isPlaying, activeSheet, isScrubbing, lastInteractionMs) {
        if (controlsVisible && uiState.machine.isPlaying && activeSheet == PlayerActiveSheet.NONE && !isScrubbing) {
            delay(3_500)
            controlsVisible = false
        }
    }

    // Clear double-tap HUD after 850ms
    LaunchedEffect(doubleTapToken) {
        if (doubleTapToken > 0) {
            delay(850)
            doubleTapCount = 0
            if (hudState is GestureHudState.DoubleTapSeek) {
                hudState = GestureHudState.None
            }
        }
    }

    // Auto-dismiss transient status banner
    LaunchedEffect(uiState.statusBannerMessage) {
        if (uiState.statusBannerMessage != null) {
            delay(3_200)
            viewModel.dismissStatusBanner()
        }
    }

    // Auto-dismiss resume notice after 5 seconds
    LaunchedEffect(uiState.resumedFromMs) {
        if (uiState.resumedFromMs != null) {
            delay(5_000)
            viewModel.dismissResumeNotice()
        }
    }

    // Auto-dismiss screenshot share banner after 6 seconds
    LaunchedEffect(uiState.lastScreenshotResult) {
        if (uiState.lastScreenshotResult != null) {
            delay(6_000)
            viewModel.dismissScreenshotResult()
        }
    }

    val currentItem = uiState.machine.currentItem

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlackBackground)
            .testTag("clearplay_player_screen"),
    ) {
        // Video surface (Media3 PlayerView with custom aspect ratio & pinch-zoom/pan)
        if (currentItem?.isAudioOnly == true) {
            // Dedicated Midnight Cinema Audio Playback Backdrop
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = ElectricViolet.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.size(132.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(58.dp),
                        )
                    }
                }
                Text(
                    text = currentItem.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val forcedAspectRatio: Float? = when (uiState.machine.aspectRatioMode) {
                AspectRatioMode.RATIO_16_9 -> 16f / 9f
                AspectRatioMode.RATIO_4_3 -> 4f / 3f
                AspectRatioMode.RATIO_21_9 -> 21f / 9f
                AspectRatioMode.CUSTOM -> uiState.machine.customAspectRatio
                else -> null
            }

            val videoBoxModifier = Modifier
                .align(Alignment.Center)
                .then(
                    if (forcedAspectRatio != null) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(forcedAspectRatio)
                    } else {
                        Modifier.fillMaxSize()
                    },
                )
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panOffset.x,
                    translationY = panOffset.y,
                )

            Box(modifier = videoBoxModifier) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            player = viewModel.exoPlayer
                        }.also { playerViewRef = it }
                    },
                    update = { pv ->
                        playerViewRef = pv
                        if (pv.player !== viewModel.exoPlayer) {
                            pv.player = viewModel.exoPlayer
                        }
                        pv.resizeMode = when (uiState.machine.aspectRatioMode) {
                            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioMode.CROP, AspectRatioMode.SMART_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            AspectRatioMode.RATIO_16_9,
                            AspectRatioMode.RATIO_4_3,
                            AspectRatioMode.RATIO_21_9,
                            AspectRatioMode.CUSTOM,
                            -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        }
                        pv.subtitleView?.setFractionalTextSize(0.0533f * uiState.subtitleSizeScale)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // External parsed SRT/ASS/VTT subtitle overlay
        if (uiState.activeExternalSubtitleText.isNotBlank() && !isInPipMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = if (controlsVisible) 138.dp else 36.dp,
                    ),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = uiState.activeExternalSubtitleText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (17f * uiState.subtitleSizeScale).sp,
                            lineHeight = (23f * uiState.subtitleSizeScale).sp,
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Interactive gesture layer
        PlayerGestureSurface(
            isLocked = uiState.machine.isLocked,
            isInPipMode = isInPipMode,
            currentPositionMs = uiState.machine.positionMs,
            durationMs = uiState.machine.durationMs,
            onSingleTap = {
                controlsVisible = !controlsVisible
                lastInteractionMs = System.currentTimeMillis()
            },
            onDoubleTapSeek = { forward ->
                doubleTapCount = if (doubleTapForward == forward) doubleTapCount + 1 else 1
                doubleTapForward = forward
                doubleTapToken += 1
                viewModel.seekBy(if (forward) 10_000L else -10_000L)
                hudState = GestureHudState.DoubleTapSeek(
                    forward = forward,
                    totalDeltaSec = doubleTapCount * 10,
                )
            },
            onLongPressBoostChange = { boosted ->
                viewModel.setBoost2x(boosted)
                hudState = if (boosted) GestureHudState.SpeedBoost2x else GestureHudState.None
            },
            onBrightnessDelta = { delta ->
                brightnessFraction = (brightnessFraction + delta).coerceIn(0.01f, 1f)
                activity?.window?.let { w ->
                    val attrs = w.attributes
                    attrs.screenBrightness = brightnessFraction
                    w.attributes = attrs
                }
                hudState = GestureHudState.Brightness(brightnessFraction)
            },
            onVolumeDelta = { delta ->
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                volumeFraction = (volumeFraction + delta).coerceIn(0f, 1f)
                val targetVol = (volumeFraction * maxVol).toInt().coerceIn(0, maxVol)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                hudState = GestureHudState.Volume(volumeFraction)
            },
            onHorizontalSeekUpdate = { targetMs, deltaMs ->
                hudState = GestureHudState.HorizontalSeek(targetMs, deltaMs)
                viewModel.requestSeekPreview(targetMs)
            },
            onHorizontalSeekCommit = { targetMs ->
                viewModel.seekTo(targetMs)
                viewModel.requestSeekPreview(null)
            },
            onZoomPanChange = { zoomDelta, panDelta ->
                val nextZoom = (zoomScale * zoomDelta).coerceIn(0.75f, 4.0f)
                zoomScale = nextZoom
                panOffset = if (nextZoom <= 1.02f) {
                    Offset.Zero
                } else {
                    Offset(
                        x = (panOffset.x + panDelta.x).coerceIn(-600f, 600f),
                        y = (panOffset.y + panDelta.y).coerceIn(-400f, 400f),
                    )
                }
            },
            onGestureEnd = {
                if (hudState !is GestureHudState.DoubleTapSeek && hudState !is GestureHudState.SpeedBoost2x) {
                    hudState = GestureHudState.None
                }
            },
        )

        // Buffering spinner
        if (uiState.isBuffering && !isInPipMode) {
            CircularProgressIndicator(
                color = AccentCyan,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Playback error card
        if (uiState.errorMessage != null && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.isNetworkError) R.string.player_network_error else R.string.player_codec_error,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = { exitPlayer() }) {
                        Text(stringResource(R.string.action_back), color = AccentCyan)
                    }
                }
            }
        }

        // Gesture HUD indicators (Brightness, Volume, Horizontal Seek, Double-Tap, 2× Boost)
        if (!isInPipMode) {
            GestureHudOverlay(hudState = hudState)
        }

        // Real-Time GPU Compare Split Overlay (Original left / Enhanced right)
        if (uiState.compareEnabled && !isInPipMode && currentItem?.isAudioOnly != true) {
            CompareSplitOverlay(
                splitX = uiState.compareSplitX,
                sourceLabel = if (uiState.videoWidth > 0) "${uiState.videoWidth}×${uiState.videoHeight}" else "Source",
                enhancedLabel = uiState.enhanceRenderPlan.honestUpscaleLabel,
                onSplitXChange = viewModel::setCompareSplitX,
                onExitCompare = viewModel::toggleCompare,
            )
        }

        // Stats for Nerds live technical overlay
        if (uiState.showStatsForNerds && !isInPipMode) {
            StatsForNerdsOverlay(
                stats = uiState.statsForNerds,
                honestUpscaleLabel = uiState.enhanceRenderPlan.honestUpscaleLabel,
                onClose = viewModel::toggleStatsForNerds,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 12.dp, top = if (controlsVisible) 114.dp else 14.dp),
            )
        }

        // Reset zoom pill when pinched-zoomed
        if (zoomScale > 1.05f && !isInPipMode && controlsVisible && !uiState.machine.isLocked) {
            Surface(
                onClick = {
                    zoomScale = 1f
                    panOffset = Offset.Zero
                },
                shape = RoundedCornerShape(999.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.player_reset_zoom)} (${String.format(Locale.US, "%.1f×", zoomScale)})",
                    style = TechMonoSmall,
                    color = AccentCyan,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Resumed-from notice chip
        if (uiState.resumedFromMs != null && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (controlsVisible) 160.dp else 44.dp),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.player_resumed_from,
                            FormatUtils.formatDuration(uiState.resumedFromMs ?: 0L),
                        ),
                        style = TechMonoSmall,
                        color = Color.White,
                    )
                    TextButton(onClick = viewModel::startOver) {
                        Text(
                            text = stringResource(R.string.player_start_over),
                            color = AccentCyan,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // Transient status banner (auto-loaded subtitles, sleep timer, etc.)
        if (uiState.statusBannerMessage != null && uiState.lastScreenshotResult == null && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp),
            ) {
                Text(
                    text = uiState.statusBannerMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Screenshot saved banner with quick Share button
        if (!isInPipMode) {
            ScreenshotCapturedCard(
                result = uiState.lastScreenshotResult,
                onShare = { uriString ->
                    runCatching {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share frame"))
                    }
                    viewModel.dismissScreenshotResult()
                },
                onDismiss = viewModel::dismissScreenshotResult,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp, start = 16.dp, end = 16.dp),
            )
        }

        // Phase 5: Smart Skip Intro pill & Floating Up Next countdown card
        if (!isInPipMode && !uiState.machine.isLocked && !uiState.compareEnabled) {
            SkipIntroOverlayPill(
                state = uiState.skipIntroState,
                onSkip = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.triggerSkipIntro()
                },
                onDismiss = viewModel::dismissSkipIntro,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = if (controlsVisible) 156.dp else 28.dp),
            )

            UpNextCountdownCard(
                state = uiState.upNextState,
                onPlayNow = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.playNextFromUpNext()
                },
                onCancel = viewModel::cancelUpNext,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = if (controlsVisible) 156.dp else 28.dp),
            )
        }

        // Auto-hiding Glass Controls Overlay (completely hidden in PiP)
        if (!isInPipMode) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (uiState.machine.isLocked) {
                    // Locked state: only floating unlock pill
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(24.dp),
                    ) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.toggleLocked()
                                lastInteractionMs = System.currentTimeMillis()
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = CinemaGlass,
                            border = BorderStroke(1.dp, HighlightAmber.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .testTag("player_unlock_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = stringResource(R.string.player_unlock),
                                    tint = HighlightAmber,
                                )
                                Text(
                                    text = stringResource(R.string.player_locked_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // TOP GLASS BAR
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.86f), Color.Transparent),
                                    ),
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { exitPlayer() },
                                modifier = Modifier.testTag("player_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = Color.White,
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentItem?.title.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val engineText = stringResource(
                                    if (uiState.engineType == PlayerEngineType.COMPATIBILITY) {
                                        R.string.player_engine_compatibility
                                    } else {
                                        R.string.player_engine_hardware
                                    },
                                )
                                val hdrBadge = if (uiState.isSourceHdr) " • HDR" else ""
                                Text(
                                    text = engineText +
                                        (if (uiState.videoWidth > 0) " • ${uiState.videoWidth}×${uiState.videoHeight}" else "") +
                                        hdrBadge,
                                    style = TechMonoSmall,
                                    color = AccentCyan.copy(alpha = 0.88f),
                                )
                            }

                            // Enhance Button (Tap: quick On/Off toggle • Long-press: Enhance Settings & Compare)
                            val enhanceActive = uiState.enhanceRenderPlan.isActive
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (enhanceActive) {
                                    ElectricViolet.copy(alpha = 0.45f)
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (enhanceActive) AccentCyan.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.25f),
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .combinedClickable(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.quickToggleEnhance()
                                            lastInteractionMs = System.currentTimeMillis()
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            activeSheet = PlayerActiveSheet.ENHANCE
                                            lastInteractionMs = System.currentTimeMillis()
                                        },
                                    )
                                    .testTag("player_enhance_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Enhance (tap toggle, long-press settings)",
                                        tint = if (enhanceActive) AccentCyan else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = if (uiState.enhanceMode == EnhanceMode.OFF) {
                                            "Enhance Off"
                                        } else {
                                            uiState.enhanceMode.shortLabel
                                        },
                                        style = TechMonoSmall,
                                        color = Color.White,
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    activeSheet = PlayerActiveSheet.SUBTITLES
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                modifier = Modifier.testTag("player_subtitles_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ClosedCaption,
                                    contentDescription = stringResource(R.string.player_subtitles),
                                    tint = if (!uiState.subtitlesDisabled && (uiState.externalSubtitleTrack != null || uiState.embeddedSubtitleTracks.any { it.isSelected })) {
                                        AccentCyan
                                    } else {
                                        Color.White
                                    },
                                )
                            }

                            IconButton(
                                onClick = {
                                    viewModel.refreshAudioHardwareCapabilities()
                                    activeSheet = PlayerActiveSheet.AUDIO
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                modifier = Modifier.testTag("player_audio_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Audiotrack,
                                    contentDescription = stringResource(R.string.cinema_sound_title),
                                    tint = if (uiState.cinemaAudio.volumeBoostPercent > 0 ||
                                        uiState.cinemaAudio.clearVoiceEnabled ||
                                        uiState.cinemaAudio.nightModeEnabled ||
                                        uiState.cinemaAudio.audioDelayMs > 0L
                                    ) {
                                        AccentCyan
                                    } else {
                                        Color.White
                                    },
                                )
                            }

                            IconButton(
                                onClick = {
                                    activeSheet = PlayerActiveSheet.MORE
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                modifier = Modifier.testTag("player_more_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.player_more),
                                    tint = Color.White,
                                )
                            }
                        }

                        // Live Honest Resolution Chip (tappable to open Enhance Settings & Compare)
                        if (uiState.showLiveEnhanceChip && currentItem?.isAudioOnly != true && !uiState.compareEnabled) {
                            Surface(
                                onClick = {
                                    activeSheet = PlayerActiveSheet.ENHANCE
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = CinemaGlass.copy(alpha = 0.82f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (uiState.enhanceRenderPlan.isActive) {
                                        AccentCyan.copy(alpha = 0.55f)
                                    } else {
                                        Color.White.copy(alpha = 0.22f)
                                    },
                                ),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                                    .testTag("player_live_enhance_info_chip"),
                            ) {
                                Text(
                                    text = uiState.enhanceRenderPlan.liveInfoChip,
                                    style = TechMonoSmall,
                                    color = if (uiState.enhanceRenderPlan.isActive) AccentCyan else Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }

                        // Phase 6: Active Sync Watch badge chip
                        if (uiState.syncWatchState.role != SyncWatchRole.IDLE) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ElectricViolet.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.78f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, end = 14.dp)
                                    .testTag("player_sync_watch_badge"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = AccentCyan,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.sync_watch_active_chip,
                                            uiState.syncWatchState.roomCode.ifBlank { uiState.syncWatchState.role.name },
                                        ),
                                        style = TechMonoSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        // CENTER TRANSPORT CLUSTER
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.playPrevious()
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                enabled = uiState.machine.hasPrevious,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(R.string.player_previous),
                                    tint = if (uiState.machine.hasPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(32.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    viewModel.seekBy(-10_000L)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("player_rewind_10_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = stringResource(R.string.player_rewind_10),
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                            }

                            Surface(
                                onClick = {
                                    viewModel.togglePlayPause()
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                shape = CircleShape,
                                color = ElectricViolet.copy(alpha = 0.92f),
                                border = BorderStroke(1.5.dp, AccentCyan.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .size(68.dp)
                                    .testTag("player_play_pause_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (uiState.machine.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (uiState.machine.isPlaying) R.string.player_pause else R.string.player_play,
                                        ),
                                        tint = Color.White,
                                        modifier = Modifier.size(38.dp),
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    viewModel.seekBy(10_000L)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("player_forward_10_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = stringResource(R.string.player_forward_10),
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    viewModel.playNext()
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                enabled = uiState.machine.hasNext,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(R.string.player_next),
                                    tint = if (uiState.machine.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        // BOTTOM GLASS BAR (Thumbnail Preview + Seek Bar + Action Strip)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f)),
                                    ),
                                )
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            // Seek thumbnail preview bubble when scrubbing
                            if (isScrubbing && uiState.seekPreviewPositionMs != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CinemaGlass,
                                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(bottom = 8.dp),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(6.dp),
                                    ) {
                                        val bmp = uiState.seekPreviewBitmap
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Frame preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(148.dp)
                                                    .height(84.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                        Text(
                                            text = FormatUtils.formatDuration(uiState.seekPreviewPositionMs ?: 0L),
                                            style = TechMonoMedium,
                                            color = AccentCyan,
                                        )
                                    }
                                }
                            }

                            val safeDuration = uiState.machine.durationMs.coerceAtLeast(1L)
                            val activePos = if (isScrubbing) scrubPositionMs else uiState.machine.positionMs

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = FormatUtils.formatDuration(activePos),
                                    style = TechMonoSmall,
                                    color = Color.White,
                                )
                                if (uiState.machine.isAbRepeatActive) {
                                    Text(
                                        text = "A–B ${FormatUtils.formatDuration(uiState.machine.abRepeatStartMs ?: 0L)}–${FormatUtils.formatDuration(uiState.machine.abRepeatEndMs ?: 0L)}",
                                        style = TechMonoSmall,
                                        color = HighlightAmber,
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatDuration(uiState.machine.durationMs),
                                    style = TechMonoSmall,
                                    color = Color.White.copy(alpha = 0.75f),
                                )
                            }

                            Slider(
                                value = (activePos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                                onValueChange = { frac ->
                                    isScrubbing = true
                                    val target = (frac * safeDuration).toLong()
                                    scrubPositionMs = target
                                    viewModel.requestSeekPreview(target)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                onValueChangeFinished = {
                                    isScrubbing = false
                                    viewModel.seekTo(scrubPositionMs)
                                    viewModel.requestSeekPreview(null)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = AccentCyan,
                                    activeTrackColor = ElectricViolet,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_seek_slider"),
                            )

                            // Quick action buttons strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayerActionPill(
                                    icon = Icons.Rounded.Speed,
                                    label = String.format(Locale.US, "%.2g×", uiState.machine.baseSpeed),
                                    highlighted = uiState.machine.baseSpeed != 1.0f,
                                    onClick = {
                                        activeSheet = PlayerActiveSheet.SPEED
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.AspectRatio,
                                    label = uiState.machine.aspectRatioMode.label,
                                    highlighted = uiState.machine.aspectRatioMode != AspectRatioMode.FIT,
                                    onClick = {
                                        activeSheet = PlayerActiveSheet.ASPECT
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.ScreenRotation,
                                    label = uiState.machine.rotationLockMode.label,
                                    highlighted = uiState.machine.rotationLockMode != RotationLockMode.AUTO,
                                    onClick = {
                                        val next = when (uiState.machine.rotationLockMode) {
                                            RotationLockMode.AUTO -> RotationLockMode.LANDSCAPE
                                            RotationLockMode.LANDSCAPE -> RotationLockMode.PORTRAIT
                                            RotationLockMode.PORTRAIT -> RotationLockMode.AUTO
                                        }
                                        viewModel.setRotationLockMode(next)
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.Tune,
                                    label = stringResource(R.string.player_picture_pill),
                                    highlighted = uiState.cinemaPicture.preset != CinemaPicturePreset.STANDARD ||
                                        uiState.cinemaPicture.deinterlaceEnabled ||
                                        uiState.cinemaPicture.matchRefreshRateEnabled,
                                    onClick = {
                                        activeSheet = PlayerActiveSheet.PICTURE
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.Lock,
                                    label = "Lock",
                                    highlighted = false,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.toggleLocked()
                                    },
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.PictureInPictureAlt,
                                    label = "PiP",
                                    highlighted = false,
                                    onClick = {
                                        onRequestPip(
                                            uiState.videoWidth.takeIf { it > 0 } ?: 16,
                                            uiState.videoHeight.takeIf { it > 0 } ?: 9,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom sheets
    PlayerBottomSheetHost(
        activeSheet = activeSheet,
        uiState = uiState,
        onDismiss = { activeSheet = PlayerActiveSheet.NONE },
        onSelectAudioTrack = viewModel::selectAudioTrack,
        onSelectEmbeddedSubtitle = viewModel::selectEmbeddedSubtitleTrack,
        onDisableSubtitles = viewModel::disableAllSubtitles,
        onPickExternalSubtitle = {
            subtitlePickerLauncher.launch(arrayOf("*/*"))
        },
        onSubtitleDelayChange = viewModel::setSubtitleDelayMs,
        onSubtitleSizeChange = viewModel::setSubtitleSizeScale,
        onSpeedChange = viewModel::setSpeed,
        onAspectModeChange = viewModel::setAspectRatioMode,
        onCustomAspectChange = viewModel::setCustomAspectRatio,
        onJumpChapter = viewModel::seekTo,
        onCycleLoopMode = viewModel::cycleLoopMode,
        onSetAbA = viewModel::setAbPointA,
        onSetAbB = viewModel::setAbPointB,
        onClearAb = viewModel::clearAbRepeat,
        onStepFrame = viewModel::stepFrame,
        onSelectSleepTimer = viewModel::setSleepTimer,
        onToggleBackgroundAudio = {
            if (!uiState.machine.backgroundAudioEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@PlayerBottomSheetHost
                }
            }
            viewModel.toggleBackgroundAudio()
        },
        onSelectEnhanceMode = viewModel::setEnhanceMode,
        onUpdateCustomEnhance = viewModel::updateCustomEnhance,
        onToggleCompare = viewModel::toggleCompare,
        onToggleBatterySaver = viewModel::toggleBatterySaverEnhance,
        onSetGlobalDefaultEnhance = viewModel::setGlobalDefaultEnhanceMode,
        onToggleExternalDisplayTarget = viewModel::toggleUseExternalDisplayTarget,
        onToggleStatsForNerds = viewModel::toggleStatsForNerds,
        onResetPerformanceGuard = viewModel::resetPerformanceGuard,
        onShowHonestLimits = {
            activeSheet = PlayerActiveSheet.NONE
            showHonestLimits = true
        },
        onSelectPicturePreset = viewModel::selectCinemaPicturePreset,
        onUpdateCinemaPicture = viewModel::updateCinemaPicture,
        onSelectHdrMode = viewModel::setHdrToneMapMode,
        onToggleMatchRefreshRate = viewModel::toggleMatchRefreshRate,
        onResetCinemaPicture = viewModel::resetCinemaPicture,
        onSelectAudioEqPreset = viewModel::selectAudioEqPreset,
        onSetEqBandGain = viewModel::setCustomEqBandGain,
        onSetVolumeBoost = viewModel::setVolumeBoostPercent,
        onToggleClearVoice = viewModel::toggleClearVoice,
        onToggleNightModeAudio = viewModel::toggleNightModeAudio,
        onToggleMonoDownmix = viewModel::toggleMonoDownmix,
        onSetAudioDelayMs = viewModel::setAudioDelayMs,
        onResetCinemaAudio = viewModel::resetCinemaAudio,
        onAddBookmark = viewModel::addBookmarkAtCurrentPosition,
        onDeleteBookmark = viewModel::deleteBookmark,
        onJumpQueueIndex = viewModel::jumpToQueueIndex,
        onToggleAutoPlayNext = viewModel::toggleAutoPlayNext,
        onCaptureScreenshot = {
            val item = uiState.machine.currentItem ?: return@PlayerBottomSheetHost
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            coroutineScope.launch {
                val res = FrameScreenshotCapturer.captureFrame(
                    context = context,
                    playerView = playerViewRef,
                    mediaUriString = item.uriString,
                    positionMs = uiState.machine.positionMs,
                    title = item.title,
                )
                viewModel.onScreenshotCaptured(res)
            }
        },
        onToggleFavorite = viewModel::toggleCurrentFavorite,
        onToggleWatchLater = viewModel::toggleCurrentWatchLater,
        onStartEnhancedExport = viewModel::startEnhancedVideoExport,
        onCancelEnhancedExport = viewModel::cancelEnhancedVideoExport,
        onShareExportedVideo = { uriString ->
            runCatching {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.action_share)))
            }
        },
        onOpenSheet = { target ->
            if (target == PlayerActiveSheet.AUDIO) {
                viewModel.refreshAudioHardwareCapabilities()
            }
            activeSheet = target
        },
    )

    if (showHonestLimits) {
        WhatEnhanceCantDoSheet(onDismiss = { showHonestLimits = false })
    }
}

@Composable
private fun PlayerActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) ElectricViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
        border = if (highlighted) BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f)) else null,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) AccentCyan else Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) AccentCyan else Color.White.copy(alpha = 0.9f),
                maxLines = 1,
            )
        }
    }
}
