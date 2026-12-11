package com.example.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun `formats durations for minutes and hours`() {
        assertEquals("0:00", FormatUtils.formatDuration(0L))
        assertEquals("4:32", FormatUtils.formatDuration((4L * 60L + 32L) * 1000L))
        assertEquals("1:05:09", FormatUtils.formatDuration((3600L + 300L + 9L) * 1000L))
    }

    @Test
    fun `formats file sizes and bitrates cleanly`() {
        assertEquals("0 B", FormatUtils.formatFileSize(0L))
        assertEquals("512 KB", FormatUtils.formatFileSize(512L * 1024L))
        assertEquals("1.50 GB", FormatUtils.formatFileSize((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("12.5 Mbps", FormatUtils.formatBitrate(12_500_000L))
        assertEquals("320 kbps", FormatUtils.formatBitrate(320_000L))
    }
}
