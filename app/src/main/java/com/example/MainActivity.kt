package com.example

import android.app.LocaleManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.util.Rational
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.domain.player.PlaybackQueueItem
import com.example.domain.player.PlaybackStateMachine
import com.example.domain.share.SyncWatchRole
import com.example.player.service.ClearPlayPlaybackService
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.player.ClearPlayPlayerScreen
import com.example.ui.player.PlayerViewModel
import com.example.ui.settings.OpenSourceLicencesScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.share.ShareHubScreen
import com.example.ui.splash.OpeningAnimationScreen
import com.example.ui.theme.CinemaBlackBackground
import com.example.ui.theme.ClearPlayTheme
import kotlinx.coroutines.flow.MutableStateFlow

object ClearPlayRoutes {
    const val OPENING = "opening"
    const val ONBOARDING = "onboarding"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
    const val SHARE_HUB = "share_hub"
    const val LICENCES = "licences"
}

class MainActivity : ComponentActivity() {

    companion object {
        private var hasPlayedColdLaunch = false
        private const val ACTION_PIP_CONTROL = "com.example.clearplay.PIP_CONTROL"
        private const val EXTRA_PIP_COMMAND = "pip_command"
        private const val CMD_REWIND = 1
        private const val CMD_TOGGLE_PLAY = 2
        private const val CMD_FORWARD = 3
        private const val LOCALE_PREFS_NAME = "clearplay_locale"
        private const val KEY_LANGUAGE_TAG = "app_language_tag"
    }

    override fun attachBaseContext(newBase: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val savedTag = newBase.getSharedPreferences(LOCALE_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE_TAG, "")
                .orEmpty()
            if (savedTag.isNotBlank()) {
                val locale = Locale.forLanguageTag(savedTag)
                Locale.setDefault(locale)
                val config = Configuration(newBase.resources.configuration)
                config.setLocale(locale)
                super.attachBaseContext(newBase.createConfigurationContext(config))
                return
            }
        }
        super.attachBaseContext(newBase)
    }

    private fun applyAppLanguage(tag: String) {
        getSharedPreferences(LOCALE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_TAG, tag)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = if (tag.isBlank()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(tag)
            }
        } else {
            recreate()
        }
    }

    private val isInPipModeFlow = MutableStateFlow(false)
    private val pendingExternalItemFlow = MutableStateFlow<PlaybackQueueItem?>(null)
    private val reopenPlayerSignalFlow = MutableStateFlow(0)

    private var activeRoute: String = ClearPlayRoutes.OPENING
    private var playerViewModel: PlayerViewModel? = null

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIP_CONTROL) return
            val vm = playerViewModel ?: return
            when (intent.getIntExtra(EXTRA_PIP_COMMAND, 0)) {
                CMD_REWIND -> vm.seekBy(-10_000L)
                CMD_TOGGLE_PLAY -> {
                    vm.togglePlayPause()
                    if (isInPictureInPictureMode) {
                        runCatching { setPictureInPictureParams(buildPipParams(16, 9)) }
                    }
                }
                CMD_FORWARD -> vm.seekBy(10_000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val isColdStart = !hasPlayedColdLaunch
        hasPlayedColdLaunch = true

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val container = (application as ClearPlayApplication).container
        playerViewModel = ViewModelProvider(
            this,
            PlayerViewModel.factory(applicationContext, container),
        )[PlayerViewModel::class.java]

        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter(ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        handleIncomingIntent(intent)

        setContent {
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(container),
            )
            val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
            val isInPip by isInPipModeFlow.collectAsStateWithLifecycle()
            val pendingExternal by pendingExternalItemFlow.collectAsStateWithLifecycle()
            val reopenSignal by reopenPlayerSignalFlow.collectAsStateWithLifecycle()
            val pvm = playerViewModel!!

            ClearPlayTheme(
                themeMode = uiState.preferences.themeMode,
                reduceMotionOverride = uiState.preferences.reduceMotionOverride,
            ) {
                if (!uiState.preferencesLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CinemaBlackBackground),
                    )
                } else {
                    ClearPlayAppNavHost(
                        isColdStart = isColdStart,
                        libraryViewModel = libraryViewModel,
                        playerViewModel = pvm,
                        isInPipMode = isInPip,
                        pendingExternalItem = pendingExternal,
                        reopenPlayerSignal = reopenSignal,
                        onExternalItemConsumed = { pendingExternalItemFlow.value = null },
                        onRouteChanged = { activeRoute = it },
                        onRequestPip = { w, h -> enterPip(w, h) },
                        onApplyAppLanguage = { tag -> applyAppLanguage(tag) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val vm = playerViewModel ?: return
        val state = vm.uiState.value
        val isVideoPlaying = activeRoute == ClearPlayRoutes.PLAYER &&
            state.machine.isPlaying &&
            state.machine.currentItem?.isAudioOnly != true
        if (isVideoPlaying) {
            enterPip(
                videoWidth = state.videoWidth.takeIf { it > 0 } ?: 16,
                videoHeight = state.videoHeight.takeIf { it > 0 } ?: 9,
            )
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeFlow.value = isInPictureInPictureMode
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    private fun enterPip(videoWidth: Int, videoHeight: Int) {
        runCatching {
            enterPictureInPictureMode(buildPipParams(videoWidth, videoHeight))
        }
    }

    private fun buildPipParams(videoWidth: Int, videoHeight: Int): PictureInPictureParams {
        val ratio = clampPipAspectRatio(videoWidth, videoHeight)
        val isPlaying = playerViewModel?.uiState?.value?.machine?.isPlaying == true

        val actions = listOf(
            createPipAction(
                requestCode = CMD_REWIND,
                iconRes = android.R.drawable.ic_media_rew,
                title = "Rewind 10s",
            ),
            createPipAction(
                requestCode = CMD_TOGGLE_PLAY,
                iconRes = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                title = if (isPlaying) "Pause" else "Play",
            ),
            createPipAction(
                requestCode = CMD_FORWARD,
                iconRes = android.R.drawable.ic_media_ff,
                title = "Forward 10s",
            ),
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(actions)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun createPipAction(requestCode: Int, iconRes: Int, title: String): RemoteAction {
        val intent = Intent(ACTION_PIP_CONTROL)
            .setPackage(packageName)
            .putExtra(EXTRA_PIP_COMMAND, requestCode)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteAction(
            Icon.createWithResource(this, iconRes),
            title,
            title,
            pendingIntent,
        )
    }

    private fun clampPipAspectRatio(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val ratio = width.toFloat() / height.toFloat()
        return when {
            ratio < 0.45f -> Rational(9, 20)
            ratio > 2.35f -> Rational(235, 100)
            else -> Rational(width, height)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.getBooleanExtra(ClearPlayPlaybackService.EXTRA_REOPEN_PLAYER, false)) {
            reopenPlayerSignalFlow.value += 1
            return
        }

        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val mime = intent.type.orEmpty()
                val isStream = PlaybackStateMachine.isSupportedStreamUrl(uri.toString())
                val title = resolveIntentTitle(uri)
                pendingExternalItemFlow.value = PlaybackQueueItem(
                    uriString = uri.toString(),
                    title = title,
                    mimeType = mime,
                    isStream = isStream,
                    isAudioOnly = mime.startsWith("audio/", ignoreCase = true),
                    fileName = title,
                )
            }
            Intent.ACTION_SEND -> {
                val mime = intent.type.orEmpty()
                if (mime == "text/plain") {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                    val urlCandidate = sharedText.split(Regex("""\s+"""))
                        .firstOrNull { PlaybackStateMachine.isSupportedStreamUrl(it) }
                    if (urlCandidate != null) {
                        pendingExternalItemFlow.value = PlaybackQueueItem(
                            uriString = urlCandidate,
                            title = urlCandidate.substringAfterLast('/').ifBlank { urlCandidate },
                            isStream = true,
                        )
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM)
                    }
                    if (uri != null) {
                        val title = resolveIntentTitle(uri)
                        pendingExternalItemFlow.value = PlaybackQueueItem(
                            uriString = uri.toString(),
                            title = title,
                            mimeType = mime,
                            isAudioOnly = mime.startsWith("audio/", ignoreCase = true),
                            fileName = title,
                        )
                    }
                }
            }
        }
    }

    private fun resolveIntentTitle(uri: Uri): String {
        val docName = runCatching { DocumentFile.fromSingleUri(this, uri)?.name }.getOrNull()
        if (!docName.isNullOrBlank()) return docName.substringBeforeLast('.')
        return uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() } ?: "External Media"
    }
}

@Composable
private fun ClearPlayAppNavHost(
    isColdStart: Boolean,
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    isInPipMode: Boolean,
    pendingExternalItem: PlaybackQueueItem?,
    reopenPlayerSignal: Int,
    onExternalItemConsumed: () -> Unit,
    onRouteChanged: (String) -> Unit,
    onRequestPip: (videoWidth: Int, videoHeight: Int) -> Unit,
    onApplyAppLanguage: (String) -> Unit,
) {
    val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val wifiServerState by libraryViewModel.wifiServerState.collectAsStateWithLifecycle()
    val syncWatchState by libraryViewModel.syncWatchState.collectAsStateWithLifecycle()
    val castRouteStatus by libraryViewModel.castRouteStatus.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    var replayColdMode by remember { mutableStateOf(isColdStart) }

    val startDestination = remember(uiState.preferencesLoaded, pendingExternalItem) {
        when {
            pendingExternalItem != null -> ClearPlayRoutes.LIBRARY
            uiState.preferences.openingAnimationEnabled -> ClearPlayRoutes.OPENING
            !uiState.preferences.onboardingCompleted -> ClearPlayRoutes.ONBOARDING
            else -> ClearPlayRoutes.LIBRARY
        }
    }

    // Track current destination for auto-PiP
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { entry ->
            onRouteChanged(entry.destination.route.orEmpty())
        }
    }

    // Launch player immediately for Open-With / Share-Sheet intents
    LaunchedEffect(pendingExternalItem) {
        if (pendingExternalItem != null) {
            playerViewModel.startPlayback(listOf(pendingExternalItem), 0)
            onExternalItemConsumed()
            navController.navigate(ClearPlayRoutes.PLAYER) {
                launchSingleTop = true
            }
        }
    }

    // Reopen player when tapping the active media notification
    LaunchedEffect(reopenPlayerSignal) {
        if (reopenPlayerSignal > 0 && playerViewModel.uiState.value.machine.currentItem != null) {
            navController.navigate(ClearPlayRoutes.PLAYER) {
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(ClearPlayRoutes.OPENING) {
            OpeningAnimationScreen(
                isColdStart = replayColdMode,
                onFinished = {
                    val target = if (uiState.preferences.onboardingCompleted) {
                        ClearPlayRoutes.LIBRARY
                    } else {
                        ClearPlayRoutes.ONBOARDING
                    }
                    navController.navigate(target) {
                        popUpTo(ClearPlayRoutes.OPENING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(ClearPlayRoutes.ONBOARDING) {
            OnboardingScreen(
                capabilityReport = uiState.capabilityReport,
                isScanningCapabilities = uiState.isScanningCapabilities,
                onRunCapabilityCheck = libraryViewModel::runCapabilityCheck,
                onCompleteOnboarding = {
                    libraryViewModel.completeOnboarding()
                    navController.navigate(ClearPlayRoutes.LIBRARY) {
                        popUpTo(ClearPlayRoutes.ONBOARDING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(ClearPlayRoutes.LIBRARY) {
            LibraryScreen(
                uiState = uiState,
                viewModel = libraryViewModel,
                isShareHubActive = wifiServerState.isRunning || syncWatchState.role != SyncWatchRole.IDLE,
                onOpenShareHub = {
                    navController.navigate(ClearPlayRoutes.SHARE_HUB)
                },
                onOpenSettings = {
                    navController.navigate(ClearPlayRoutes.SETTINGS)
                },
                onPlayQueue = { queue, startIndex ->
                    playerViewModel.startPlayback(queue, startIndex)
                    navController.navigate(ClearPlayRoutes.PLAYER) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(ClearPlayRoutes.SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onThemeModeChange = libraryViewModel::setThemeMode,
                onOpeningAnimationToggle = libraryViewModel::setOpeningAnimationEnabled,
                onReplayOpening = {
                    replayColdMode = true
                    navController.navigate(ClearPlayRoutes.OPENING) {
                        popUpTo(ClearPlayRoutes.LIBRARY) { inclusive = false }
                    }
                },
                onReduceMotionToggle = libraryViewModel::setReduceMotionOverride,
                onDefaultEnhanceModeChange = libraryViewModel::setDefaultEnhanceMode,
                onBatterySaverEnhanceToggle = libraryViewModel::setBatterySaverEnhanceEnabled,
                onShowLiveEnhanceChipToggle = libraryViewModel::setShowLiveEnhanceChip,
                onAutoPlayNextToggle = libraryViewModel::setAutoPlayNextEnabled,
                onSkipIntroSecondsChange = libraryViewModel::setSkipIntroSeconds,
                onRescanCapabilities = libraryViewModel::runCapabilityCheck,
                onClearThumbnailCache = libraryViewModel::clearThumbnailCache,
                onReplayOnboarding = {
                    libraryViewModel.resetOnboarding()
                    navController.navigate(ClearPlayRoutes.ONBOARDING) {
                        popUpTo(ClearPlayRoutes.LIBRARY) { inclusive = true }
                    }
                },
                onLanguageChange = { tag ->
                    libraryViewModel.setAppLanguageTag(tag)
                    onApplyAppLanguage(tag)
                },
                onOpenShareHub = {
                    navController.navigate(ClearPlayRoutes.SHARE_HUB)
                },
                onOpenLicences = {
                    navController.navigate(ClearPlayRoutes.LICENCES)
                },
            )
        }

        composable(ClearPlayRoutes.SHARE_HUB) {
            ShareHubScreen(
                castStatus = castRouteStatus,
                wifiState = wifiServerState,
                syncState = syncWatchState,
                onBack = { navController.popBackStack() },
                onRefreshCastRoutes = libraryViewModel::refreshCastRoutes,
                onOpenSystemCast = libraryViewModel::openSystemCastSettings,
                onToggleWifiServer = libraryViewModel::toggleWifiServer,
                onHostSyncRoom = libraryViewModel::hostSyncWatch,
                onScanSyncRooms = libraryViewModel::scanSyncWatchRooms,
                onJoinSyncRoomInput = libraryViewModel::joinSyncWatchInput,
                onJoinDiscoveredRoom = libraryViewModel::joinSyncWatchRoom,
                onLeaveSyncRoom = libraryViewModel::leaveSyncWatch,
            )
        }

        composable(ClearPlayRoutes.LICENCES) {
            OpenSourceLicencesScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(ClearPlayRoutes.PLAYER) {
            ClearPlayPlayerScreen(
                viewModel = playerViewModel,
                isInPipMode = isInPipMode,
                onRequestPip = onRequestPip,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
