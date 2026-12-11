package com.example.domain.share

import kotlin.math.abs

enum class SyncWatchRole {
    IDLE,
    HOST,
    GUEST,
}

enum class AppLanguageOption(val tag: String, val nativeLabel: String) {
    SYSTEM("", "System default"),
    ENGLISH("en", "English"),
    TAMIL("ta", "தமிழ் (Tamil)"),
    HINDI("hi", "हिन्दी (Hindi)");

    companion object {
        fun fromStored(value: String?): AppLanguageOption {
            return entries.firstOrNull { it.tag.equals(value, ignoreCase = true) } ?: SYSTEM
        }
    }
}

data class WifiServerState(
    val isRunning: Boolean = false,
    val serverUrl: String = "",
    val port: Int = 8088,
    val pinCode: String = "",
    val sharedItemCount: Int = 0,
    val lastUploadMessage: String? = null,
    val errorMessage: String? = null,
)

data class DiscoveredSyncRoom(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
    val roomCode: String,
)

data class SyncWatchState(
    val role: SyncWatchRole = SyncWatchRole.IDLE,
    val roomCode: String = "",
    val hostAddress: String = "",
    val port: Int = SyncWatchProtocol.DEFAULT_PORT,
    val isConnected: Boolean = false,
    val peerCount: Int = 0,
    val statusText: String = "",
    val lastSyncedPositionMs: Long = 0L,
    val discoveredRooms: List<DiscoveredSyncRoom> = emptyList(),
)

data class SyncWatchCommand(
    val type: String,
    val positionMs: Long,
    val isPlaying: Boolean,
    val speed: Float = 1.0f,
    val sentAtEpochMs: Long = 0L,
    val roomCode: String = "",
)

data class CastRouteStatus(
    val isWirelessDisplayConnected: Boolean = false,
    val activeRouteName: String = "",
    val availableRoutes: List<String> = emptyList(),
    val statusNote: String = "Checking local displays & wireless routes…",
)

data class VideoExportState(
    val isExporting: Boolean = false,
    val progressPercent: Int = 0,
    val targetLabel: String = "",
    val sourceLabel: String = "",
    val outputDisplayName: String = "",
    val outputUriString: String? = null,
    val errorMessage: String? = null,
    val completed: Boolean = false,
)

data class OpenSourceLicenceItem(
    val name: String,
    val author: String,
    val licenceName: String,
    val summary: String,
    val licenceText: String,
)

/**
 * Pure-Kotlin helpers for LAN Sync Watch protocol parsing, drift correction, PIN generation,
 * and safe HTML escaping for the embedded Wi-Fi Transfer web page.
 */
object SyncWatchProtocol {
    const val DEFAULT_PORT = 8989
    const val CMD_SYNC = "SYNC"
    const val CMD_HELLO = "HELLO"
    const val DRIFT_THRESHOLD_MS = 450L

    fun encode(cmd: SyncWatchCommand): String {
        val safeType = cmd.type.replace("|", "").trim().uppercase().ifBlank { CMD_SYNC }
        val safeCode = cmd.roomCode.replace("|", "").trim()
        val playFlag = if (cmd.isPlaying) 1 else 0
        val speedInt = (cmd.speed.coerceIn(0.25f, 4.0f) * 100f).toInt()
        return "$safeType|${cmd.positionMs.coerceAtLeast(0L)}|$playFlag|$speedInt|${cmd.sentAtEpochMs}|$safeCode"
    }

    fun decode(line: String): SyncWatchCommand? {
        val parts = line.trim().split('|')
        if (parts.size < 5) return null
        val type = parts[0].uppercase()
        val posMs = parts[1].toLongOrNull() ?: return null
        val isPlaying = parts[2] == "1"
        val speed = (parts[3].toIntOrNull() ?: 100) / 100f
        val sentAt = parts[4].toLongOrNull() ?: 0L
        val code = parts.getOrNull(5).orEmpty()
        return SyncWatchCommand(
            type = type,
            positionMs = posMs.coerceAtLeast(0L),
            isPlaying = isPlaying,
            speed = speed.coerceIn(0.25f, 4.0f),
            sentAtEpochMs = sentAt,
            roomCode = code,
        )
    }

    /**
     * Returns true only when local and host playback positions diverge beyond [thresholdMs],
     * avoiding micro-stutters from frequent seeks.
     */
    fun shouldCorrectDrift(
        localPosMs: Long,
        remotePosMs: Long,
        thresholdMs: Long = DRIFT_THRESHOLD_MS,
    ): Boolean {
        return abs(localPosMs - remotePosMs) > thresholdMs.coerceAtLeast(100L)
    }

    fun parseHostAddressInput(raw: String, defaultPort: Int = DEFAULT_PORT): Pair<String, Int>? {
        val cleaned = raw.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore('/')
        if (cleaned.isBlank()) return null
        val colonIdx = cleaned.lastIndexOf(':')
        return if (colonIdx > 0) {
            val host = cleaned.substring(0, colonIdx).trim()
            val port = cleaned.substring(colonIdx + 1).trim().toIntOrNull()
            if (host.isNotBlank() && port != null && port in 1024..65535) {
                host to port
            } else {
                null
            }
        } else {
            cleaned to defaultPort
        }
    }

    fun generatePinCode(seed: Long): String {
        val positive = abs(seed % 9000L) + 1000L
        return positive.toString()
    }

    fun escapeHtml(input: String): String {
        return buildString(input.length) {
            for (ch in input) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }
    }
}

object ClearPlayLicences {
    private const val APACHE_2_TEXT = """Apache License, Version 2.0
Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0.
Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied."""

    private const val MIT_SHADER_TEXT = """MIT License
Permission is hereby granted, free of charge, to any person obtaining a copy of these shaders and associated source files, to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, subject to the standard MIT warranty disclaimer."""

    private const val SIL_OFL_TEXT = """SIL Open Font License, Version 1.1
These font files are licensed under the SIL Open Font License (OFL 1.1) and bundled locally inside the app with zero network font requests."""

    val all: List<OpenSourceLicenceItem> = listOf(
        OpenSourceLicenceItem(
            name = "ClearPlay GPU Upscale & Cinema Shaders",
            author = "ClearPlay Original GLSL",
            licenceName = "MIT License",
            summary = "Custom OpenGL ES 2.0/3.0 edge-adaptive upscaling (EASU-inspired), contrast-adaptive sharpening (CAS-inspired), denoise, deband, deinterlace, and ACES-inspired filmic HDR→SDR tone-mapping shaders.",
            licenceText = MIT_SHADER_TEXT,
        ),
        OpenSourceLicenceItem(
            name = "AndroidX Media3 (ExoPlayer, Effect, Session, Transformer)",
            author = "The Android Open Source Project",
            licenceName = "Apache 2.0",
            summary = "Hardware-accelerated media playback engine, OpenGL video effect pipeline, MediaSession background controls, and offline GPU video export.",
            licenceText = APACHE_2_TEXT,
        ),
        OpenSourceLicenceItem(
            name = "Jetpack Compose & Material 3",
            author = "The Android Open Source Project",
            licenceName = "Apache 2.0",
            summary = "Declarative Android UI toolkit, Material 3 components, adaptive layouts, and animations.",
            licenceText = APACHE_2_TEXT,
        ),
        OpenSourceLicenceItem(
            name = "AndroidX Room & DataStore",
            author = "The Android Open Source Project",
            licenceName = "Apache 2.0",
            summary = "100% local SQLite storage for bookmarks, playlists, resume timestamps, Watch Later, and user preferences.",
            licenceText = APACHE_2_TEXT,
        ),
        OpenSourceLicenceItem(
            name = "Kotlin Coroutines",
            author = "JetBrains s.r.o.",
            licenceName = "Apache 2.0",
            summary = "Structured asynchronous concurrency for media scanning, local Wi-Fi transfer, and LAN Sync Watch.",
            licenceText = APACHE_2_TEXT,
        ),
        OpenSourceLicenceItem(
            name = "Coil Compose",
            author = "Coil Contributors",
            licenceName = "Apache 2.0",
            summary = "Fast asynchronous image rendering for thumbnails and artwork.",
            licenceText = APACHE_2_TEXT,
        ),
        OpenSourceLicenceItem(
            name = "Sora, Inter & JetBrains Mono Fonts",
            author = "Google Fonts / JetBrains",
            licenceName = "SIL OFL 1.1",
            summary = "Locally bundled typography with zero external font downloads.",
            licenceText = SIL_OFL_TEXT,
        ),
    )
}
