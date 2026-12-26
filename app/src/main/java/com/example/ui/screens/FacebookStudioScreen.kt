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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.MediaType
import com.example.platform.FacebookShareHelper
import com.example.ui.CreatorViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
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
    val approvedItems = remember(approvals) {
        approvals.filter {
            it.status == ApprovalStatus.APPROVED.name || it.status == ApprovalStatus.SHARED.name
        }
    }
    val fbInstalled = remember(context) { FacebookShareHelper.isFacebookInstalled(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Facebook Studio",
            subtitle = "Personal Professional Mode",
            onBack = onBack,
            trailing = {
                HonestBadge(
                    if (fbInstalled) "FB APP FOUND" else "SHARE CHOOSER",
                    if (fbInstalled) MintSuccess else AmberWarning
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HonestNoticeBanner(
                    text = stringResource(R.string.facebook_disclaimer),
                    accentColor = NeonCyan,
                    backgroundColor = NeonCyan.copy(alpha = 0.08f)
                )
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Compliance Guarantee", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
                items(approvedItems, key = { it.id }) { item ->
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
