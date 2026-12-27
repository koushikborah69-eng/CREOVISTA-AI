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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.MediaType
import com.example.domain.model.TargetPlatform
import com.example.platform.InstagramGraphClient
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

@Composable
fun InstagramStudioScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val context = LocalContext.current
    val accounts by viewModel.connectedAccounts.collectAsStateWithLifecycle()
    val approvals by viewModel.approvals.collectAsStateWithLifecycle()
    val recentMedia by viewModel.instagramRecentMedia.collectAsStateWithLifecycle()
    val insightNote by viewModel.instagramInsightNote.collectAsStateWithLifecycle()

    val igAccount = accounts.firstOrNull { it.platform == "INSTAGRAM" }
    val approvedIg = approvals.filter {
        (it.platform == TargetPlatform.INSTAGRAM.name ||
            it.platform == TargetPlatform.ALL_PLATFORMS.name) &&
            it.status == ApprovalStatus.APPROVED.name
    }

    var appIdInput by remember(igAccount?.oauthClientId) {
        mutableStateOf(igAccount?.oauthClientId.orEmpty())
    }
    var userTokenInput by remember { mutableStateOf("") }
    var hostedUrlInput by remember { mutableStateOf("") }
    var isReelHosted by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Instagram Studio",
            subtitle = "Professional Creator & Business",
            onBack = onBack,
            trailing = {
                if (igAccount?.isConnected == true) {
                    IconButton(onClick = { viewModel.refreshInstagramProfile() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Instagram profile", tint = NeonCyan)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HonestNoticeBanner(
                    text = stringResource(R.string.instagram_disclaimer),
                    accentColor = CyberMagenta,
                    backgroundColor = CyberMagenta.copy(alpha = 0.08f)
                )
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = igAccount?.accountDisplayName ?: "Instagram Professional",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = igAccount?.accountType?.ifBlank { "Creator / Business" } ?: "Creator / Business",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        HonestBadge(
                            text = if (igAccount?.isConnected == true) "Connected" else "Not Connected",
                            accentColor = if (igAccount?.isConnected == true) MintSuccess else AmberWarning
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = insightNote ?: igAccount?.statusMessage ?: "Official Instagram Login API ready.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    if (igAccount?.isConnected == true) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatPill("Followers", igAccount.subscriberCount?.toString() ?: "Unavailable", Modifier.weight(1f))
                            StatPill("Media", igAccount.videoCount?.toString() ?: "Unavailable", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.disconnectInstagram() },
                            modifier = Modifier.fillMaxWidth().testTag("ig_disconnect_btn")
                        ) {
                            Icon(Icons.Filled.Delete, null, tint = CoralError)
                            Spacer(Modifier.width(6.dp))
                            Text("Disconnect & Erase Token", color = CoralError)
                        }
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Instagram Login API Setup", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Uses Instagram Login (no linked Facebook Page required). Redirect URI: ${InstagramGraphClient.REDIRECT_URI}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = appIdInput,
                        onValueChange = { appIdInput = it },
                        label = { Text("Instagram App ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ig_app_id_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.saveInstagramAppId(appIdInput) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save App ID")
                        }
                        NeonPrimaryButton(
                            text = "OAuth Login",
                            icon = Icons.Filled.OpenInBrowser,
                            onClick = {
                                viewModel.instagramGraphClient.buildAuthorizationIntent()
                                    .onSuccess { context.startActivity(it) }
                                    .onFailure { viewModel.showMessage(it.message ?: "Configure Instagram App ID first.") }
                            },
                            modifier = Modifier.weight(1f).testTag("ig_oauth_btn")
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = userTokenInput,
                        onValueChange = { userTokenInput = it },
                        label = { Text("Or paste Instagram User Access Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ig_token_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.connectInstagramWithToken(userTokenInput)
                            userTokenInput = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ig_verify_token_btn")
                    ) {
                        Icon(Icons.Filled.Key, null, tint = NeonCyan)
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Store Encrypted Token", color = NeonCyan)
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Hosted Media URL (Optional API Publish)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Meta's Instagram Content Publishing API requires a public HTTPS media URL. For local MP4/PNG files on your phone, use the Official Instagram Share Intent below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hostedUrlInput,
                        onValueChange = { hostedUrlInput = it },
                        label = { Text("Public HTTPS image/video URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isReelHosted, onCheckedChange = { isReelHosted = it })
                        Text("Publish as Reel (video_url)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Approved Instagram Queue (${approvedIg.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedButton(onClick = onOpenApprovalCenter) {
                        Text("Approval Center")
                    }
                }
            }

            if (approvedIg.isEmpty()) {
                item {
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No approved Instagram posts yet. Approve a draft or Reel in Approval Center first.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(approvedIg, key = { it.id }) { item ->
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(item.caption.take(140), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        val fullText = listOf(item.caption, item.hashtags).filter { it.isNotBlank() }.joinToString("\n\n")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeonPrimaryButton(
                                text = "Share Intent",
                                icon = Icons.Filled.Share,
                                onClick = {
                                    viewModel.shareToInstagram(
                                        captionAndHashtags = fullText,
                                        mediaUriOrPath = item.mediaUri,
                                        mediaType = runCatching { MediaType.valueOf(item.mediaType) }.getOrDefault(MediaType.TEXT),
                                        approvalItemId = item.id
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("ig_share_${item.id}")
                            )
                            if (igAccount?.isConnected == true && hostedUrlInput.startsWith("https://")) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.publishHostedInstagramMedia(
                                            approvalItemId = item.id,
                                            publicHttpsUrl = hostedUrlInput,
                                            caption = fullText,
                                            isReelVideo = isReelHosted
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) {
                                    Icon(Icons.Filled.CloudUpload, null, tint = CyberMagenta)
                                    Spacer(Modifier.width(4.dp))
                                    Text("API Publish", color = CyberMagenta)
                                }
                            }
                        }
                    }
                }
            }

            if (recentMedia.isNotEmpty()) {
                item {
                    Text("Recent Instagram Media", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                items(recentMedia, key = { it.id }) { media ->
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(media.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${media.publishedAt} • Likes: ${media.likes ?: "N/A"} • Comments: ${media.comments ?: "N/A"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = NeonCyan)
    }
}
