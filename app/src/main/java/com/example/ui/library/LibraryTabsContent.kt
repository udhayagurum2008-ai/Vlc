package com.example.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.ThumbnailCacheManager
import com.example.domain.model.LibraryViewMode
import com.example.domain.model.MediaItem
import com.example.domain.model.PlaylistSummary
import com.example.domain.model.SavedStream
import com.example.domain.model.SeriesGroup
import com.example.domain.model.VideoFilter
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoSmall
import com.example.ui.util.FormatUtils

@Composable
fun VideosTabContent(
    uiState: LibraryUiState,
    gridColumns: Int,
    thumbnailCacheManager: ThumbnailCacheManager,
    onSelectFilter: (VideoFilter) -> Unit,
    onOpenFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onVideoClick: (MediaItem) -> Unit,
    onVideoLongClick: (MediaItem) -> Unit,
    onInfoClick: (MediaItem) -> Unit,
    onAddFolderClick: () -> Unit,
    onOpenFileClick: () -> Unit,
) {
    if (uiState.selectedFolderPath != null) {
        BackHandler { onCloseFolder() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter chips strip: All, Folders, Recent, Favourites, Continue
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val filters = listOf(
                VideoFilter.ALL to R.string.filter_all,
                VideoFilter.CONTINUE_WATCHING to R.string.filter_continue,
                VideoFilter.WATCH_LATER to R.string.filter_watch_later,
                VideoFilter.FOLDERS to R.string.filter_folders,
                VideoFilter.RECENT to R.string.filter_recent,
                VideoFilter.FAVORITES to R.string.filter_favorites,
            )
            items(filters) { (filter, labelRes) ->
                val selected = uiState.selectedVideoFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        // Folder drill-down header when inside a specific folder
        if (uiState.selectedVideoFilter == VideoFilter.FOLDERS && uiState.selectedFolderPath != null) {
            val folderName = uiState.selectedFolderPath.substringAfterLast('/')
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCloseFolder) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Text(
                    text = folderName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when {
            uiState.isLoadingLibrary && uiState.videos.isEmpty() -> {
                LibraryShimmerLoading()
            }

            uiState.selectedVideoFilter == VideoFilter.FOLDERS && uiState.selectedFolderPath == null -> {
                if (uiState.folders.isEmpty()) {
                    IllustratedEmptyState(
                        illustrationRes = R.drawable.img_empty_library_1796973738235,
                        title = stringResource(R.string.empty_videos_title),
                        body = stringResource(R.string.empty_videos_body),
                        primaryActionLabel = stringResource(R.string.action_add_folder),
                        onPrimaryAction = onAddFolderClick,
                        secondaryActionLabel = stringResource(R.string.action_open_file),
                        onSecondaryAction = onOpenFileClick,
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(uiState.folders, key = { it.path }) { folder ->
                            FolderCard(
                                folder = folder,
                                thumbnailCacheManager = thumbnailCacheManager,
                                onClick = { onOpenFolder(folder.path) },
                            )
                        }
                    }
                }
            }

            uiState.filteredVideos.isEmpty() -> {
                val isSearchEmpty = uiState.searchQuery.isNotBlank()
                IllustratedEmptyState(
                    illustrationRes = R.drawable.img_empty_library_1796973738235,
                    title = stringResource(
                        if (isSearchEmpty) R.string.empty_search_title else R.string.empty_videos_title,
                    ),
                    body = stringResource(
                        if (isSearchEmpty) R.string.empty_search_body else R.string.empty_videos_body,
                    ),
                    primaryActionLabel = if (isSearchEmpty) null else stringResource(R.string.action_add_folder),
                    onPrimaryAction = if (isSearchEmpty) null else onAddFolderClick,
                    secondaryActionLabel = if (isSearchEmpty) null else stringResource(R.string.action_open_file),
                    onSecondaryAction = if (isSearchEmpty) null else onOpenFileClick,
                )
            }

            uiState.preferences.libraryViewMode == LibraryViewMode.GRID -> {
                val showContinueRail = uiState.selectedVideoFilter == VideoFilter.ALL &&
                    uiState.searchQuery.isBlank() &&
                    uiState.continueWatchingVideos.isNotEmpty()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showContinueRail) {
                        item(
                            key = "continue_watching_header",
                            span = { GridItemSpan(gridColumns) },
                        ) {
                            ContinueWatchingRail(
                                items = uiState.continueWatchingVideos,
                                thumbnailCacheManager = thumbnailCacheManager,
                                onResumeClick = onVideoClick,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                    items(uiState.filteredVideos, key = { it.uriString }) { item ->
                        VideoGridCard(
                            item = item,
                            isSelected = item.uriString in uiState.selectedItemUris,
                            thumbnailCacheManager = thumbnailCacheManager,
                            onClick = { onVideoClick(item) },
                            onLongClick = { onVideoLongClick(item) },
                            onInfoClick = { onInfoClick(item) },
                        )
                    }
                }
            }

            else -> {
                val showContinueRail = uiState.selectedVideoFilter == VideoFilter.ALL &&
                    uiState.searchQuery.isBlank() &&
                    uiState.continueWatchingVideos.isNotEmpty()
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showContinueRail) {
                        item(key = "continue_watching_header_list") {
                            ContinueWatchingRail(
                                items = uiState.continueWatchingVideos,
                                thumbnailCacheManager = thumbnailCacheManager,
                                onResumeClick = onVideoClick,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                    items(uiState.filteredVideos, key = { it.uriString }) { item ->
                        VideoListRow(
                            item = item,
                            isSelected = item.uriString in uiState.selectedItemUris,
                            thumbnailCacheManager = thumbnailCacheManager,
                            onClick = { onVideoClick(item) },
                            onLongClick = { onVideoLongClick(item) },
                            onInfoClick = { onInfoClick(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SeriesTabContent(
    uiState: LibraryUiState,
    gridColumns: Int,
    thumbnailCacheManager: ThumbnailCacheManager,
    onOpenSeries: (String) -> Unit,
    onCloseSeries: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onInfoClick: (MediaItem) -> Unit,
    onAddFolderClick: () -> Unit,
) {
    val activeSeries = uiState.selectedSeriesId?.let { id ->
        uiState.seriesGroups.firstOrNull { it.id == id }
    }

    if (activeSeries != null) {
        BackHandler { onCloseSeries() }
        SeriesDetailView(
            series = activeSeries,
            thumbnailCacheManager = thumbnailCacheManager,
            onBack = onCloseSeries,
            onPlayEpisode = onPlayMedia,
            onInfoClick = onInfoClick,
        )
        return
    }

    if (uiState.seriesGroups.isEmpty()) {
        IllustratedEmptyState(
            illustrationRes = R.drawable.img_empty_series_1796973735391,
            title = stringResource(R.string.empty_series_title),
            body = stringResource(R.string.empty_series_body),
            primaryActionLabel = stringResource(R.string.action_add_folder),
            onPrimaryAction = onAddFolderClick,
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (gridColumns >= 3) 2 else 1),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(uiState.seriesGroups, key = { it.id }) { series ->
                SeriesCard(
                    series = series,
                    thumbnailCacheManager = thumbnailCacheManager,
                    onClick = { onOpenSeries(series.id) },
                    onContinueClick = {
                        series.continueEpisode?.mediaItem?.let(onPlayMedia)
                    },
                )
            }
        }
    }
}

@Composable
private fun SeriesDetailView(
    series: SeriesGroup,
    thumbnailCacheManager: ThumbnailCacheManager,
    onBack: () -> Unit,
    onPlayEpisode: (MediaItem) -> Unit,
    onInfoClick: (MediaItem) -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val seasons = series.seasonNumbers
    var selectedSeason by remember(series.id) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }
    val episodes = series.seasons[selectedSeason].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${stringResource(R.string.series_seasons_count, seasons.size)} • " +
                            stringResource(R.string.series_episodes_count, series.totalEpisodes),
                        style = TechMonoSmall,
                        color = extended.mutedText,
                    )
                }
            }
        }

        if (seasons.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons) { seasonNum ->
                        FilterChip(
                            selected = seasonNum == selectedSeason,
                            onClick = { selectedSeason = seasonNum },
                            label = { Text(stringResource(R.string.series_season_label, seasonNum)) },
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                }
            }
        }

        items(episodes, key = { it.mediaItem.uriString }) { ep ->
            val displayItem = ep.mediaItem.copy(
                title = buildString {
                    append(stringResource(R.string.series_episode_code, ep.seasonNumber, ep.episodeNumber))
                    if (ep.episodeTitle.isNotBlank()) {
                        append(" • ")
                        append(ep.episodeTitle)
                    }
                },
            )
            VideoListRow(
                item = displayItem,
                isSelected = false,
                thumbnailCacheManager = thumbnailCacheManager,
                onClick = { onPlayEpisode(ep.mediaItem) },
                onLongClick = {},
                onInfoClick = { onInfoClick(ep.mediaItem) },
            )
        }
    }
}

@Composable
fun AudioTabContent(
    uiState: LibraryUiState,
    onPlayAudio: (MediaItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onInfoClick: (MediaItem) -> Unit,
    onOpenFileClick: () -> Unit,
) {
    if (uiState.filteredAudio.isEmpty()) {
        IllustratedEmptyState(
            illustrationRes = R.drawable.img_empty_library_1796973738235,
            title = stringResource(R.string.empty_audio_title),
            body = stringResource(R.string.empty_audio_body),
            primaryActionLabel = stringResource(R.string.action_open_file),
            onPrimaryAction = onOpenFileClick,
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(uiState.filteredAudio, key = { it.uriString }) { track ->
                AudioTrackRow(
                    item = track,
                    onClick = { onPlayAudio(track) },
                    onFavoriteClick = { onToggleFavorite(track.uriString) },
                    onInfoClick = { onInfoClick(track) },
                )
            }
        }
    }
}

@Composable
fun StreamsTabContent(
    streams: List<SavedStream>,
    onSaveStream: (url: String, title: String) -> Unit,
    onDeleteStream: (Long) -> Unit,
    onStreamSelected: (SavedStream) -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val clipboard = LocalClipboardManager.current
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = extended.accentCyan,
                        )
                        Text(
                            text = "Open Stream URL",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text(stringResource(R.string.stream_url_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stream_url_input"),
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    clipboard.getText()?.text?.let { urlInput = it.trim() }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = stringResource(R.string.stream_paste_clipboard),
                                )
                            }
                        },
                    )

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = { Text(stringResource(R.string.stream_title_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val trimmed = urlInput.trim()
                                if (com.example.domain.player.PlaybackStateMachine.isSupportedStreamUrl(trimmed)) {
                                    onSaveStream(trimmed, titleInput)
                                    onStreamSelected(
                                        SavedStream(
                                            id = 0L,
                                            url = trimmed,
                                            title = titleInput.trim().ifBlank { trimmed.substringAfterLast('/') },
                                            lastPlayedAtMs = System.currentTimeMillis(),
                                        ),
                                    )
                                    urlInput = ""
                                    titleInput = ""
                                }
                            },
                            enabled = com.example.domain.player.PlaybackStateMachine.isSupportedStreamUrl(urlInput),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stream_play_now_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.stream_play_now))
                        }

                        OutlinedButton(
                            onClick = {
                                if (urlInput.isNotBlank()) {
                                    onSaveStream(urlInput, titleInput)
                                    urlInput = ""
                                    titleInput = ""
                                }
                            },
                            enabled = urlInput.isNotBlank(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stream_save_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.stream_save))
                        }
                    }

                    Text(
                        text = stringResource(R.string.stream_drm_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                    )
                }
            }
        }

        if (streams.isEmpty()) {
            item {
                IllustratedEmptyState(
                    illustrationRes = R.drawable.img_empty_library_1796973738235,
                    title = stringResource(R.string.empty_streams_title),
                    body = stringResource(R.string.empty_streams_body),
                )
            }
        } else {
            items(streams, key = { it.id }) { stream ->
                Surface(
                    onClick = { onStreamSelected(stream) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = extended.accentCyan,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stream.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stream.url,
                                style = TechMonoSmall,
                                color = extended.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onDeleteStream(stream.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = extended.mutedText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistsTabContent(
    uiState: LibraryUiState,
    thumbnailCacheManager: ThumbnailCacheManager,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onClosePlaylist: () -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onInfoClick: (MediaItem) -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedPlaylist = uiState.selectedPlaylistId?.let { id ->
        uiState.playlists.firstOrNull { it.id == id }
    }

    if (selectedPlaylist != null) {
        BackHandler { onClosePlaylist() }
        val itemUris = uiState.playlistItemsMap[selectedPlaylist.id].orEmpty()
        val mediaByUri = remember(uiState.videos, uiState.audioTracks) {
            (uiState.videos + uiState.audioTracks).associateBy { it.uriString }
        }
        val playlistItems = itemUris.mapNotNull { mediaByUri[it] }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClosePlaylist) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                    Text(
                        text = selectedPlaylist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onDeletePlaylist(selectedPlaylist.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            if (playlistItems.isEmpty()) {
                item {
                    Text(
                        text = "Long-press any video in the Videos tab to add it to this playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.mutedText,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                items(playlistItems, key = { it.uriString }) { item ->
                    VideoListRow(
                        item = item,
                        isSelected = false,
                        thumbnailCacheManager = thumbnailCacheManager,
                        onClick = { onPlayMedia(item) },
                        onLongClick = { onRemoveFromPlaylist(selectedPlaylist.id, item.uriString) },
                        onInfoClick = { onInfoClick(item) },
                    )
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("create_playlist_button"),
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.playlist_create))
            }
        }

        if (uiState.playlists.isEmpty()) {
            IllustratedEmptyState(
                illustrationRes = R.drawable.img_empty_series_1796973735391,
                title = stringResource(R.string.empty_playlists_title),
                body = stringResource(R.string.empty_playlists_body),
                primaryActionLabel = stringResource(R.string.playlist_create),
                onPrimaryAction = { showCreateDialog = true },
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(uiState.playlists, key = { it.id }) { pl ->
                    Surface(
                        onClick = { onOpenPlaylist(pl.id) },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${pl.itemCount} items",
                                    style = TechMonoSmall,
                                    color = extended.mutedText,
                                )
                            }
                            IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = extended.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(R.string.playlist_create)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.testTag("playlist_name_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePlaylist(name)
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank(),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
