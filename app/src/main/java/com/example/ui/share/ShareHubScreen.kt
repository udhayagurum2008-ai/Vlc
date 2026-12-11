package com.example.ui.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.share.CastRouteStatus
import com.example.domain.share.SyncWatchRole
import com.example.domain.share.SyncWatchState
import com.example.domain.share.WifiServerState
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareHubScreen(
    castStatus: CastRouteStatus,
    wifiState: WifiServerState,
    syncState: SyncWatchState,
    onBack: () -> Unit,
    onRefreshCastRoutes: () -> Unit,
    onOpenSystemCast: () -> Unit,
    onToggleWifiServer: () -> Unit,
    onHostSyncRoom: () -> Unit,
    onScanSyncRooms: () -> Unit,
    onJoinSyncRoomInput: (String) -> Unit,
    onJoinDiscoveredRoom: (host: String, port: Int, code: String) -> Unit,
    onLeaveSyncRoom: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extended = ClearPlayThemeTokens.extended
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var hostInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefreshCastRoutes()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("share_hub_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.share_hub_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Cast & TV Display Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("cast_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (castStatus.isWirelessDisplayConnected) {
                            extended.accentCyan
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                tint = extended.accentCyan,
                            )
                            Text(
                                text = stringResource(R.string.cast_card_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Text(
                            text = castStatus.statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (castStatus.isWirelessDisplayConnected) {
                                extended.accentCyan
                            } else {
                                extended.mutedText
                            },
                        )

                        if (castStatus.availableRoutes.isNotEmpty()) {
                            castStatus.availableRoutes.forEach { route ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = extended.raisedSurface,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = route,
                                        style = TechMonoSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onOpenSystemCast,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_system_cast_button"),
                            ) {
                                Icon(Icons.Rounded.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.cast_open_system))
                            }
                            OutlinedButton(
                                onClick = onRefreshCastRoutes,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cast_refresh),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Local Wi-Fi Transfer & Smart TV Browser Streaming Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("wifi_transfer_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (wifiState.isRunning) extended.accentCyan else MaterialTheme.colorScheme.outline,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (wifiState.isRunning) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = if (wifiState.isRunning) extended.accentCyan else extended.mutedText,
                            )
                            Text(
                                text = stringResource(R.string.wifi_transfer_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Text(
                            text = stringResource(R.string.wifi_transfer_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText,
                        )

                        if (wifiState.isRunning && wifiState.serverUrl.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extended.raisedSurface,
                                border = BorderStroke(1.dp, extended.accentCyan.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = wifiState.serverUrl,
                                            style = TechMonoMedium,
                                            color = extended.accentCyan,
                                        )
                                        Text(
                                            text = "Serving ${wifiState.sharedItemCount} local media file(s) • Range streaming enabled",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extended.mutedText,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(wifiState.serverUrl))
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.wifi_transfer_copied),
                                                )
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.wifi_transfer_copy_url),
                                            tint = extended.accentCyan,
                                        )
                                    }
                                }
                            }
                        }

                        wifiState.lastUploadMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = TechMonoSmall,
                                color = extended.accentCyan,
                            )
                        }

                        wifiState.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Button(
                            onClick = onToggleWifiServer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("toggle_wifi_server_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    if (wifiState.isRunning) R.string.wifi_transfer_stop else R.string.wifi_transfer_start,
                                ),
                            )
                        }
                    }
                }
            }

            // 3. Sync Watch (Local Wi-Fi) Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("sync_watch_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (syncState.role != SyncWatchRole.IDLE) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = extended.accentCyan,
                            )
                            Text(
                                text = stringResource(R.string.sync_watch_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Text(
                            text = stringResource(R.string.sync_watch_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText,
                        )

                        if (syncState.statusText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = extended.raisedSurface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = syncState.statusText,
                                    style = TechMonoSmall,
                                    color = if (syncState.isConnected) extended.accentCyan else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        if (syncState.role == SyncWatchRole.IDLE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onHostSyncRoom,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sync_watch_host_button"),
                                ) {
                                    Text(stringResource(R.string.sync_watch_host))
                                }
                                OutlinedButton(
                                    onClick = onScanSyncRooms,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sync_watch_scan_button"),
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.sync_watch_scan), maxLines = 1)
                                }
                            }

                            if (syncState.discoveredRooms.isNotEmpty()) {
                                syncState.discoveredRooms.forEach { room ->
                                    Surface(
                                        onClick = {
                                            onJoinDiscoveredRoom(room.hostAddress, room.port, room.roomCode)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = extended.raisedSurface,
                                        border = BorderStroke(1.dp, extended.accentCyan.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text("Room ${room.roomCode}", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${room.hostAddress}:${room.port}",
                                                    style = TechMonoSmall,
                                                    color = extended.mutedText,
                                                )
                                            }
                                            Text(
                                                text = stringResource(R.string.sync_watch_join),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = extended.accentCyan,
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = extended.subtleOutline)

                            OutlinedTextField(
                                value = hostInput,
                                onValueChange = { hostInput = it },
                                placeholder = { Text(stringResource(R.string.sync_watch_host_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_watch_host_input"),
                            )
                            OutlinedButton(
                                onClick = { onJoinSyncRoomInput(hostInput) },
                                enabled = hostInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sync_watch_join_button"),
                            ) {
                                Text(stringResource(R.string.sync_watch_join))
                            }
                        } else {
                            OutlinedButton(
                                onClick = onLeaveSyncRoom,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sync_watch_leave_button"),
                            ) {
                                Text(stringResource(R.string.sync_watch_leave))
                            }
                        }
                    }
                }
            }

            // Local-only privacy pledge
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = extended.accentCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.share_hub_local_pledge),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
