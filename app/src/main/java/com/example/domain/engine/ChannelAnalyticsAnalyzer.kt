package com.example.domain.engine

import com.example.data.local.entities.ConnectedAccount
import com.example.domain.model.PlatformInsightReport
import com.example.domain.model.RecentMediaStat
import java.util.Locale

/**
 * Generates honest, real-data-only analytics insights and suggestions.
 * Never fabricates follower counts, views, engagement rates, or trends.
 */
object ChannelAnalyticsAnalyzer {

    fun buildReport(
        account: ConnectedAccount?,
        platform: String,
        recentMedia: List<RecentMediaStat>,
        secondaryNote: String? = null
    ): PlatformInsightReport {
        val connected = account?.isConnected == true
        val title = account?.accountDisplayName ?: when (platform) {
            "YOUTUBE" -> "YouTube Channel"
            "FACEBOOK_PAGE" -> "Facebook Page"
            "INSTAGRAM" -> "Instagram Professional"
            else -> "Facebook Profile"
        }

        if (!connected) {
            return PlatformInsightReport(
                platform = platform,
                accountTitle = title,
                isConnected = false,
                primaryMetricLabel = if (platform == "YOUTUBE") "Subscribers" else "Followers",
                primaryMetricValue = null,
                secondaryMetricLabel = if (platform == "YOUTUBE") "Total Views" else "Reach / Media",
                secondaryMetricValue = null,
                contentCountLabel = "Posts / Videos",
                contentCount = null,
                engagementRateLabel = "Unavailable",
                bestContentTitle = null,
                bestContentViews = null,
                trendSummary = "Connect the official API to load real performance trends.",
                suggestions = listOf(
                    "Connect your account in Account Manager to sync real metrics.",
                    "No numbers are simulated or scraped."
                ),
                recommendedSchedule = "Unavailable until real posting history is synced.",
                recentMedia = emptyList(),
                honestyNote = secondaryNote ?: "Unavailable — Connect official API."
            )
        }

        val bestItem = recentMedia.maxByOrNull { item ->
            item.views ?: ((item.likes ?: 0L) + (item.comments ?: 0L))
        }

        val totalLikes = recentMedia.mapNotNull { it.likes }.sum()
        val totalComments = recentMedia.mapNotNull { it.comments }.sum()
        val totalViews = recentMedia.mapNotNull { it.views }.sum()
        val hasViews = recentMedia.any { it.views != null }
        val hasInteractions = recentMedia.any { it.likes != null || it.comments != null }

        val engagementRate = when {
            hasViews && totalViews > 0L -> {
                val pct = ((totalLikes + totalComments).toDouble() / totalViews.toDouble()) * 100.0
                String.format(Locale.US, "%.2f%% (likes+comments / views)", pct)
            }
            hasInteractions && account.subscriberCount != null && account.subscriberCount > 0L -> {
                val avg = (totalLikes + totalComments).toDouble() / recentMedia.size.coerceAtLeast(1)
                val pct = (avg / account.subscriberCount.toDouble()) * 100.0
                String.format(Locale.US, "%.2f%% avg interaction/follower", pct)
            }
            else -> "Unavailable on current API fields"
        }

        val trend = when {
            recentMedia.size >= 4 && hasViews -> {
                val half = recentMedia.size / 2
                val newerAvg = recentMedia.take(half).mapNotNull { it.views }.average()
                val olderAvg = recentMedia.drop(half).mapNotNull { it.views }.average()
                when {
                    olderAvg <= 0.0 -> "Not enough historical baseline views yet."
                    newerAvg >= olderAvg * 1.15 -> "Upward recent view trend vs older uploads (+${String.format(Locale.US, "%.0f", ((newerAvg - olderAvg) / olderAvg) * 100)}%)."
                    newerAvg <= olderAvg * 0.85 -> "Recent views dipped vs older uploads (${String.format(Locale.US, "%.0f", ((newerAvg - olderAvg) / olderAvg) * 100)}%)."
                    else -> "Steady recent view performance across last ${recentMedia.size} videos."
                }
            }
            recentMedia.isNotEmpty() -> "Loaded ${recentMedia.size} recent item(s) from official API."
            else -> "Account connected — no recent media returned yet."
        }

        val suggestions = buildList {
            if (bestItem != null) {
                add("Double down on topics similar to \"${bestItem.title.take(40)}\", your top recent performer.")
            }
            if (recentMedia.size < 3) {
                add("Publish at least 3–4 short clips to unlock clearer performance trend comparisons.")
            } else {
                add("Keep a crisp 3-second hook and matched thumbnail for every upload.")
            }
            if (hasInteractions && totalComments < totalLikes / 20 && totalLikes > 20) {
                add("Comments are light relative to likes — end captions with a direct question.")
            }
            add("Always preview and approve platform-specific captions before publishing.")
        }

        val schedule = if (recentMedia.size >= 3) {
            "Based on ${recentMedia.size} synced items: maintain a consistent 3–4x weekly cadence (test 6:30 PM – 8:30 PM IST for regional Shorts/Reels)."
        } else {
            "Start with 3 posts per week (e.g., Tue/Thu/Sun evening) and re-analyze once 5+ posts sync."
        }

        return PlatformInsightReport(
            platform = platform,
            accountTitle = title,
            isConnected = true,
            primaryMetricLabel = if (platform == "YOUTUBE") "Subscribers" else "Followers",
            primaryMetricValue = account.subscriberCount,
            secondaryMetricLabel = if (platform == "YOUTUBE") "Total Views" else "Interactions (Recent)",
            secondaryMetricValue = if (platform == "YOUTUBE") account.viewCount else (totalLikes + totalComments).takeIf { hasInteractions },
            contentCountLabel = if (platform == "YOUTUBE") "Videos" else "Recent Media",
            contentCount = account.videoCount ?: recentMedia.size.toLong().takeIf { recentMedia.isNotEmpty() },
            engagementRateLabel = engagementRate,
            bestContentTitle = bestItem?.title,
            bestContentViews = bestItem?.views ?: bestItem?.likes,
            trendSummary = trend,
            suggestions = suggestions,
            recommendedSchedule = schedule,
            recentMedia = recentMedia,
            honestyNote = secondaryNote ?: "Real metrics from official platform API."
        )
    }
}
