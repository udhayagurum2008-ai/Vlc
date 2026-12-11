package com.example.network.wifi

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.domain.model.MediaItem
import com.example.domain.share.SyncWatchProtocol
import com.example.domain.share.WifiServerState
import com.example.ui.util.FormatUtils
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin local-Wi-Fi HTTP/1.1 server for ClearPlay:
 * - Serves a dark Midnight Cinema browser portal to download or stream videos over local Wi-Fi
 *   (with HTTP 206 Range support for smooth scrubbing on laptops & Smart TVs).
 * - Accepts video uploads from a browser on the same Wi-Fi directly into Movies/ClearPlay
 *   via zero-permission MediaStore (API 29+) or app-external Movies (API 26-28).
 * - 100% local network only; nothing leaves the user's Wi-Fi.
 */
class ClearPlayWifiServer(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    private var sharedMediaItems: List<MediaItem> = emptyList()

    @Volatile
    private var onUploadCompleted: (() -> Unit)? = null

    private val _state = MutableStateFlow(WifiServerState())
    val state: StateFlow<WifiServerState> = _state.asStateFlow()

    fun updateSharedMedia(items: List<MediaItem>) {
        sharedMediaItems = items
        _state.update { it.copy(sharedItemCount = items.size) }
    }

    fun start(
        mediaItems: List<MediaItem>,
        onMediaUploaded: () -> Unit,
    ) {
        if (_state.value.isRunning) {
            updateSharedMedia(mediaItems)
            return
        }
        sharedMediaItems = mediaItems
        onUploadCompleted = onMediaUploaded

        val ip = findLocalIpv4Address()
        if (ip == null) {
            _state.update {
                WifiServerState(
                    isRunning = false,
                    sharedItemCount = mediaItems.size,
                    errorMessage = "Connect to Wi-Fi or turn on mobile hotspot to start local transfer.",
                )
            }
            return
        }

        val socket = runCatching { ServerSocket(8088) }
            .getOrElse { runCatching { ServerSocket(0) }.getOrNull() }
        if (socket == null) {
            _state.update {
                WifiServerState(
                    isRunning = false,
                    sharedItemCount = mediaItems.size,
                    errorMessage = "Could not open a local Wi-Fi port.",
                )
            }
            return
        }

        serverSocket = socket
        val port = socket.localPort
        val pin = SyncWatchProtocol.generatePinCode(System.currentTimeMillis())
        val url = "http://$ip:$port"

        _state.value = WifiServerState(
            isRunning = true,
            serverUrl = url,
            port = port,
            pinCode = pin,
            sharedItemCount = mediaItems.size,
            lastUploadMessage = null,
            errorMessage = null,
        )

        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch {
                    handleClient(client)
                }
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.update {
            it.copy(
                isRunning = false,
                serverUrl = "",
                errorMessage = null,
            )
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 15_000
            val input = BufferedInputStream(client.getInputStream())
            val output = client.getOutputStream()

            val requestLine = readAsciiLine(input) ?: return
            val tokens = requestLine.split(' ')
            if (tokens.size < 2) return
            val method = tokens[0].uppercase()
            val fullPath = tokens[1]
            val path = fullPath.substringBefore('?')

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] =
                        line.substring(colon + 1).trim()
                }
            }

            when {
                method == "GET" && (path == "/" || path == "/index.html") -> {
                    serveIndexHtml(output)
                }
                method == "GET" && path.startsWith("/media/") -> {
                    val idx = path.removePrefix("/media/").substringBefore('/').toIntOrNull()
                    val item = idx?.let { sharedMediaItems.getOrNull(it) }
                    if (item == null) {
                        sendTextResponse(output, 404, "Not Found", "Media item not found.")
                    } else {
                        serveMediaItem(item, headers["range"], output)
                    }
                }
                method == "POST" && path == "/upload" -> {
                    handleUpload(input, headers, output)
                }
                else -> {
                    sendTextResponse(output, 404, "Not Found", "ClearPlay Wi-Fi Transfer: Page not found.")
                }
            }
        }
    }

    private fun serveIndexHtml(output: OutputStream) {
        val items = sharedMediaItems
        val rowsHtml = buildString {
            if (items.isEmpty()) {
                append("<p class='muted'>No videos in ClearPlay library yet. Upload a video above!</p>")
            } else {
                items.forEachIndexed { idx, item ->
                    val safeTitle = SyncWatchProtocol.escapeHtml(item.title)
                    val safeName = SyncWatchProtocol.escapeHtml(item.fileName)
                    val meta = listOfNotNull(
                        item.resolutionBadge.label.takeIf { it.isNotBlank() },
                        FormatUtils.formatDuration(item.durationMs).takeIf { item.durationMs > 0L },
                        FormatUtils.formatFileSize(item.sizeBytes).takeIf { item.sizeBytes > 0L },
                    ).joinToString(" • ")
                    append(
                        """
                        <div class="card">
                          <div class="info">
                            <div class="title">$safeTitle</div>
                            <div class="sub">$safeName — ${SyncWatchProtocol.escapeHtml(meta)}</div>
                          </div>
                          <div class="actions">
                            <a class="btn" href="/media/$idx" target="_blank">Stream</a>
                            <a class="btn primary" href="/media/$idx" download="$safeName">Download</a>
                          </div>
                        </div>
                        """.trimIndent(),
                    )
                }
            }
        }

        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>ClearPlay Wi-Fi Transfer</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; background: #090910; color: #F5F7FF; margin: 0; padding: 24px; }
                .wrap { max-width: 820px; margin: 0 auto; }
                h1 { margin: 0 0 6px; font-size: 24px; color: #38E8FF; }
                .muted { color: #A6ADCC; font-size: 14px; }
                .upload { background: #141626; border: 1px solid #2A2F4A; border-radius: 16px; padding: 16px; margin: 18px 0 24px; }
                .card { display: flex; justify-content: space-between; align-items: center; gap: 12px; background: #141626; border: 1px solid #2A2F4A; border-radius: 14px; padding: 12px 14px; margin-bottom: 10px; flex-wrap: wrap; }
                .title { font-weight: 600; font-size: 15px; }
                .sub { font-size: 12px; color: #A6ADCC; margin-top: 3px; }
                .actions { display: flex; gap: 8px; }
                .btn { text-decoration: none; color: #F5F7FF; background: #232742; padding: 8px 14px; border-radius: 10px; font-size: 13px; border: 0; cursor: pointer; }
                .btn.primary { background: #7C5CFF; color: #fff; font-weight: 600; }
                input[type=file] { color: #F5F7FF; margin: 10px 0; width: 100%; }
              </style>
            </head>
            <body>
              <div class="wrap">
                <h1>ClearPlay Wi-Fi Transfer</h1>
                <div class="muted">100% local Wi-Fi — nothing leaves your network.</div>
                <div class="upload">
                  <form method="POST" action="/upload" enctype="multipart/form-data">
                    <strong>Send video to phone (Movies/ClearPlay)</strong><br />
                    <input type="file" name="file" accept="video/*,audio/*" required />
                    <button class="btn primary" type="submit">Upload to ClearPlay</button>
                  </form>
                </div>
                $rowsHtml
              </div>
            </body>
            </html>
        """.trimIndent()

        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }

    private fun serveMediaItem(item: MediaItem, rangeHeader: String?, output: OutputStream) {
        val uri = Uri.parse(item.uriString)
        val totalLen = item.sizeBytes.takeIf { it > 0L }
            ?: runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            }.getOrNull()?.takeIf { it > 0L }
            ?: -1L

        val mime = item.mimeType.ifBlank { "video/mp4" }
        var rangeStart = 0L
        var rangeEnd = if (totalLen > 0L) totalLen - 1L else -1L
        var isPartial = false

        if (rangeHeader != null && rangeHeader.startsWith("bytes=") && totalLen > 0L) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
            val dash = spec.indexOf('-')
            if (dash >= 0) {
                val s = spec.substring(0, dash).trim().toLongOrNull()
                val e = spec.substring(dash + 1).trim().toLongOrNull()
                if (s != null) {
                    rangeStart = s.coerceIn(0L, totalLen - 1L)
                    rangeEnd = (e ?: (totalLen - 1L)).coerceIn(rangeStart, totalLen - 1L)
                    isPartial = true
                }
            }
        }

        val stream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        if (stream == null) {
            sendTextResponse(output, 404, "Not Found", "Unable to read media file.")
            return
        }

        stream.use { input ->
            if (rangeStart > 0L) {
                skipFully(input, rangeStart)
            }
            val contentLength = if (totalLen > 0L && rangeEnd >= rangeStart) {
                rangeEnd - rangeStart + 1L
            } else {
                -1L
            }
            val header = buildString {
                if (isPartial) {
                    append("HTTP/1.1 206 Partial Content\r\n")
                    append("Content-Range: bytes $rangeStart-$rangeEnd/$totalLen\r\n")
                } else {
                    append("HTTP/1.1 200 OK\r\n")
                }
                append("Content-Type: $mime\r\n")
                append("Accept-Ranges: bytes\r\n")
                if (contentLength >= 0L) {
                    append("Content-Length: $contentLength\r\n")
                }
                append("Connection: close\r\n\r\n")
            }
            output.write(header.toByteArray(Charsets.US_ASCII))

            val buffer = ByteArray(64 * 1024)
            var remaining = contentLength
            while (true) {
                val toRead = if (remaining < 0L) {
                    buffer.size
                } else {
                    minOf(buffer.size.toLong(), remaining).toInt()
                }
                if (toRead <= 0) break
                val read = input.read(buffer, 0, toRead)
                if (read <= 0) break
                output.write(buffer, 0, read)
                if (remaining > 0L) remaining -= read
            }
            output.flush()
        }
    }

    private fun handleUpload(
        input: BufferedInputStream,
        headers: Map<String, String>,
        output: OutputStream,
    ) {
        val contentType = headers["content-type"].orEmpty()
        val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L
        val boundaryMatch = Regex("""boundary=([^;\s]+)""").find(contentType)
        val boundary = boundaryMatch?.groupValues?.getOrNull(1)?.trim('"')
        if (boundary.isNullOrBlank() || contentLength <= 0L) {
            sendTextResponse(output, 400, "Bad Request", "Expected multipart/form-data file upload.")
            return
        }

        val boundaryBytes = "--$boundary".toByteArray(Charsets.ISO_8859_1)
        val firstLine = readAsciiLine(input)
        if (firstLine == null || !firstLine.startsWith("--$boundary")) {
            sendTextResponse(output, 400, "Bad Request", "Malformed multipart upload.")
            return
        }

        var fileName = "ClearPlay_Upload_${System.currentTimeMillis()}.mp4"
        var partMime = "video/mp4"
        while (true) {
            val line = readAsciiLine(input) ?: break
            if (line.isEmpty()) break
            if (line.startsWith("Content-Disposition:", ignoreCase = true)) {
                val match = Regex("""filename="([^"]+)"""").find(line)
                val raw = match?.groupValues?.getOrNull(1)
                if (!raw.isNullOrBlank()) {
                    fileName = runCatching { URLDecoder.decode(raw, "UTF-8") }
                        .getOrDefault(raw)
                        .substringAfterLast('/')
                        .substringAfterLast('\\')
                        .replace(Regex("""[^A-Za-z0-9._\-\s]+"""), "_")
                        .ifBlank { fileName }
                }
            } else if (line.startsWith("Content-Type:", ignoreCase = true)) {
                partMime = line.substringAfter(':').trim().ifBlank { "video/mp4" }
            }
        }

        val saved = saveMultipartStreamToMovies(
            input = input,
            fileName = fileName,
            mimeType = partMime,
            endBoundary = "\r\n--$boundary".toByteArray(Charsets.ISO_8859_1),
        )

        if (saved) {
            _state.update { it.copy(lastUploadMessage = "Received over Wi-Fi: $fileName") }
            onUploadCompleted?.invoke()
            val redirect = "HTTP/1.1 303 See Other\r\nLocation: /\r\nConnection: close\r\n\r\n"
            output.write(redirect.toByteArray(Charsets.US_ASCII))
            output.flush()
        } else {
            sendTextResponse(output, 500, "Internal Server Error", "Could not save uploaded file.")
        }
    }

    private fun saveMultipartStreamToMovies(
        input: BufferedInputStream,
        fileName: String,
        mimeType: String,
        endBoundary: ByteArray,
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClearPlay")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = runCatching {
                resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return false

            val ok = runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    copyUntilBoundary(input, out, endBoundary)
                } ?: false
            }.getOrDefault(false)

            if (ok) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                runCatching { resolver.update(uri, values, null, null) }
            } else {
                runCatching { resolver.delete(uri, null, null) }
            }
            ok
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.cacheDir,
                "ClearPlay",
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            runCatching {
                FileOutputStream(outFile).use { out ->
                    copyUntilBoundary(input, out, endBoundary)
                }
            }.getOrDefault(false)
        }
    }

    private fun copyUntilBoundary(
        input: InputStream,
        output: OutputStream,
        boundary: ByteArray,
    ): Boolean {
        val tail = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        val bLen = boundary.size
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            tail.write(buf, 0, read)
            val data = tail.toByteArray()
            val idx = indexOfBytes(data, boundary)
            if (idx >= 0) {
                if (idx > 0) output.write(data, 0, idx)
                output.flush()
                return true
            }
            val safeWriteLen = (data.size - bLen).coerceAtLeast(0)
            if (safeWriteLen > 0) {
                output.write(data, 0, safeWriteLen)
                tail.reset()
                tail.write(data, safeWriteLen, data.size - safeWriteLen)
            }
        }
        val leftover = tail.toByteArray()
        if (leftover.isNotEmpty()) output.write(leftover)
        output.flush()
        return true
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun sendTextResponse(output: OutputStream, code: Int, reason: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        output.write(header.toByteArray(Charsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }

    private fun readAsciiLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString("ISO-8859-1")
            }
            if (b == '\n'.code) {
                val arr = baos.toByteArray()
                val len = if (prev == '\r'.code && arr.isNotEmpty()) arr.size - 1 else arr.size
                return String(arr, 0, len, Charsets.ISO_8859_1)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var left = bytes
        val sink = ByteArray(8192)
        while (left > 0L) {
            val skipped = input.skip(left)
            if (skipped > 0L) {
                left -= skipped
            } else {
                val read = input.read(sink, 0, minOf(sink.size.toLong(), left).toInt())
                if (read <= 0) break
                left -= read
            }
        }
    }

    companion object {
        fun findLocalIpv4Address(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                var fallback: String? = null
                for (iface in interfaces) {
                    if (!iface.isUp || iface.isLoopback) continue
                    for (addr in iface.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (ip.startsWith("192.168.") || ip.startsWith("10.")) {
                                return ip
                            }
                            if (fallback == null) fallback = ip
                        }
                    }
                }
                fallback
            }.getOrNull()
        }
    }
}
