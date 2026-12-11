package com.example.domain.series

import com.example.domain.model.MediaItem
import com.example.domain.model.MediaType
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.SeriesGroup

data class ParsedEpisodeInfo(
    val seriesTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val episodeTitle: String,
)

/**
 * Pure-Kotlin series detector that parses TV/Anime/Web episode naming conventions
 * (S01E02, 1x02, Season 2 Episode 3, Episode 04, [Group] Show - 05, folder-assisted).
 */
object SeriesDetector {

    private val seasonEpisodeRegex = Regex(
        pattern = """(?i)^(.*?)[.\s_\-\(\[]*S(\d{1,2})[.\s_\-]*E(\d{1,3})(?:[.\s_\-]*E\d{1,3})?(.*)$""",
    )

    private val xNotationRegex = Regex(
        pattern = """(?i)^(.*?)[.\s_\-\(\[]+(\d{1,2})x(\d{1,3})(.*)$""",
    )

    private val seasonWordRegex = Regex(
        pattern = """(?i)^(.*?)[.\s_\-]*Season[.\s_\-]*(\d{1,2})[.\s_\-]*(?:Episode|Ep\.?)[.\s_\-]*(\d{1,3})(.*)$""",
    )

    private val episodeOnlyRegex = Regex(
        pattern = """(?i)^(.*?)[.\s_\-]+(?:Episode|Ep\.?)[.\s_\-]*(\d{1,3})(.*)$""",
    )

    private val animeDashRegex = Regex(
        pattern = """^(?:\[[^\]]+\]\s*)?(.+?)\s+-\s+(\d{1,3})(?:\s*v\d)?(?:\s*[\[\(].*)?$""",
    )

    private val folderSeasonRegex = Regex(
        pattern = """(?i)^(?:Season|S)[.\s_\-]*(\d{1,2})$""",
    )

    private val leadingEpisodeNumberRegex = Regex(
        pattern = """^(\d{1,3})[.\s_\-]+(.*)$""",
    )

    private val releaseTagsRegex = Regex(
        pattern = """(?i)\b(2160p|1440p|1080p|720p|480p|4k|uhd|hdr10\+?|hdr|dv|dolby\.?vision|x264|x265|h\.?264|h\.?265|hevc|av1|vp9|10bit|8bit|web-?dl|webrip|bluray|bdrip|remux|aac|ac3|eac3|ddp5\.?1|dts|flac|opus|dual[.\s]?audio|multi|proper|repack)\b.*$""",
    )

    private val leadingBracketGroupRegex = Regex("""^\[[^\]]+\]\s*""")
    private val trailingBracketGroupRegex = Regex("""\s*[\[\(][^\]\)]*[\]\)]\s*$""")

    fun parseEpisode(fileName: String, folderName: String = "", folderPath: String = ""): ParsedEpisodeInfo? {
        val baseName = fileName.substringBeforeLast('.').trim()
        if (baseName.isBlank()) return null

        // 1. S01E02 / S1.E2 / S01_E02
        seasonEpisodeRegex.matchEntire(baseName)?.let { m ->
            val rawShow = m.groupValues[1]
            val season = m.groupValues[2].toIntOrNull() ?: return@let
            val episode = m.groupValues[3].toIntOrNull() ?: return@let
            val rawEpTitle = m.groupValues[4]
            val showTitle = resolveShowTitle(rawShow, folderName, folderPath)
            if (showTitle.isNotBlank()) {
                return ParsedEpisodeInfo(
                    seriesTitle = showTitle,
                    seasonNumber = season,
                    episodeNumber = episode,
                    episodeTitle = cleanTitle(rawEpTitle),
                )
            }
        }

        // 2. 1x02 / 01x02
        xNotationRegex.matchEntire(baseName)?.let { m ->
            val rawShow = m.groupValues[1]
            val season = m.groupValues[2].toIntOrNull() ?: return@let
            val episode = m.groupValues[3].toIntOrNull() ?: return@let
            val rawEpTitle = m.groupValues[4]
            val showTitle = resolveShowTitle(rawShow, folderName, folderPath)
            if (showTitle.isNotBlank() && season in 1..50 && episode in 1..999) {
                return ParsedEpisodeInfo(
                    seriesTitle = showTitle,
                    seasonNumber = season,
                    episodeNumber = episode,
                    episodeTitle = cleanTitle(rawEpTitle),
                )
            }
        }

        // 3. Season 2 Episode 05
        seasonWordRegex.matchEntire(baseName)?.let { m ->
            val rawShow = m.groupValues[1]
            val season = m.groupValues[2].toIntOrNull() ?: return@let
            val episode = m.groupValues[3].toIntOrNull() ?: return@let
            val rawEpTitle = m.groupValues[4]
            val showTitle = resolveShowTitle(rawShow, folderName, folderPath)
            if (showTitle.isNotBlank()) {
                return ParsedEpisodeInfo(
                    seriesTitle = showTitle,
                    seasonNumber = season,
                    episodeNumber = episode,
                    episodeTitle = cleanTitle(rawEpTitle),
                )
            }
        }

        // 4. Show Name - Episode 3 / Ep 03
        episodeOnlyRegex.matchEntire(baseName)?.let { m ->
            val rawShow = m.groupValues[1]
            val episode = m.groupValues[2].toIntOrNull() ?: return@let
            val rawEpTitle = m.groupValues[3]
            val inferredSeason = inferSeasonFromFolder(folderName, folderPath) ?: 1
            val showTitle = resolveShowTitle(rawShow, folderName, folderPath)
            if (showTitle.isNotBlank()) {
                return ParsedEpisodeInfo(
                    seriesTitle = showTitle,
                    seasonNumber = inferredSeason,
                    episodeNumber = episode,
                    episodeTitle = cleanTitle(rawEpTitle),
                )
            }
        }

        // 5. Anime dash style: [SubGroup] Show Name - 04 [1080p]
        animeDashRegex.matchEntire(baseName)?.let { m ->
            val rawShow = m.groupValues[1]
            val episode = m.groupValues[2].toIntOrNull() ?: return@let
            val cleanedShow = cleanTitle(rawShow)
            // Exclude year-like numbers (e.g. Movie - 2024)
            if (cleanedShow.isNotBlank() && episode in 1..999 && episode !in 1900..2100) {
                val inferredSeason = inferSeasonFromFolder(folderName, folderPath) ?: 1
                return ParsedEpisodeInfo(
                    seriesTitle = cleanedShow,
                    seasonNumber = inferredSeason,
                    episodeNumber = episode,
                    episodeTitle = "",
                )
            }
        }

        // 6. Folder-assisted: e.g. "Breaking Bad/Season 1/01 Pilot.mkv"
        val folderSeason = inferSeasonFromFolder(folderName, folderPath)
        if (folderSeason != null) {
            leadingEpisodeNumberRegex.matchEntire(baseName)?.let { m ->
                val episode = m.groupValues[1].toIntOrNull() ?: return@let
                val rawEpTitle = m.groupValues[2]
                val showTitle = extractParentShowFromPath(folderPath, folderName)
                if (showTitle.isNotBlank() && episode in 1..999) {
                    return ParsedEpisodeInfo(
                        seriesTitle = showTitle,
                        seasonNumber = folderSeason,
                        episodeNumber = episode,
                        episodeTitle = cleanTitle(rawEpTitle),
                    )
                }
            }
        }

        return null
    }

    fun groupSeries(items: List<MediaItem>): List<SeriesGroup> {
        val episodesBySeriesKey = linkedMapOf<String, MutableList<SeriesEpisode>>()
        val canonicalTitles = mutableMapOf<String, String>()

        items.filter { it.mediaType == MediaType.VIDEO }.forEach { item ->
            val parsed = parseEpisode(
                fileName = item.fileName.ifBlank { item.title },
                folderName = item.folderName,
                folderPath = item.folderPath,
            ) ?: return@forEach

            val key = parsed.seriesTitle.lowercase().replace(Regex("[^a-z0-9]"), "")
            if (key.isBlank()) return@forEach

            canonicalTitles.putIfAbsent(key, parsed.seriesTitle)
            val ep = SeriesEpisode(
                mediaItem = item,
                seriesTitle = canonicalTitles.getValue(key),
                seasonNumber = parsed.seasonNumber,
                episodeNumber = parsed.episodeNumber,
                episodeTitle = parsed.episodeTitle,
            )
            episodesBySeriesKey.getOrPut(key) { mutableListOf() }.add(ep)
        }

        return episodesBySeriesKey.map { (key, episodes) ->
            val sortedEpisodes = episodes.sortedWith(
                compareBy<SeriesEpisode> { it.seasonNumber }
                    .thenBy { it.episodeNumber }
                    .thenBy { it.mediaItem.fileName },
            )
            val seasonsMap = sortedEpisodes.groupBy { it.seasonNumber }
                .toSortedMap()

            val watchedCount = sortedEpisodes.count { it.mediaItem.watchedFraction >= 0.90f }
            val continueEp = sortedEpisodes
                .filter { it.mediaItem.isInProgress }
                .maxByOrNull { it.mediaItem.lastPlayedAtMs }
                ?: sortedEpisodes.firstOrNull { it.mediaItem.watchedFraction < 0.90f }
                ?: sortedEpisodes.firstOrNull()

            SeriesGroup(
                id = key,
                title = canonicalTitles.getValue(key),
                seasons = seasonsMap,
                posterUriString = sortedEpisodes.firstOrNull()?.mediaItem?.uriString,
                totalEpisodes = sortedEpisodes.size,
                watchedEpisodes = watchedCount,
                continueEpisode = continueEp,
            )
        }.sortedBy { it.title.lowercase() }
    }

    private fun resolveShowTitle(rawShow: String, folderName: String, folderPath: String): String {
        val fromFile = cleanTitle(rawShow)
        if (fromFile.isNotBlank()) return fromFile
        return extractParentShowFromPath(folderPath, folderName)
    }

    private fun inferSeasonFromFolder(folderName: String, folderPath: String): Int? {
        folderSeasonRegex.matchEntire(folderName.trim())?.let {
            return it.groupValues[1].toIntOrNull()
        }
        val segments = folderPath.split('/').filter { it.isNotBlank() }
        for (segment in segments.asReversed()) {
            folderSeasonRegex.matchEntire(segment.trim())?.let {
                return it.groupValues[1].toIntOrNull()
            }
        }
        return null
    }

    private fun extractParentShowFromPath(folderPath: String, folderName: String): String {
        val segments = folderPath.split('/').filter { it.isNotBlank() }
        if (segments.isNotEmpty()) {
            val last = segments.last()
            if (folderSeasonRegex.matches(last.trim()) && segments.size >= 2) {
                return cleanTitle(segments[segments.size - 2])
            }
            if (!isGenericMediaFolder(last)) {
                return cleanTitle(last)
            }
        }
        return if (!isGenericMediaFolder(folderName) && !folderSeasonRegex.matches(folderName.trim())) {
            cleanTitle(folderName)
        } else {
            ""
        }
    }

    private fun isGenericMediaFolder(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower in setOf("movies", "videos", "download", "downloads", "dcim", "camera", "whatsapp video", "telegram", "0", "emulated", "storage")
    }

    internal fun cleanTitle(raw: String): String {
        var s = raw
            .replace(leadingBracketGroupRegex, "")
            .replace(releaseTagsRegex, "")
            .replace(trailingBracketGroupRegex, "")
            .replace('.', ' ')
            .replace('_', ' ')
            .trim()
            .trim('-', ' ', '(', ')', '[', ']')
        s = s.replace(Regex("""\s{2,}"""), " ")
        return s.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.all { it.isUpperCase() } && word.length <= 4) {
                    word
                } else {
                    word.replaceFirstChar { ch -> ch.titlecase() }
                }
            }
    }
}
