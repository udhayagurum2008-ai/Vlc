package com.example.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.ThumbnailCacheManager
import com.example.domain.model.MediaItem
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.TechMonoSmall
import com.example.ui.util.FormatUtils

@Composable
fun ContinueWatchingRail(
    items: List<MediaItem>,
    thumbnailCacheManager: ThumbnailCacheManager,
    onResumeClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val extended = ClearPlayThemeTokens.extended

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("continue_watching_rail"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.watch_flow_continue_watching),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "cw_${it.uriString}" }) { item ->
                ContinueWatchingCard(
                    item = item,
                    thumbnailCacheManager = thumbnailCacheManager,
                    onClick = { onResumeClick(item) },
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: MediaItem,
    thumbnailCacheManager: ThumbnailCacheManager,
    onClick: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val remainingMs = (item.durationMs - item.lastPositionMs).coerceAtLeast(0L)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .width(216.dp)
            .testTag("continue_watching_card"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                VideoThumbnailImage(
                    uriString = item.uriString,
                    dateModifiedSec = item.dateModifiedSec,
                    contentDescription = item.title,
                    thumbnailCacheManager = thumbnailCacheManager,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                            ),
                        ),
                )
                // Center play affordance
                Surface(
                    shape = CircleShape,
                    color = ElectricViolet.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Resume ${item.title}",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                // Remaining time chip
                if (remainingMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 8.dp, bottom = 8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.watch_flow_time_left,
                                FormatUtils.formatDuration(remainingMs),
                            ),
                            style = TechMonoSmall,
                            color = AccentCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                // Progress strip at bottom edge of thumbnail
                LinearProgressIndicator(
                    progress = { item.watchedFraction },
                    color = AccentCyan,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
