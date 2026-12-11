package com.example.domain.series

import com.example.domain.model.MediaItem
import com.example.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesDetectorTest {

    @Test
    fun `detects standard S01E02 with release tags`() {
        val parsed = SeriesDetector.parseEpisode("Severance.S01E02.Half.Loop.1080p.WEB-DL.x265.mkv")
        assertNotNull(parsed)
        assertEquals("Severance", parsed!!.seriesTitle)
        assertEquals(1, parsed.seasonNumber)
        assertEquals(2, parsed.episodeNumber)
        assertEquals("Half Loop", parsed.episodeTitle)
    }

    @Test
    fun `detects 1x02 notation`() {
        val parsed = SeriesDetector.parseEpisode("The Bear 2x07 Forks.mp4")
        assertNotNull(parsed)
        assertEquals("The Bear", parsed!!.seriesTitle)
        assertEquals(2, parsed.seasonNumber)
        assertEquals(7, parsed.episodeNumber)
        assertEquals("Forks", parsed.episodeTitle)
    }

    @Test
    fun `detects Episode N notation`() {
        val parsed = SeriesDetector.parseEpisode("Planet Earth - Episode 3 Deep Ocean.mkv")
        assertNotNull(parsed)
        assertEquals("Planet Earth", parsed!!.seriesTitle)
        assertEquals(1, parsed.seasonNumber)
        assertEquals(3, parsed.episodeNumber)
        assertEquals("Deep Ocean", parsed.episodeTitle)
    }

    @Test
    fun `detects anime subgroup dash style`() {
        val parsed = SeriesDetector.parseEpisode("[SubsPlease] Frieren - 04 [1080p].mkv")
        assertNotNull(parsed)
        assertEquals("Frieren", parsed!!.seriesTitle)
        assertEquals(1, parsed.seasonNumber)
        assertEquals(4, parsed.episodeNumber)
    }

    @Test
    fun `detects folder assisted season and leading number`() {
        val parsed = SeriesDetector.parseEpisode(
            fileName = "01 Pilot.mkv",
            folderName = "Season 2",
            folderPath = "Movies/Dark/Season 2",
        )
        assertNotNull(parsed)
        assertEquals("Dark", parsed!!.seriesTitle)
        assertEquals(2, parsed.seasonNumber)
        assertEquals(1, parsed.episodeNumber)
        assertEquals("Pilot", parsed.episodeTitle)
    }

    @Test
    fun `does not misclassify standalone movie with year`() {
        val parsed = SeriesDetector.parseEpisode("Interstellar.2014.2160p.UHD.BluRay.HEVC.mkv")
        assertNull(parsed)
    }

    @Test
    fun `groups episodes by series and season and selects continue episode`() {
        val ep1 = sampleVideo("1", "Andor.S01E01.Kassa.mkv", durationMs = 2_400_000L, lastPosMs = 2_350_000L)
        val ep2 = sampleVideo("2", "Andor.S01E02.That.Would.Be.Me.mkv", durationMs = 2_400_000L, lastPosMs = 900_000L, lastPlayedAt = 5000L)
        val ep3 = sampleVideo("3", "Andor.S01E03.Reckoning.mkv", durationMs = 2_400_000L, lastPosMs = 0L)
        val movie = sampleVideo("4", "Dune.Part.Two.2024.4K.mkv", durationMs = 9_900_000L)

        val groups = SeriesDetector.groupSeries(listOf(ep3, ep1, movie, ep2))
        assertEquals(1, groups.size)
        val andor = groups.first()
        assertEquals("Andor", andor.title)
        assertEquals(3, andor.totalEpisodes)
        assertEquals(1, andor.watchedEpisodes)
        assertEquals(listOf(1, 2, 3), andor.seasons[1]?.map { it.episodeNumber })
        assertEquals(2, andor.continueEpisode?.episodeNumber)
    }

    private fun sampleVideo(
        id: String,
        fileName: String,
        durationMs: Long,
        lastPosMs: Long = 0L,
        lastPlayedAt: Long = 0L,
    ): MediaItem = MediaItem(
        id = id,
        uriString = "content://media/video/$id",
        title = fileName.substringBeforeLast('.'),
        fileName = fileName,
        folderName = "Shows",
        folderPath = "Movies/Shows",
        durationMs = durationMs,
        sizeBytes = 500_000_000L,
        mediaType = MediaType.VIDEO,
        lastPositionMs = lastPosMs,
        lastPlayedAtMs = lastPlayedAt,
    )
}
