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
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.MediaType
import com.example.platform.YouTubeOAuthClient
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

@Composable
fun YouTubeStudioScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val context = LocalContext.current
    val accounts by viewModel.connectedAccounts.collectAsStateWithLifecycle()
    val approvals by viewModel.approvals.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.youtubeUploadProgress.collectAsStateWithLifecycle()
    val lastUpload by viewModel.lastYouTubeUpload.collectAsStateWithLifecycle()
    val recentVideos by viewModel.youtubeRecentVideos.collectAsStateWithLifecycle()

    val ytAccount = remember(accounts) { accounts.firstOrNull { it.platform == "YOUTUBE" } }
    val approvedVideos = remember(approvals) {
        approvals.filter {
            it.mediaType == MediaType.VIDEO.name &&
                !it.mediaUri.isNullOrBlank() &&
                it.status == ApprovalStatus.APPROVED.name
        }
    }

    var clientIdInput by remember(ytAccount?.oauthClientId) {
        mutableStateOf(ytAccount?.oauthClientId.orEmpty().ifBlank { viewModel.youtubeClient.getClientId() })
    }
    var privacyStatus by remember { mutableStateOf("private") }
    var categoryId by remember { mutableStateOf("20") } // 20=Gaming, 23=Comedy, 22=People/Vlog

    val tokenExpired = ytAccount?.tokenExpiresAt?.let { it > 0L && System.currentTimeMillis() >= it } == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "YouTube Studio",
            subtitle = "Target: smooth ff gaming (smooth_ff009)",
            onBack = onBack,
            trailing = {
                HonestBadge(
                    when {
                        tokenExpired -> "EXPIRED"
                        ytAccount?.isConnected == true -> "CONNECTED"
                        else -> "NOT CONNECTED"
                    },
                    when {
                        tokenExpired -> CoralError
                        ytAccount?.isConnected == true -> MintSuccess
                        else -> AmberWarning
                    }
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
                    text = "Uses official Google OAuth 2.0 (PKCE) & YouTube Data API v3. No client secret is embedded in the APK. Configure your own Google Cloud OAuth Client ID to connect.",
                    accentColor = CyberMagenta,
                    backgroundColor = CyberMagenta.copy(alpha = 0.08f)
                )
            }

            if (tokenExpired) {
                item {
                    HonestNoticeBanner(
                        text = "Your YouTube access token may have expired. Tap Refresh/Sync (uses refresh token) or reconnect via Google OAuth.",
                        accentColor = CoralError,
                        backgroundColor = CoralError.copy(alpha = 0.12f)
                    )
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Google OAuth Connection", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        ytAccount?.statusMessage ?: "Not connected",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (ytAccount?.isConnected == true) MintSuccess else AmberWarning
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = clientIdInput,
                        onValueChange = { clientIdInput = it },
                        label = { Text("Google Cloud OAuth Client ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("youtube_client_id_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.saveYouTubeClientId(clientIdInput) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Save ID") }
                        if (ytAccount?.isConnected != true) {
                            NeonPrimaryButton(
                                text = "Connect Google",
                                icon = Icons.Filled.Link,
                                onClick = {
                                    viewModel.saveYouTubeClientId(clientIdInput)
                                    viewModel.buildYouTubeAuthIntent()
                                        .onSuccess { intent -> context.startActivity(intent) }
                                        .onFailure { err -> viewModel.showMessage(err.message ?: "OAuth error") }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("youtube_connect_btn")
                            )
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.disconnectYouTube() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.LinkOff, null, tint = CoralError)
                                Spacer(Modifier.width(4.dp))
                                Text("Disconnect", color = CoralError)
                            }
                        }
                    }

                    if (ytAccount?.isConnected == true) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Channel: ${ytAccount.accountDisplayName} (${ytAccount.handleOrMode})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MintSuccess
                            )
                            OutlinedButton(onClick = { viewModel.refreshYouTubeChannelStats() }) {
                                Icon(Icons.Filled.Refresh, null)
                                Text("Sync")
                            }
                        }
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("OAuth Setup Checklist", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "1. Open Google Cloud Console → Enable YouTube Data API v3.\n" +
                            "2. Configure OAuth Consent Screen (add your Google email as Test User).\n" +
                            "3. Create OAuth 2.0 Client ID (Android / Installed App) for package:\n   com.koushik.aisocialcreator\n" +
                            "4. Redirect URI: ${YouTubeOAuthClient.REDIRECT_URI}\n" +
                            "5. Paste the public Client ID above (never enter a client secret).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            uploadProgress?.let { pct ->
                item {
                    NeonGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan.copy(alpha = 0.5f)) {
                        Text("Uploading MP4 to YouTube ($pct%)...", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            lastUpload?.let { uploaded ->
                item {
                    HonestNoticeBanner(
                        text = buildString {
                            append("Confirmed Upload! Video ID: ${uploaded.videoId}\n")
                            append("URL: ${uploaded.videoUrl} (${uploaded.privacyStatus})")
                            uploaded.thumbnailNote?.let { append("\n$it") }
                        },
                        accentColor = MintSuccess,
                        backgroundColor = MintSuccess.copy(alpha = 0.1f)
                    )
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Upload Privacy & Category", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("private", "unlisted", "public").forEach { mode ->
                            FilterChip(
                                selected = privacyStatus == mode,
                                onClick = { privacyStatus = mode },
                                label = { Text(mode.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("20" to "Gaming", "23" to "Comedy", "22" to "Vlog").forEach { (id, label) ->
                            FilterChip(
                                selected = categoryId == id,
                                onClick = { categoryId = id },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            item {
                Text("Approved Videos Ready for Upload", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            if (approvedVideos.isEmpty()) {
                item {
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No approved MP4 videos found yet. Export a video in One-Click Video Create or Video Editor, then approve it in Approval Center.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenApprovalCenter) {
                            Text("Go to Approval Center", color = NeonCyan)
                        }
                    }
                }
            } else {
                items(approvedVideos, key = { it.id }) { item ->
                    var editTitle by remember(item.id, item.title) { mutableStateOf(item.title) }
                    var editDesc by remember(item.id, item.caption) { mutableStateOf(item.caption) }
                    var editTags by remember(item.id, item.hashtags) { mutableStateOf(item.hashtags) }

                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text("YouTube Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = editDesc,
                            onValueChange = { editDesc = it },
                            label = { Text("Description") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = editTags,
                            onValueChange = { editTags = it },
                            label = { Text("Tags / Hashtags") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!item.thumbnailUri.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Attached thumbnail: ${item.thumbnailUri.substringAfterLast('/')}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSuccess
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        NeonPrimaryButton(
                            text = "Upload Approved MP4",
                            icon = Icons.Filled.CloudUpload,
                            enabled = ytAccount?.isConnected == true && uploadProgress == null,
                            onClick = {
                                viewModel.uploadApprovedVideoToYouTube(
                                    approvalItemId = item.id,
                                    videoPath = item.mediaUri.orEmpty(),
                                    title = editTitle,
                                    description = "$editDesc\n\n$editTags",
                                    tagsCsv = editTags,
                                    privacyStatus = privacyStatus,
                                    categoryId = categoryId,
                                    thumbnailPath = item.thumbnailUri
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (recentVideos.isNotEmpty()) {
                item {
                    Text("Recent Uploaded Videos (Live API)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                items(recentVideos, key = { it.id }) { vid ->
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(vid.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${vid.publishedAt} • Views: ${vid.views ?: "N/A"} • Likes: ${vid.likes ?: "N/A"} • Comments: ${vid.comments ?: "N/A"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        vid.permalink?.let { link ->
                            Text(link, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}
