package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read clearplay app name and tagline from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ClearPlay", context.getString(R.string.app_name))
        assertEquals("Every video, sharper.", context.getString(R.string.app_tagline))
    }

    @Test
    fun `format utils formats durations and file sizes accurately`() {
        assertEquals("1:05:09", FormatUtils.formatDuration((3600L + 300L + 9L) * 1000L))
        assertEquals("4:32", FormatUtils.formatDuration((4L * 60L + 32L) * 1000L))
        assertEquals("1.50 GB", FormatUtils.formatFileSize((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("12.5 Mbps", FormatUtils.formatBitrate(12_500_000L))
    }
}
