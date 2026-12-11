package com.example.domain.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncWatchProtocolTest {

    @Test
    fun encodeAndDecodeRoundTripPreservesAllFields() {
        val original = SyncWatchCommand(
            type = SyncWatchProtocol.CMD_SYNC,
            positionMs = 124_500L,
            isPlaying = true,
            speed = 1.25f,
            sentAtEpochMs = 1_700_000_000_000L,
            roomCode = "4821",
        )
        val encoded = SyncWatchProtocol.encode(original)
        val decoded = SyncWatchProtocol.decode(encoded)

        assertNotNull(decoded)
        assertEquals(SyncWatchProtocol.CMD_SYNC, decoded?.type)
        assertEquals(124_500L, decoded?.positionMs)
        assertEquals(true, decoded?.isPlaying)
        assertEquals(1.25f, decoded?.speed ?: 0f, 0.01f)
        assertEquals(1_700_000_000_000L, decoded?.sentAtEpochMs)
        assertEquals("4821", decoded?.roomCode)
    }

    @Test
    fun decodeRejectsMalformedInput() {
        assertNull(SyncWatchProtocol.decode(""))
        assertNull(SyncWatchProtocol.decode("SYNC|notanumber|1|100|0"))
        assertNull(SyncWatchProtocol.decode("SYNC|1000"))
    }

    @Test
    fun shouldCorrectDriftRespectsThreshold() {
        assertFalse(SyncWatchProtocol.shouldCorrectDrift(localPosMs = 10_000L, remotePosMs = 10_300L))
        assertFalse(SyncWatchProtocol.shouldCorrectDrift(localPosMs = 10_000L, remotePosMs = 10_450L))
        assertTrue(SyncWatchProtocol.shouldCorrectDrift(localPosMs = 10_000L, remotePosMs = 10_600L))
        assertTrue(SyncWatchProtocol.shouldCorrectDrift(localPosMs = 12_000L, remotePosMs = 10_000L))
    }

    @Test
    fun parseHostAddressInputSupportsIpWithOrWithoutPort() {
        assertEquals("192.168.1.42" to 8989, SyncWatchProtocol.parseHostAddressInput("192.168.1.42"))
        assertEquals("192.168.1.42" to 9123, SyncWatchProtocol.parseHostAddressInput("192.168.1.42:9123"))
        assertEquals("10.0.0.5" to 8088, SyncWatchProtocol.parseHostAddressInput("http://10.0.0.5:8088/room"))
        assertNull(SyncWatchProtocol.parseHostAddressInput(""))
        assertNull(SyncWatchProtocol.parseHostAddressInput("192.168.1.1:80"))
    }

    @Test
    fun generatePinCodeProducesFourDigitNumericString() {
        val pinA = SyncWatchProtocol.generatePinCode(0L)
        val pinB = SyncWatchProtocol.generatePinCode(-987654321L)
        assertEquals(4, pinA.length)
        assertEquals(4, pinB.length)
        assertTrue(pinA.all { it.isDigit() })
        assertTrue(pinB.all { it.isDigit() })
        assertTrue(pinA.toInt() in 1000..9999)
        assertTrue(pinB.toInt() in 1000..9999)
    }

    @Test
    fun escapeHtmlNeutralizesScriptTagsAndQuotes() {
        val raw = """<script>alert("x&y'z")</script>"""
        val escaped = SyncWatchProtocol.escapeHtml(raw)
        assertFalse(escaped.contains("<script>"))
        assertTrue(escaped.contains("&lt;script&gt;"))
        assertTrue(escaped.contains("&amp;"))
        assertTrue(escaped.contains("&quot;"))
        assertTrue(escaped.contains("&#39;"))
    }

    @Test
    fun appLanguageOptionResolvesKnownAndUnknownTags() {
        assertEquals(AppLanguageOption.TAMIL, AppLanguageOption.fromStored("ta"))
        assertEquals(AppLanguageOption.HINDI, AppLanguageOption.fromStored("HI"))
        assertEquals(AppLanguageOption.ENGLISH, AppLanguageOption.fromStored("en"))
        assertEquals(AppLanguageOption.SYSTEM, AppLanguageOption.fromStored(""))
        assertEquals(AppLanguageOption.SYSTEM, AppLanguageOption.fromStored("unknown"))
    }

    @Test
    fun openSourceLicencesIncludeShadersAndAndroidX() {
        assertTrue(ClearPlayLicences.all.size >= 4)
        assertTrue(ClearPlayLicences.all.any { it.licenceName.contains("MIT", ignoreCase = true) })
        assertTrue(ClearPlayLicences.all.any { it.licenceName.contains("Apache", ignoreCase = true) })
    }
}
