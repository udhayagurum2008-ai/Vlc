package com.example.domain.subtitle

enum class SubtitleFormat {
    SRT,
    VTT,
    ASS,
    UNKNOWN,
}

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class SubtitleTrackData(
    val fileName: String,
    val format: SubtitleFormat,
    val cues: List<SubtitleCue>,
) {
    /**
     * Returns all cues active at [positionMs] adjusted by [delayMs].
     * Positive delay shifts subtitles later (shows cue later in the video).
     */
    fun activeCuesAt(positionMs: Long, delayMs: Long = 0L): List<SubtitleCue> {
        val adjustedPos = positionMs - delayMs
        return cues.filter { adjustedPos in it.startMs..it.endMs }
    }
}

/**
 * Pure-Kotlin subtitle parser supporting SRT, WebVTT, and ASS/SSA scripts.
 * Strips styling tags cleanly and sorts cues chronologically for fast lookup.
 */
object SubtitleParser {

    private val srtTimeRegex = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""",
    )

    private val vttShortTimeRegex = Regex(
        """(\d{2}):(\d{2})\.(\d{1,3})\s*-->\s*(\d{2}):(\d{2})\.(\d{1,3})""",
    )

    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val assOverrideTagRegex = Regex("""\{[^}]*\}""")

    fun parse(rawContent: String, fileName: String = ""): SubtitleTrackData {
        val cleaned = rawContent.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        val format = detectFormat(cleaned, fileName)
        val cues = when (format) {
            SubtitleFormat.SRT -> parseSrt(cleaned)
            SubtitleFormat.VTT -> parseVtt(cleaned)
            SubtitleFormat.ASS -> parseAss(cleaned)
            SubtitleFormat.UNKNOWN -> parseSrt(cleaned).ifEmpty { parseVtt(cleaned) }
        }.sortedBy { it.startMs }

        return SubtitleTrackData(
            fileName = fileName,
            format = format,
            cues = cues,
        )
    }

    fun detectFormat(content: String, fileName: String): SubtitleFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            ext == "ass" || ext == "ssa" || content.contains("[Events]", ignoreCase = true) -> SubtitleFormat.ASS
            ext == "vtt" || content.trimStart().startsWith("WEBVTT", ignoreCase = true) -> SubtitleFormat.VTT
            ext == "srt" || srtTimeRegex.containsMatchIn(content) -> SubtitleFormat.SRT
            else -> SubtitleFormat.UNKNOWN
        }
    }

    fun parseSrt(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val blocks = content.trim().split(Regex("""\n{2,}"""))
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) continue

            val match = srtTimeRegex.find(lines[timeLineIndex]) ?: continue
            val startMs = toMillis(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                normalizeMillis(match.groupValues[4]),
            )
            val endMs = toMillis(
                match.groupValues[5].toLong(),
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                normalizeMillis(match.groupValues[8]),
            )

            val text = lines.drop(timeLineIndex + 1)
                .joinToString("\n")
                .replace(htmlTagRegex, "")
                .trim()
            if (text.isNotEmpty() && endMs >= startMs) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = text))
            }
        }
        return cues
    }

    fun parseVtt(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val blocks = content.trim().split(Regex("""\n{2,}"""))
        for (block in blocks) {
            val trimmed = block.trim()
            if (trimmed.startsWith("WEBVTT", ignoreCase = true) ||
                trimmed.startsWith("NOTE", ignoreCase = true) ||
                trimmed.startsWith("STYLE", ignoreCase = true)
            ) {
                continue
            }
            val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) continue

            val timeLine = lines[timeLineIndex]
            val fullMatch = srtTimeRegex.find(timeLine)
            val shortMatch = if (fullMatch == null) vttShortTimeRegex.find(timeLine) else null

            val range: Pair<Long, Long> = when {
                fullMatch != null -> {
                    val start = toMillis(
                        fullMatch.groupValues[1].toLong(),
                        fullMatch.groupValues[2].toLong(),
                        fullMatch.groupValues[3].toLong(),
                        normalizeMillis(fullMatch.groupValues[4]),
                    )
                    val end = toMillis(
                        fullMatch.groupValues[5].toLong(),
                        fullMatch.groupValues[6].toLong(),
                        fullMatch.groupValues[7].toLong(),
                        normalizeMillis(fullMatch.groupValues[8]),
                    )
                    start to end
                }
                shortMatch != null -> {
                    val start = toMillis(
                        0L,
                        shortMatch.groupValues[1].toLong(),
                        shortMatch.groupValues[2].toLong(),
                        normalizeMillis(shortMatch.groupValues[3]),
                    )
                    val end = toMillis(
                        0L,
                        shortMatch.groupValues[4].toLong(),
                        shortMatch.groupValues[5].toLong(),
                        normalizeMillis(shortMatch.groupValues[6]),
                    )
                    start to end
                }
                else -> continue
            }

            val text = lines.drop(timeLineIndex + 1)
                .joinToString("\n")
                .replace(htmlTagRegex, "")
                .trim()
            if (text.isNotEmpty() && range.second >= range.first) {
                cues.add(SubtitleCue(startMs = range.first, endMs = range.second, text = text))
            }
        }
        return cues
    }

    fun parseAss(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        var inEvents = false
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.startsWith("[")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue

            if (line.startsWith("Format:", ignoreCase = true)) {
                val fields = line.substringAfter(':').split(',').map { it.trim().lowercase() }
                fields.indexOf("start").takeIf { it >= 0 }?.let { startIdx = it }
                fields.indexOf("end").takeIf { it >= 0 }?.let { endIdx = it }
                fields.indexOf("text").takeIf { it >= 0 }?.let { textIdx = it }
            } else if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(':').trimStart()
                val parts = payload.split(',', limit = textIdx + 1)
                if (parts.size <= textIdx) continue

                val startMs = parseAssTimestamp(parts[startIdx].trim()) ?: continue
                val endMs = parseAssTimestamp(parts[endIdx].trim()) ?: continue
                val rawText = parts[textIdx]
                val cleanText = rawText
                    .replace(assOverrideTagRegex, "")
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .replace("\\h", " ")
                    .trim()
                if (cleanText.isNotEmpty() && endMs >= startMs) {
                    cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = cleanText))
                }
            }
        }
        return cues
    }

    private fun parseAssTimestamp(ts: String): Long? {
        val parts = ts.split(':')
        if (parts.size != 3) return null
        val hours = parts[0].toLongOrNull() ?: return null
        val minutes = parts[1].toLongOrNull() ?: return null
        val secParts = parts[2].split('.')
        val seconds = secParts.getOrNull(0)?.toLongOrNull() ?: return null
        val centis = secParts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0L
        return toMillis(hours, minutes, seconds, centis * 10L)
    }

    private fun normalizeMillis(raw: String): Long {
        return raw.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
    }

    private fun toMillis(h: Long, m: Long, s: Long, ms: Long): Long =
        (((h * 60L + m) * 60L) + s) * 1000L + ms
}
