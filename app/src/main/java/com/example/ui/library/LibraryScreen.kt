package com.example.ui.library

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.LibraryTab
import com.example.domain.model.LibraryViewMode
import com.example.domain.model.MediaItem
import com.example.ui.components.ClearPlayLogoMark
import com.example.ui.theme.ClearPlayThemeTokens
import kotlinx.coroutines.launch

private data class NavTabSpec(
    val tab: LibraryTab,
    val labelRes: Int,
    val icon: ImageVector,
)

private val HomeNavTabs = listOf(
    NavTabSpec(LibraryTab.VIDEOS, R.string.tab_videos, Icons.Rounded.Movie),
    NavTabSpec(LibraryTab.SERIES, R.string.tab_series, Icons.Rounded.Tv),
    NavTabSpec(LibraryTab.AUDIO, R.string.tab_audio, Icons.Rounded.MusicNote),
    NavTabSpec(LibraryTab.STREAMS, R.string.tab_streams, Icons.Rounded.Public),
    NavTabSpec(LibraryTab.PLAYLISTS, R.string.tab_playlists, Icons.AutoMirrored.Rounded.PlaylistPlay),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    viewModel: LibraryViewModel,
    isShareHubActive: Boolean,
    onOpenShareHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayQueue: (queue: List<com.example.domain.player.PlaybackQueueItem>, startIndex: Int) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val extended = ClearPlayThemeTokens.extended
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showSortMenu by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var dismissedPermissionCard by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkPermissionsGranted(): Boolean {
        return requiredPermissions.any { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val anyGranted = grants.values.any { it }
        viewModel.updateMediaPermissionState(
            granted = anyGranted,
            permanentlyDenied = !anyGranted,
        )
    }

    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.addSafFolder(treeUri)
            scope.launch {
                snackbarHostState.showSnackbar("Folder added to ClearPlay library")
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { fileUri ->
        if (fileUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    fileUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.addSafFile(fileUri) { item ->
                onPlayQueue(listOf(item.toQueueItem()), 0)
            }
        }
    }

    // Re-check media permission whenever user returns from system Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.updateMediaPermissionState(
                    granted = checkPermissionsGranted(),
                    permanentlyDenied = uiState.permissionPermanentlyDenied,
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.updateMediaPermissionState(granted = checkPermissionsGranted())
    }

    if (uiState.isMultiSelectActive) {
        BackHandler { viewModel.clearSelection() }
    } else if (uiState.isSearchActive) {
        BackHandler { viewModel.setSearchActive(false) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp
        val gridColumns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ClearPlayLogoMark(modifier = Modifier.size(34.dp))
                    Spacer(modifier = Modifier.height(20.dp))
                    HomeNavTabs.forEach { spec ->
                        NavigationRailItem(
                            selected = uiState.selectedTab == spec.tab,
                            onClick = { viewModel.selectTab(spec.tab) },
                            icon = { Icon(spec.icon, contentDescription = stringResource(spec.labelRes)) },
                            label = { Text(stringResource(spec.labelRes)) },
                            modifier = Modifier.testTag("nav_tab_${spec.tab.name.lowercase()}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (uiState.isMultiSelectActive) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            navigationIcon = {
                                IconButton(onClick = { viewModel.clearSelection() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                    )
                                }
                            },
                            title = {
                                Text(
                                    text = "${uiState.selectedItemUris.size} selected",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            },
                            actions = {
                                IconButton(onClick = { viewModel.toggleFavoriteForSelection() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = stringResource(R.string.action_favorite),
                                    )
                                }
                                IconButton(onClick = { showAddToPlaylistDialog = true }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = stringResource(R.string.action_add_to_playlist),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val firstUri = uiState.selectedItemUris.firstOrNull()
                                        if (firstUri != null) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "video/*"
                                                putExtra(Intent.EXTRA_STREAM, Uri.parse(firstUri))
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, context.getString(R.string.action_share)),
                                            )
                                        }
                                        viewModel.clearSelection()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.action_share),
                                    )
                                }
                            },
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                            title = {
                                if (uiState.isSearchActive) {
                                    OutlinedTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = { viewModel.updateSearchQuery(it) },
                                        placeholder = {
                                            Text(
                                                text = stringResource(R.string.search_placeholder),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("library_search_input"),
                                        shape = RoundedCornerShape(14.dp),
                                        trailingIcon = {
                                            IconButton(onClick = { viewModel.setSearchActive(false) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.search_clear),
                                                )
                                            }
                                        },
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (!useNavigationRail) {
                                            ClearPlayLogoMark(modifier = Modifier.size(28.dp))
                                        }
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                    }
                                }
                            },
                            actions = {
                                if (!uiState.isSearchActive) {
                                    IconButton(
                                        onClick = { viewModel.setSearchActive(true) },
                                        modifier = Modifier.testTag("library_search_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = stringResource(R.string.search_placeholder),
                                        )
                                    }
                                    if (uiState.selectedTab == LibraryTab.VIDEOS) {
                                        IconButton(
                                            onClick = { viewModel.toggleViewMode() },
                                            modifier = Modifier.testTag("library_view_toggle_button"),
                                        ) {
                                            val isGrid = uiState.preferences.libraryViewMode == LibraryViewMode.GRID
                                            Icon(
                                                imageVector = if (isGrid) {
                                                    Icons.AutoMirrored.Rounded.ViewList
                                                } else {
                                                    Icons.Rounded.GridView
                                                },
                                                contentDescription = stringResource(
                                                    if (isGrid) R.string.action_list_view else R.string.action_grid_view,
                                                ),
                                            )
                                        }
                                        Box {
                                            IconButton(
                                                onClick = { showSortMenu = true },
                                                modifier = Modifier.testTag("library_sort_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                                    contentDescription = stringResource(R.string.action_sort),
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showSortMenu,
                                                onDismissRequest = { showSortMenu = false },
                                            ) {
                                                val options = listOf(
                                                    LibrarySortOrder.DATE_ADDED to R.string.sort_date,
                                                    LibrarySortOrder.NAME to R.string.sort_name,
                                                    LibrarySortOrder.DURATION to R.string.sort_duration,
                                                    LibrarySortOrder.SIZE to R.string.sort_size,
                                                    LibrarySortOrder.RESOLUTION to R.string.sort_resolution,
                                                )
                                                options.forEach { (order, resId) ->
                                                    val active = uiState.preferences.librarySortOrder == order
                                                    val dir = if (active) {
                                                        if (uiState.preferences.librarySortAscending) " ↑" else " ↓"
                                                    } else {
                                                        ""
                                                    }
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(resId) + dir) },
                                                        onClick = {
                                                            viewModel.setSortOrder(order)
                                                            showSortMenu = false
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.refreshLibrary() },
                                        modifier = Modifier.testTag("library_refresh_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.action_refresh),
                                        )
                                    }
                                    IconButton(
                                        onClick = onOpenShareHub,
                                        modifier = Modifier.testTag("library_share_hub_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cast,
                                            contentDescription = stringResource(R.string.share_hub_action),
                                            tint = if (isShareHubActive) {
                                                extended.accentCyan
                                            } else {
                                                MaterialTheme.colorScheme.onBackground
                                            },
                                        )
                                    }
                                    IconButton(
                                        onClick = onOpenSettings,
                                        modifier = Modifier.testTag("library_settings_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = stringResource(R.string.action_settings),
                                        )
                                    }
                                }
                            },
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            HomeNavTabs.forEach { spec ->
                                NavigationBarItem(
                                    selected = uiState.selectedTab == spec.tab,
                                    onClick = { viewModel.selectTab(spec.tab) },
                                    icon = { Icon(spec.icon, contentDescription = stringResource(spec.labelRes)) },
                                    label = { Text(stringResource(spec.labelRes)) },
                                    modifier = Modifier.testTag("nav_tab_${spec.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (uiState.selectedTab == LibraryTab.VIDEOS || uiState.selectedTab == LibraryTab.AUDIO) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                openFileLauncher.launch(arrayOf("video/*", "audio/*"))
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("open_file_fab"),
                            icon = { Icon(Icons.Rounded.VideoFile, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_open_file)) },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    // Permission "Why" card shown only when media permission isn't granted yet
                    val needsPermissionCard = !uiState.hasMediaPermission &&
                        !dismissedPermissionCard &&
                        (uiState.selectedTab == LibraryTab.VIDEOS ||
                            uiState.selectedTab == LibraryTab.SERIES ||
                            uiState.selectedTab == LibraryTab.AUDIO)

                    if (needsPermissionCard) {
                        PermissionWhyCard(
                            permanentlyDenied = uiState.permissionPermanentlyDenied,
                            onAllowClick = { permissionLauncher.launch(requiredPermissions) },
                            onOpenSettingsClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                                context.startActivity(intent)
                            },
                            onPickFolderClick = { openFolderLauncher.launch(null) },
                            onDismiss = { dismissedPermissionCard = true },
                        )
                    }

                    when (uiState.selectedTab) {
                        LibraryTab.VIDEOS -> VideosTabContent(
                            uiState = uiState,
                            gridColumns = gridColumns,
                            thumbnailCacheManager = viewModel.thumbnailCacheManager,
                            onSelectFilter = viewModel::selectVideoFilter,
                            onOpenFolder = viewModel::openFolder,
                            onCloseFolder = viewModel::closeFolder,
                            onVideoClick = { item ->
                                if (uiState.isMultiSelectActive) {
                                    viewModel.toggleSelection(item.uriString)
                                } else {
                                    val list = uiState.filteredVideos
                                    val idx = list.indexOfFirst { it.uriString == item.uriString }.coerceAtLeast(0)
                                    onPlayQueue(list.map { it.toQueueItem() }, idx)
                                }
                            },
                            onVideoLongClick = { item ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.toggleSelection(item.uriString)
                            },
                            onInfoClick = viewModel::inspectItem,
                            onAddFolderClick = { openFolderLauncher.launch(null) },
                            onOpenFileClick = { openFileLauncher.launch(arrayOf("video/*", "audio/*")) },
                        )

                        LibraryTab.SERIES -> SeriesTabContent(
                            uiState = uiState,
                            gridColumns = gridColumns,
                            thumbnailCacheManager = viewModel.thumbnailCacheManager,
                            onOpenSeries = viewModel::openSeries,
                            onCloseSeries = viewModel::closeSeries,
                            onPlayMedia = { item ->
                                val series = uiState.seriesGroups.firstOrNull { g ->
                                    g.seasons.values.flatten().any { it.mediaItem.uriString == item.uriString }
                                }
                                val episodes = series?.seasons?.values?.flatten()?.map { it.mediaItem }
                                    ?: listOf(item)
                                val idx = episodes.indexOfFirst { it.uriString == item.uriString }.coerceAtLeast(0)
                                onPlayQueue(episodes.map { it.toQueueItem() }, idx)
                            },
                            onInfoClick = viewModel::inspectItem,
                            onAddFolderClick = { openFolderLauncher.launch(null) },
                        )

                        LibraryTab.AUDIO -> AudioTabContent(
                            uiState = uiState,
                            onPlayAudio = { track ->
                                val list = uiState.filteredAudio
                                val idx = list.indexOfFirst { it.uriString == track.uriString }.coerceAtLeast(0)
                                onPlayQueue(list.map { it.toQueueItem() }, idx)
                            },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onInfoClick = viewModel::inspectItem,
                            onOpenFileClick = { openFileLauncher.launch(arrayOf("audio/*")) },
                        )

                        LibraryTab.STREAMS -> StreamsTabContent(
                            streams = uiState.savedStreams,
                            onSaveStream = { url, title ->
                                viewModel.saveStream(url, title)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Stream saved to recent list")
                                }
                            },
                            onDeleteStream = viewModel::deleteStream,
                            onStreamSelected = { stream ->
                                onPlayQueue(
                                    listOf(
                                        com.example.domain.player.PlaybackQueueItem(
                                            uriString = stream.url,
                                            title = stream.title.ifBlank { stream.url },
                                            isStream = true,
                                        ),
                                    ),
                                    0,
                                )
                            },
                        )

                        LibraryTab.PLAYLISTS -> PlaylistsTabContent(
                            uiState = uiState,
                            thumbnailCacheManager = viewModel.thumbnailCacheManager,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onDeletePlaylist = { id ->
                                viewModel.deletePlaylist(id)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.playlist_delete_confirm),
                                    )
                                }
                            },
                            onOpenPlaylist = viewModel::openPlaylist,
                            onClosePlaylist = viewModel::closePlaylist,
                            onRemoveFromPlaylist = viewModel::removeUriFromPlaylist,
                            onPlayMedia = { item ->
                                val plId = uiState.selectedPlaylistId
                                val uris = plId?.let { uiState.playlistItemsMap[it] }.orEmpty()
                                val lookup = (uiState.videos + uiState.audioTracks).associateBy { it.uriString }
                                val queue = uris.mapNotNull { lookup[it] }.ifEmpty { listOf(item) }
                                val idx = queue.indexOfFirst { it.uriString == item.uriString }.coerceAtLeast(0)
                                onPlayQueue(queue.map { it.toQueueItem() }, idx)
                            },
                            onInfoClick = viewModel::inspectItem,
                        )
                    }
                }
            }
        }
    }

    // Media Inspector bottom sheet
    uiState.inspectingItem?.let { item ->
        FileInfoBottomSheet(
            item = item,
            details = uiState.inspectedDetails,
            isLoading = uiState.isInspectingDetails,
            capabilityReport = uiState.capabilityReport,
            thumbnailCacheManager = viewModel.thumbnailCacheManager,
            onPlayClick = { onPlayQueue(listOf(item.toQueueItem()), 0) },
            onToggleWatchLater = { viewModel.toggleWatchLater(item.uriString) },
            onMarkWatched = { viewModel.markAsWatched(item) },
            onResetProgress = { viewModel.resetWatchProgress(item.uriString) },
            onDismiss = viewModel::dismissInspector,
        )
    }

    // Add selected items to playlist dialog
    if (showAddToPlaylistDialog) {
        var newPlaylistName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = false },
            title = { Text(stringResource(R.string.action_add_to_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.playlists.forEach { pl ->
                        Surface(
                            onClick = {
                                viewModel.addUrisToPlaylist(pl.id, uiState.selectedItemUris.toList())
                                showAddToPlaylistDialog = false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.playlist_item_added, pl.name),
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = extended.raisedSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${pl.name} (${pl.itemCount})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            viewModel.createPlaylist(newPlaylistName)
                            newPlaylistName = ""
                        }
                    },
                    enabled = newPlaylistName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.playlist_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddToPlaylistDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun PermissionWhyCard(
    permanentlyDenied: Boolean,
    onAllowClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onPickFolderClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("permission_why_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PermMedia,
                        contentDescription = null,
                        tint = extended.accentCyan,
                    )
                    Text(
                        text = stringResource(
                            if (permanentlyDenied) R.string.permission_denied_title else R.string.permission_why_title,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = extended.mutedText,
                    )
                }
            }

            Text(
                text = stringResource(
                    if (permanentlyDenied) R.string.permission_denied_body else R.string.permission_why_body,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = extended.mutedText,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = if (permanentlyDenied) onOpenSettingsClick else onAllowClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("permission_primary_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (permanentlyDenied) R.string.permission_open_settings else R.string.permission_allow_button,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = onPickFolderClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("permission_saf_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_folder))
                }
            }
        }
    }
}

fun MediaItem.toQueueItem(): com.example.domain.player.PlaybackQueueItem =
    com.example.domain.player.PlaybackQueueItem(
        uriString = uriString,
        title = title,
        mimeType = mimeType,
        durationMs = durationMs,
        width = width,
        height = height,
        isStream = false,
        isAudioOnly = mediaType == com.example.domain.model.MediaType.AUDIO,
        folderPath = folderPath,
        fileName = fileName,
    )
