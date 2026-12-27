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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.MediaType
import com.example.domain.model.TargetPlatform
import com.example.platform.FacebookGraphClient
import com.example.platform.FacebookShareHelper
import com.example.ui.CreatorViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

@Composable
fun FacebookStudioScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val context = LocalContext.current
    val approvals by viewModel.approvals.collectAsStateWithLifecycle()
    val accounts by viewModel.connectedAccounts.collectAsStateWithLifecycle()
    val pages by viewModel.facebookPages.collectAsStateWithLifecycle()
    val recentPosts by viewModel.facebookRecentPosts.collectAsStateWithLifecycle()
    val insightNote by viewModel.facebookInsightNote.collectAsStateWithLifecycle()

    val pageAccount = accounts.firstOrNull { it.platform == "FACEBOOK_PAGE" }
    val approvedItems = remember(approvals) {
        approvals.filter {
            it.status == ApprovalStatus.APPROVED.name || it.status == ApprovalStatus.SHARED.name
        }
    }
    val fbInstalled = remember(context) { FacebookShareHelper.isFacebookInstalled(context) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Pages API, 1 = Personal Profile Share Intent
    var metaAppId by remember(pageAccount?.oauthClientId) {
        mutableStateOf(pageAccount?.oauthClientId.orEmpty())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Facebook Studio",
            subtitle = if (selectedTab == 0) "Facebook Pages (Meta Graph API)" else "Personal Profile (Share Intent)",
            onBack = onBack,
            trailing = {
                if (selectedTab == 0 && pageAccount?.isConnected == true) {
                    IconButton(onClick = { viewModel.refreshFacebookPageInsights() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Page insights", tint = NeonCyan)
                    }
                } else {
                    HonestBadge(
                        if (fbInstalled) "FB APP FOUND" else "SHARE CHOOSER",
                        if (fbInstalled) MintSuccess else AmberWarning
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Facebook Pages API") },
                        modifier = Modifier.testTag("fb_tab_pages")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Personal Profile") },
                        modifier = Modifier.testTag("fb_tab_profile")
                    )
                }
            }

            item {
                HonestNoticeBanner(
                    text = stringResource(R.string.facebook_disclaimer),
                    accentColor = NeonCyan,
                    backgroundColor = NeonCyan.copy(alpha = 0.08f)
                )
            }

            if (selectedTab == 0) {
                item {
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pageAccount?.accountDisplayName ?: "Facebook Page",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = pageAccount?.handleOrMode ?: "Meta Graph API v21.0",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            HonestBadge(
                                text = if (pageAccount?.isConnected == true) "Connected" else "Setup Needed",
                                accentColor = if (pageAccount?.isConnected == true) MintSuccess else AmberWarning
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = insightNote ?: pageAccount?.statusMessage ?: "Requires Meta App ID and App Review permissions for production publishing.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = metaAppId,
                            onValueChange = { metaAppId = it },
                            label = { Text("Meta App ID (for Facebook Pages)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("fb_meta_app_id_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Redirect URI: ${FacebookGraphClient.REDIRECT_URI}\nScopes: ${FacebookGraphClient.SCOPES}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.saveMetaAppId(metaAppId) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Save App ID") }
                            NeonPrimaryButton(
                                text = "Connect Meta",
                                icon = Icons.Filled.OpenInBrowser,
                                onClick = {
                                    viewModel.facebookGraphClient.buildAuthorizationIntent()
                                        .onSuccess { context.startActivity(it) }
                                        .onFailure { viewModel.showMessage(it.message ?: "Configure Meta App ID first.") }
                                },
                                modifier = Modifier.weight(1f).testTag("fb_oauth_btn")
                            )
                        }
                        if (pageAccount?.isConnected == true) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Followers: ${pageAccount.subscriberCount ?: "Unavailable"}", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                                Text("Impressions: ${pageAccount.viewCount ?: "Unavailable"}", style = MaterialTheme.typography.labelLarge, color = NeonViolet)
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.disconnectFacebookPage() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Delete, null, tint = CoralError)
                                Spacer(Modifier.width(6.dp))
                                Text("Disconnect Page & Erase Tokens", color = CoralError)
                            }
                        }
                    }
                }

                if (pages.size > 1) {
                    item {
                        NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Select Managed Page", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            pages.forEach { page ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${page.name} (${page.category})", color = TextSecondary, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { viewModel.selectFacebookPage(page) }) {
                                        Text("Use")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    HonestNoticeBanner(
                        text = "Direct Page publishing requires Meta App Review for pages_manage_posts & read_insights (unless posting as an App Admin/Developer/Tester). Never assumes published unless Graph API returns a post ID.",
                        accentColor = AmberWarning,
                        backgroundColor = AmberWarning.copy(alpha = 0.08f)
                    )
                }

                val pageQueue = approvedItems.filter {
                    it.platform == TargetPlatform.FACEBOOK_PAGE.name ||
                        it.platform == TargetPlatform.FACEBOOK.name ||
                        it.platform == TargetPlatform.ALL_PLATFORMS.name ||
                        it.platform == TargetPlatform.BOTH.name
                }
                if (pageQueue.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.CloudUpload,
                            title = "No Approved Page Posts",
                            message = "Approve a post or video inside Approval Center to publish to your Facebook Page.",
                            actionLabel = "Open Approval Center",
                            onAction = onOpenApprovalCenter
                        )
                    }
                } else {
                    items(pageQueue, key = { "page_${it.id}" }) { item ->
                        NeonGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonViolet.copy(alpha = 0.4f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(item.caption.take(160), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NeonPrimaryButton(
                                    text = "Publish to Page",
                                    icon = Icons.Filled.CloudUpload,
                                    enabled = pageAccount?.isConnected == true && item.status == ApprovalStatus.APPROVED.name,
                                    onClick = { viewModel.publishApprovedToFacebookPage(item) },
                                    modifier = Modifier.weight(1f).testTag("fb_page_publish_${item.id}")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val mType = runCatching { MediaType.valueOf(item.mediaType) }.getOrDefault(MediaType.TEXT)
                                        viewModel.shareToFacebook(
                                            captionAndHashtags = "${item.title}\n\n${item.caption}\n\n${item.hashtags}",
                                            mediaUriOrPath = item.mediaUri,
                                            mediaType = mType,
                                            approvalItemId = item.id
                                        )
                                    },
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Icon(Icons.Filled.Share, null, tint = NeonCyan)
                                }
                            }
                        }
                    }
                }

                if (recentPosts.isNotEmpty()) {
                    item {
                        Text("Recent Page Posts", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    items(recentPosts, key = { it.id }) { post ->
                        NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(post.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "${post.publishedAt} • Shares: ${post.comments ?: "Unavailable"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                item {
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Personal Profile Compliance Guarantee", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• Official Android ACTION_SEND Share Intent only\n• Zero scraping or unsupported endpoints\n• Zero Accessibility UI automation\n• You always confirm the final Share tap inside Facebook",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                if (approvedItems.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Share,
                            title = "No Approved Posts Ready",
                            message = "Approve a photo, video, or caption inside the Approval Center before sharing to Facebook Personal Professional Mode.",
                            actionLabel = "Open Approval Center",
                            onAction = onOpenApprovalCenter
                        )
                    }
                } else {
                    items(approvedItems, key = { "prof_${it.id}" }) { item ->
                        NeonGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan.copy(alpha = 0.4f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                HonestBadge(item.mediaType, NeonCyan)
                                HonestBadge(item.status, MintSuccess)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(item.caption, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            if (item.hashtags.isNotBlank()) {
                                Text(item.hashtags, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                            }
                            Spacer(Modifier.height(10.dp))
                            val fullText = "${item.title}\n\n${item.caption}\n\n${item.hashtags}"
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        FacebookShareHelper.copyCaptionToClipboard(context, fullText)
                                        viewModel.showMessage("Caption copied to clipboard.")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy Text")
                                }
                                NeonPrimaryButton(
                                    text = "Share via Facebook",
                                    icon = Icons.Filled.Share,
                                    onClick = {
                                        val mType = runCatching { MediaType.valueOf(item.mediaType) }
                                            .getOrDefault(MediaType.TEXT)
                                        viewModel.shareToFacebook(
                                            captionAndHashtags = fullText,
                                            mediaUriOrPath = item.mediaUri,
                                            mediaType = mType,
                                            approvalItemId = item.id
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("fb_share_btn_${item.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
