package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import com.example.ui.util.FormatUtils

private val QuickBookmarkChips = listOf("Favorite scene", "Quote", "Action", "Rewatch")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookmarksAndQueueSheetContent(
    uiState: PlayerUiState,
    onAddBookmark: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onJumpPosition: (Long) -> Unit,
    onJumpQueueIndex: (Int) -> Unit,
    onToggleAutoPlayNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    var selectedTab by remember { mutableIntStateOf(0) }
    var bookmarkLabel by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.watch_flow_bookmarks_queue_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Bookmarks,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Text(
                        text = "${stringResource(R.string.watch_flow_tab_bookmarks)} (${uiState.bookmarks.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.QueuePlayNext,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Text(
                        text = "${stringResource(R.string.watch_flow_tab_queue)} (${uiState.machine.queue.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }

        if (selectedTab == 0) {
            // Add bookmark at current position
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extended.raisedSurface,
                border = BorderStroke(1.dp, extended.subtleOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.watch_flow_add_bookmark),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = FormatUtils.formatDuration(uiState.machine.positionMs),
                            style = TechMonoMedium,
                            color = extended.accentCyan,
                        )
                    }

                    OutlinedTextField(
                        value = bookmarkLabel,
                        onValueChange = { bookmarkLabel = it },
                        placeholder = { Text(stringResource(R.string.watch_flow_bookmark_placeholder)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bookmark_label_input"),
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QuickBookmarkChips.forEach { preset ->
                            FilterChip(
                                selected = bookmarkLabel == preset,
                                onClick = { bookmarkLabel = preset },
                                label = { Text(preset) },
                                shape = RoundedCornerShape(10.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onAddBookmark(bookmarkLabel.ifBlank { "Scene ${uiState.bookmarks.size + 1}" })
                            bookmarkLabel = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_bookmark_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.watch_flow_add_bookmark))
                    }
                }
            }

            // Saved bookmarks list
            if (uiState.bookmarks.isEmpty()) {
                Text(
                    text = stringResource(R.string.watch_flow_bookmarks_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                )
            } else {
                uiState.bookmarks.forEach { bm ->
                    Surface(
                        onClick = {
                            onJumpPosition(bm.positionMs)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = extended.raisedSurface,
                        border = BorderStroke(1.dp, extended.accentCyan.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bm.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = FormatUtils.formatDuration(bm.positionMs),
                                    style = TechMonoSmall,
                                    color = extended.accentCyan,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteBookmark(bm.id) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete bookmark",
                                    tint = extended.mutedText,
                                )
                            }
                        }
                    }
                }
            }

            // Scene markers / chapters below
            if (uiState.chapters.isNotEmpty()) {
                HorizontalDivider(color = extended.subtleOutline)
                Text(
                    text = stringResource(R.string.player_chapters),
                    style = MaterialTheme.typography.titleSmall,
                    color = extended.mutedText,
                )
                uiState.chapters.forEach { chapter ->
                    Surface(
                        onClick = {
                            onJumpPosition(chapter.startTimeMs)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = extended.raisedSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(chapter.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = FormatUtils.formatDuration(chapter.startTimeMs),
                                style = TechMonoMedium,
                                color = extended.accentCyan,
                            )
                        }
                    }
                }
            }
        } else {
            // Up Next Queue tab
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_auto_play_next),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.settings_auto_play_next_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                    )
                }
                Switch(
                    checked = uiState.autoPlayNextEnabled,
                    onCheckedChange = { onToggleAutoPlayNext() },
                )
            }

            HorizontalDivider(color = extended.subtleOutline)

            val queue = uiState.machine.queue
            if (queue.size <= 1) {
                Text(
                    text = stringResource(R.string.watch_flow_queue_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                )
            }

            queue.forEachIndexed { idx, item ->
                val isCurrent = idx == uiState.machine.currentIndex
                Surface(
                    onClick = {
                        onJumpQueueIndex(idx)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    } else {
                        extended.raisedSurface
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else extended.subtleOutline,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = TechMonoSmall,
                            color = if (isCurrent) extended.accentCyan else extended.mutedText,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = buildString {
                                if (isCurrent) {
                                    append(stringResource(R.string.watch_flow_queue_now_playing))
                                }
                                if (item.durationMs > 0L) {
                                    if (isNotEmpty()) append(" • ")
                                    append(FormatUtils.formatDuration(item.durationMs))
                                }
                            }
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = TechMonoSmall,
                                    color = if (isCurrent) extended.accentCyan else extended.mutedText,
                                )
                            }
                        }
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.watch_flow_queue_now_playing),
                                tint = extended.accentCyan,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
