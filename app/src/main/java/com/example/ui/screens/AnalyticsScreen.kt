package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioTopBar
import com.example.ui.components.statusAccentColor
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnalyticsScreen(
    viewModel: CreatorViewModel,
    onBack: (() -> Unit)? = null
) {
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val accounts by viewModel.connectedAccounts.collectAsStateWithLifecycle()
    val records by viewModel.publishingRecords.collectAsStateWithLifecycle()

    val yt = remember(accounts) { accounts.firstOrNull { it.platform == "YOUTUBE" } }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Analytics",
            subtitle = "Real API data & local app activity only",
            onBack = onBack,
            trailing = { HonestBadge("NO FAKE DATA", MintSuccess) }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HonestNoticeBanner(
                    text = "Only verified data from connected official APIs or local Room activity is shown. Unavailable external metrics are labeled \"Unavailable\" — never fabricated or zero-filled.",
                    accentColor = MintSuccess,
                    backgroundColor = MintSuccess.copy(alpha = 0.08f)
                )
            }

            // Real Local Activity
            item { SectionHeader("Recorded Local App Activity") }
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    MetricRow("Saved Drafts (Room)", summary.totalDrafts.toString())
                    MetricRow("Media Projects", summary.mediaProjects.toString())
                    MetricRow("Pending Approvals", summary.pendingApprovals.toString())
                    MetricRow("Approved Items", summary.approvedItems.toString())
                    MetricRow("Rejected Items", summary.rejectedItems.toString())
                    MetricRow("Share Intent / Uploads Logged", summary.sharedOrPublished.toString())
                }
            }

            // YouTube API Metrics (strictly honest!)
            item { SectionHeader("YouTube (smooth ff gaming / smooth_ff009)") }
            item {
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (yt?.isConnected == true) MintSuccess.copy(alpha = 0.4f) else AmberWarning.copy(alpha = 0.4f)
                ) {
                    val connected = yt?.isConnected == true
                    MetricRow("Connection Status", if (connected) "Connected (OAuth)" else "Not connected")
                    MetricRow(
                        "Subscribers",
                        if (connected && yt?.subscriberCountAvailable == true) yt.subscriberCount.toString() else "Unavailable"
                    )
                    MetricRow(
                        "Total Channel Views",
                        if (connected && yt?.viewCount != null) yt.viewCount.toString() else "Unavailable"
                    )
                    MetricRow(
                        "Published Video Count",
                        if (connected && yt?.videoCount != null) yt.videoCount.toString() else "Unavailable"
                    )
                    MetricRow("Likes / Reach / Engagement", "Unavailable (requires YouTube Analytics scope)")
                }
            }

            // Facebook Metrics (strictly honest!)
            item { SectionHeader("Facebook Personal Professional Mode") }
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = AmberWarning.copy(alpha = 0.4f)) {
                    MetricRow("Integration Mode", "Official Android Share Intent")
                    MetricRow("Views / Reach / Likes", "Unavailable (no personal-profile API)")
                    MetricRow("Engagement / Followers", "Unavailable")
                }
            }

            if (records.isNotEmpty()) {
                item { SectionHeader("Recent Recorded Activity") }
                items(records.take(12), key = { it.id }) { rec ->
                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${rec.action} • ${rec.platform}",
                                style = MaterialTheme.typography.labelLarge,
                                color = statusAccentColor(rec.status)
                            )
                            Text(fmt.format(Date(rec.recordedAt)), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Text(rec.detailMessage, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            color = if (value.startsWith("Unavailable") || value == "Not connected") AmberWarning else NeonCyan
        )
    }
}
