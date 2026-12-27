package com.example

import com.example.data.local.entities.ConnectedAccount
import com.example.domain.engine.ChannelAnalyticsAnalyzer
import com.example.domain.model.RecentMediaStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelAnalyticsAnalyzerTest {

    @Test
    fun disconnectedAccountNeverFabricatesMetrics() {
        val report = ChannelAnalyticsAnalyzer.buildReport(
            account = ConnectedAccount(
                platform = "YOUTUBE",
                accountDisplayName = "smooth ff gaming",
                handleOrMode = "smooth_ff009",
                isConnected = false
            ),
            platform = "YOUTUBE",
            recentMedia = emptyList()
        )
        assertFalse(report.isConnected)
        assertNull(report.primaryMetricValue)
        assertNull(report.secondaryMetricValue)
        assertEquals("Unavailable", report.engagementRateLabel)
    }

    @Test
    fun connectedAccountComputesRealEngagementAndTopVideo() {
        val recent = listOf(
            RecentMediaStat("1", "YOUTUBE", "Clutch Round", "2026-01-01", views = 1000, likes = 80, comments = 20),
            RecentMediaStat("2", "YOUTUBE", "Comedy Skit", "2026-01-05", views = 2500, likes = 200, comments = 50),
            RecentMediaStat("3", "YOUTUBE", "Quick Tip", "2026-01-10", views = 800, likes = 40, comments = 10),
            RecentMediaStat("4", "YOUTUBE", "Bihu Special", "2026-01-15", views = 900, likes = 50, comments = 10)
        )
        val report = ChannelAnalyticsAnalyzer.buildReport(
            account = ConnectedAccount(
                platform = "YOUTUBE",
                accountDisplayName = "smooth ff gaming",
                handleOrMode = "smooth_ff009",
                isConnected = true,
                subscriberCount = 5000,
                viewCount = 50000,
                videoCount = 24
            ),
            platform = "YOUTUBE",
            recentMedia = recent
        )
        assertTrue(report.isConnected)
        assertEquals("Comedy Skit", report.bestContentTitle)
        assertEquals(2500L, report.bestContentViews)
        assertTrue(report.engagementRateLabel.contains("%"))
    }
}
