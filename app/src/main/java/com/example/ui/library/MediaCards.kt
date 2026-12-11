package com.example.ui.library

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.ThumbnailCacheManager
import com.example.domain.model.MediaFolder
import com.example.domain.model.MediaItem
import com.example.domain.model.ResolutionBadge
import com.example.domain.model.SeriesGroup
import com.example.ui.components.ShimmerBox
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoGridCard(
    item: MediaItem,
    isSelected: Boolean,
    thumbnailCacheManager: ThumbnailCacheManager,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("video_card_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f),
            ) {
                VideoThumbnailImage(
                    uriString = item.uriString,
                    dateModifiedSec = item.dateModifiedSec,
                    contentDescription = item.title,
                    thumbnailCacheManager = thumbnailCacheManager,
                    modifier = Modifier.matchParentSize(),
                )

                // Subtle bottom scrim for duration & badges legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            ),
                        ),
                )

                // Top-left resolution & HDR / Enhanced badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (item.resolutionBadge != ResolutionBadge.UNKNOWN) {
                        MediaMetaPill(
                            text = item.resolutionBadge.label,
                            accent = item.resolutionBadge.sortRank >= ResolutionBadge.QHD_2K.sortRank,
                        )
                    }
                    if (item.isHdr) {
                        MediaMetaPill(text = stringResource(R.string.file_info_badge_hdr), amber = true)
                    }
                    if (item.isEnhancedPreferred) {
                        MediaMetaPill(text = stringResource(R.string.file_info_badge_enhanced), accent = true)
                    }
                }

                // Top-right selection or favorite indicator
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                    )
                } else if (item.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(18.dp),
                    )
                }

                // Bottom-right duration pill
                if (item.durationMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(item.durationMs),
                            style = TechMonoSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }

                // Watched progress bar along bottom edge of thumbnail
                if (item.watchedFraction > 0.01f) {
                    LinearProgressIndicator(
                        progress = { item.watchedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                        color = extended.accentCyan,
                        trackColor = Color.White.copy(alpha = 0.22f),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${item.folderName} • ${FormatUtils.formatFileSize(item.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier.testTag("video_info_button_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.action_info),
                        tint = extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoListRow(
    item: MediaItem,
    isSelected: Boolean,
    thumbnailCacheManager: ThumbnailCacheManager,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("video_row_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                VideoThumbnailImage(
                    uriString = item.uriString,
                    dateModifiedSec = item.dateModifiedSec,
                    contentDescription = item.title,
                    thumbnailCacheManager = thumbnailCacheManager,
                    modifier = Modifier.matchParentSize(),
                )
                if (item.durationMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.8f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp),
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(item.durationMs),
                            style = TechMonoSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
                if (item.watchedFraction > 0.01f) {
                    LinearProgressIndicator(
                        progress = { item.watchedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                        color = extended.accentCyan,
                        trackColor = Color.White.copy(alpha = 0.22f),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.resolutionBadge != ResolutionBadge.UNKNOWN) {
                        MediaMetaPill(
                            text = item.resolutionBadge.label,
                            accent = item.resolutionBadge.sortRank >= ResolutionBadge.QHD_2K.sortRank,
                        )
                    }
                    if (item.isHdr) {
                        MediaMetaPill(text = stringResource(R.string.file_info_badge_hdr), amber = true)
                    }
                    Text(
                        text = FormatUtils.formatFileSize(item.sizeBytes),
                        style = TechMonoSmall,
                        color = extended.mutedText,
                    )
                }
                Text(
                    text = item.folderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onInfoClick) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.action_info),
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else extended.mutedText,
                )
            }
        }
    }
}

@Composable
fun FolderCard(
    folder: MediaFolder,
    thumbnailCacheManager: ThumbnailCacheManager,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("folder_card_${folder.name}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(extended.raisedSurface),
                contentAlignment = Alignment.Center,
            ) {
                if (folder.previewUriString != null) {
                    VideoThumbnailImage(
                        uriString = folder.previewUriString,
                        dateModifiedSec = 0L,
                        contentDescription = folder.name,
                        thumbnailCacheManager = thumbnailCacheManager,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = extended.accentCyan,
                    modifier = Modifier.size(28.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${folder.itemCount} videos • ${FormatUtils.formatFileSize(folder.totalSizeBytes)}",
                    style = TechMonoSmall,
                    color = extended.mutedText,
                )
                if (folder.path != folder.name) {
                    Text(
                        text = folder.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SeriesCard(
    series: SeriesGroup,
    thumbnailCacheManager: ThumbnailCacheManager,
    onClick: () -> Unit,
    onContinueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("series_card_${series.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                VideoThumbnailImage(
                    uriString = series.posterUriString,
                    dateModifiedSec = 0L,
                    contentDescription = series.title,
                    thumbnailCacheManager = thumbnailCacheManager,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                            ),
                        ),
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.76f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = "${series.seasonNumbers.size}S • ${series.totalEpisodes} EP",
                        style = TechMonoSmall,
                        color = extended.accentCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                ) {
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    series.continueEpisode?.let { nextEp ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${stringResource(R.string.series_continue_watching)}: " +
                                stringResource(R.string.series_episode_code, nextEp.seasonNumber, nextEp.episodeNumber) +
                                if (nextEp.episodeTitle.isNotBlank()) " • ${nextEp.episodeTitle}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onContinueClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.action_play),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            if (series.totalEpisodes > 0) {
                LinearProgressIndicator(
                    progress = { series.watchedEpisodes.toFloat() / series.totalEpisodes.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = extended.raisedSurface,
                )
            }
        }
    }
}

@Composable
fun AudioTrackRow(
    item: MediaItem,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = extended.accentCyan,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val ext = item.fileName.substringAfterLast('.', "AUDIO").uppercase()
                val sub = listOf(item.artist, item.album, ext, FormatUtils.formatDuration(item.durationMs))
                    .filter { it.isNotBlank() && it != "0:00" }
                    .joinToString(" • ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onFavoriteClick) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = if (item.isFavorite) MaterialTheme.colorScheme.error else extended.mutedText.copy(alpha = 0.5f),
                )
            }
            IconButton(onClick = onInfoClick) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.action_info),
                    tint = extended.mutedText,
                )
            }
        }
    }
}

@Composable
fun MediaMetaPill(
    text: String,
    accent: Boolean = false,
    amber: Boolean = false,
) {
    val extended = ClearPlayThemeTokens.extended
    val bg = when {
        amber -> Color.Black.copy(alpha = 0.78f)
        accent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
        else -> Color.Black.copy(alpha = 0.72f)
    }
    val fg = when {
        amber -> extended.highlightAmber
        else -> Color.White
    }
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (text == stringResource(R.string.file_info_badge_enhanced)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = extended.accentCyan,
                    modifier = Modifier.size(10.dp),
                )
            }
            Text(
                text = text,
                style = TechMonoSmall,
                color = fg,
            )
        }
    }
}

@Composable
fun LibraryShimmerLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(160.dp)
                        .clip(RoundedCornerShape(20.dp)),
                )
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(160.dp)
                        .clip(RoundedCornerShape(20.dp)),
                )
            }
        }
    }
}

@Composable
fun IllustratedEmptyState(
    @DrawableRes illustrationRes: Int,
    title: String,
    body: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(
            painter = painterResource(id = illustrationRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(22.dp)),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = extended.mutedText,
            textAlign = TextAlign.Center,
        )
        if (primaryActionLabel != null && onPrimaryAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onPrimaryAction,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(48.dp)
                    .testTag("empty_state_primary_action"),
            ) {
                Text(text = primaryActionLabel)
            }
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            OutlinedButton(
                onClick = onSecondaryAction,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(48.dp)
                    .testTag("empty_state_secondary_action"),
            ) {
                Text(text = secondaryActionLabel)
            }
        }
    }
}
