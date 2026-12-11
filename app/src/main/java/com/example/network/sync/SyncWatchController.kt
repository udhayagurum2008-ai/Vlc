package com.example.network.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.domain.share.DiscoveredSyncRoom
import com.example.domain.share.SyncWatchCommand
import com.example.domain.share.SyncWatchProtocol
import com.example.domain.share.SyncWatchRole
import com.example.domain.share.SyncWatchState
import com.example.network.wifi.ClearPlayWifiServer
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Local-Wi-Fi Sync Watch controller:
 * - Host opens a lightweight TCP room socket + advertises over Android NsdManager (`_clearplay._tcp.`).
 * - Guest discovers nearby ClearPlay rooms automatically on Wi-Fi or connects via IP:Port.
 * - Synchronizes play, pause, seek, and playback speed in real time with zero cloud servers.
 */
class SyncWatchController(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager: NsdManager? =
        runCatching { context.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()

    private val _state = MutableStateFlow(SyncWatchState())
    val state: StateFlow<SyncWatchState> = _state.asStateFlow()

    private val _incomingCommands = MutableSharedFlow<SyncWatchCommand>(extraBufferCapacity = 16)
    val incomingCommands: SharedFlow<SyncWatchCommand> = _incomingCommands.asSharedFlow()

    private var hostServerSocket: ServerSocket? = null
    private var hostAcceptJob: Job? = null
    private val connectedPeers = CopyOnWriteArrayList<Socket>()

    private var guestSocket: Socket? = null
    private var guestReadJob: Job? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun startHosting() {
        stopSession()
        val ip = ClearPlayWifiServer.findLocalIpv4Address()
        if (ip == null) {
            _state.value = SyncWatchState(
                statusText = "Connect to Wi-Fi or mobile hotspot to host Sync Watch.",
            )
            return
        }

        val server = runCatching { ServerSocket(SyncWatchProtocol.DEFAULT_PORT) }
            .getOrElse { runCatching { ServerSocket(0) }.getOrNull() }
        if (server == null) {
            _state.value = SyncWatchState(
                statusText = "Could not open Sync Watch port on this network.",
            )
            return
        }

        hostServerSocket = server
        val port = server.localPort
        val roomCode = SyncWatchProtocol.generatePinCode(System.currentTimeMillis() xor port.toLong())

        _state.value = SyncWatchState(
            role = SyncWatchRole.HOST,
            roomCode = roomCode,
            hostAddress = ip,
            port = port,
            isConnected = true,
            peerCount = 0,
            statusText = "Hosting room $roomCode at $ip:$port",
        )

        registerNsdService(roomCode, port)

        hostAcceptJob = scope.launch {
            while (isActive && !server.isClosed) {
                val peer = runCatching { server.accept() }.getOrNull() ?: break
                connectedPeers.add(peer)
                updatePeerCount()
                launch {
                    monitorPeerDisconnect(peer)
                }
            }
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String?) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("clearplay", ignoreCase = true)) return
                @Suppress("DEPRECATION")
                runCatching {
                    manager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val host = info.host?.hostAddress ?: return
                                val port = info.port
                                val name = info.serviceName.orEmpty()
                                val code = name.substringAfterLast('-').ifBlank { "ROOM" }
                                val room = DiscoveredSyncRoom(
                                    serviceName = name,
                                    hostAddress = host,
                                    port = port,
                                    roomCode = code,
                                )
                                _state.update { state ->
                                    val updated = (state.discoveredRooms.filterNot {
                                        it.hostAddress == host && it.port == port
                                    }) + room
                                    state.copy(discoveredRooms = updated)
                                }
                            }
                        },
                    )
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val lostName = serviceInfo.serviceName.orEmpty()
                _state.update { state ->
                    state.copy(discoveredRooms = state.discoveredRooms.filterNot { it.serviceName == lostName })
                }
            }

            override fun onDiscoveryStopped(serviceType: String?) = Unit
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                stopDiscovery()
            }

            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun joinRoom(hostAddressInput: String) {
        val parsed = SyncWatchProtocol.parseHostAddressInput(hostAddressInput)
        if (parsed == null) {
            _state.update { it.copy(statusText = "Enter a valid local host IP (e.g. 192.168.1.42:8989)") }
            return
        }
        joinRoom(parsed.first, parsed.second, roomCode = "")
    }

    fun joinRoom(host: String, port: Int, roomCode: String = "") {
        stopSession()
        _state.update {
            it.copy(
                role = SyncWatchRole.GUEST,
                hostAddress = host,
                port = port,
                roomCode = roomCode,
                isConnected = false,
                statusText = "Connecting to $host:$port…",
            )
        }

        guestReadJob = scope.launch {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 4_000)
                guestSocket = sock
                _state.update {
                    it.copy(
                        isConnected = true,
                        statusText = "Synced with host $host:$port",
                    )
                }

                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    val cmd = SyncWatchProtocol.decode(line) ?: continue
                    _state.update {
                        it.copy(
                            lastSyncedPositionMs = cmd.positionMs,
                            roomCode = cmd.roomCode.ifBlank { it.roomCode },
                        )
                    }
                    _incomingCommands.tryEmit(cmd)
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isConnected = false,
                        statusText = "Could not connect to $host:$port (${e.localizedMessage ?: "unreachable"})",
                    )
                }
            } finally {
                runCatching { guestSocket?.close() }
                guestSocket = null
                _state.update {
                    if (it.role == SyncWatchRole.GUEST && it.isConnected) {
                        it.copy(isConnected = false, statusText = "Host ended Sync Watch room")
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun broadcastPlaybackState(positionMs: Long, isPlaying: Boolean, speed: Float) {
        val current = _state.value
        if (current.role != SyncWatchRole.HOST || connectedPeers.isEmpty()) return

        val line = SyncWatchProtocol.encode(
            SyncWatchCommand(
                type = SyncWatchProtocol.CMD_SYNC,
                positionMs = positionMs,
                isPlaying = isPlaying,
                speed = speed,
                sentAtEpochMs = System.currentTimeMillis(),
                roomCode = current.roomCode,
            ),
        ) + "\n"

        scope.launch {
            val dead = mutableListOf<Socket>()
            for (peer in connectedPeers) {
                runCatching {
                    val writer = BufferedWriter(OutputStreamWriter(peer.getOutputStream()))
                    writer.write(line)
                    writer.flush()
                }.onFailure {
                    dead.add(peer)
                }
            }
            if (dead.isNotEmpty()) {
                dead.forEach {
                    runCatching { it.close() }
                    connectedPeers.remove(it)
                }
                updatePeerCount()
            }
        }
    }

    fun stopSession() {
        unregisterNsdService()
        hostAcceptJob?.cancel()
        hostAcceptJob = null
        guestReadJob?.cancel()
        guestReadJob = null

        connectedPeers.forEach { runCatching { it.close() } }
        connectedPeers.clear()

        runCatching { hostServerSocket?.close() }
        hostServerSocket = null

        runCatching { guestSocket?.close() }
        guestSocket = null

        _state.update {
            SyncWatchState(discoveredRooms = it.discoveredRooms)
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
    }

    private fun monitorPeerDisconnect(peer: Socket) {
        runCatching {
            val reader = BufferedReader(InputStreamReader(peer.getInputStream()))
            while (reader.readLine() != null) {
                // Keep socket open until peer closes
            }
        }
        runCatching { peer.close() }
        connectedPeers.remove(peer)
        updatePeerCount()
    }

    private fun updatePeerCount() {
        val count = connectedPeers.size
        _state.update { state ->
            if (state.role == SyncWatchRole.HOST) {
                state.copy(
                    peerCount = count,
                    statusText = "Hosting room ${state.roomCode} at ${state.hostAddress}:${state.port} • $count joined",
                )
            } else {
                state
            }
        }
    }

    private fun registerNsdService(roomCode: String, port: Int) {
        unregisterNsdService()
        val manager = nsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = "ClearPlay-$roomCode"
            serviceType = SERVICE_TYPE
            this.port = port
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
    }

    companion object {
        private const val SERVICE_TYPE = "_clearplay._tcp."
    }
}
