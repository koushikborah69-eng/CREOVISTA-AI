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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.navigation.NavRoutes
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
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
fun AccountManagerScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val accounts by viewModel.connectedAccounts.collectAsStateWithLifecycle()
    val ytAcc = accounts.firstOrNull { it.platform == "YOUTUBE" }
    val fbProfile = accounts.firstOrNull { it.platform == "FACEBOOK" }
    val fbPage = accounts.firstOrNull { it.platform == "FACEBOOK_PAGE" }
    val igAcc = accounts.firstOrNull { it.platform == "INSTAGRAM" }

    var aiEndpoint by remember { mutableStateOf(viewModel.tokenStore.getOptionalAiEndpoint()) }
    var aiModel by remember { mutableStateOf(viewModel.tokenStore.getOptionalAiModel().ifBlank { "gpt-4o-mini" }) }
    var aiKey by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Account Manager",
            subtitle = "Official OAuth & Encrypted Keystore Vault",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { viewModel.refreshAllConnectedStats() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh all connected accounts", tint = NeonCyan)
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
                    text = "All tokens and optional API keys are encrypted on-device with Android Keystore AES-256-GCM. No client secrets or tokens are embedded inside the APK.",
                    accentColor = MintSuccess,
                    backgroundColor = MintSuccess.copy(alpha = 0.08f)
                )
            }

            item {
                AccountStatusCard(
                    title = "YouTube Channel",
                    subtitle = ytAcc?.let { "${it.accountDisplayName} (${it.handleOrMode})" } ?: "smooth ff gaming",
                    isConnected = ytAcc?.isConnected == true,
                    statusMessage = ytAcc?.statusMessage ?: "Not connected",
                    expiresAt = ytAcc?.tokenExpiresAt,
                    actionLabel = "Open YouTube Studio",
                    onAction = { onNavigate(NavRoutes.YOUTUBE_STUDIO) },
                    onDisconnect = if (ytAcc?.isConnected == true) { { viewModel.disconnectYouTube() } } else null
                )
            }

            item {
                AccountStatusCard(
                    title = "Facebook Pages (Meta Graph API)",
                    subtitle = fbPage?.accountDisplayName ?: "No Page selected",
                    isConnected = fbPage?.isConnected == true,
                    statusMessage = fbPage?.statusMessage ?: "Meta App ID & Page permissions required",
                    expiresAt = fbPage?.tokenExpiresAt,
                    actionLabel = "Open Facebook Studio",
                    onAction = { onNavigate(NavRoutes.FACEBOOK_STUDIO) },
                    onDisconnect = if (fbPage?.isConnected == true) { { viewModel.disconnectFacebookPage() } } else null
                )
            }

            item {
                AccountStatusCard(
                    title = "Facebook Personal Profile",
                    subtitle = fbProfile?.handleOrMode ?: "Professional Mode (Share Intent)",
                    isConnected = true,
                    badgeOverride = "Share Intent Ready",
                    statusMessage = "Personal profiles do not have a direct third-party publish API. Use official Share Intent inside Facebook Studio.",
                    expiresAt = null,
                    actionLabel = "Open Facebook Studio",
                    onAction = { onNavigate(NavRoutes.FACEBOOK_STUDIO) },
                    onDisconnect = null
                )
            }

            item {
                AccountStatusCard(
                    title = "Instagram Professional",
                    subtitle = igAcc?.let { "${it.accountDisplayName} • ${it.accountType}" } ?: "Creator / Business",
                    isConnected = igAcc?.isConnected == true,
                    statusMessage = igAcc?.statusMessage ?: "Official Instagram Login API (no FB Page link needed)",
                    expiresAt = igAcc?.tokenExpiresAt,
                    actionLabel = "Open Instagram Studio",
                    onAction = { onNavigate(NavRoutes.INSTAGRAM_STUDIO) },
                    onDisconnect = if (igAcc?.isConnected == true) { { viewModel.disconnectInstagram() } } else null
                )
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Key, null, tint = NeonViolet)
                        Text("Optional AI Provider (Bring Your Own Key)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Completely optional. The app works 100% free using the offline rule-based engine. Add an HTTPS OpenAI-compatible chat-completions endpoint + key only if you want cloud LLM replies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = aiEndpoint,
                        onValueChange = { aiEndpoint = it },
                        label = { Text("HTTPS Endpoint URL") },
                        placeholder = { Text("https://api.example.com/v1/chat/completions") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = aiModel,
                        onValueChange = { aiModel = it },
                        label = { Text("Model name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = aiKey,
                        onValueChange = { aiKey = it },
                        label = { Text("API Key (stored encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeonPrimaryButton(
                            text = "Save Encrypted",
                            icon = Icons.Filled.Security,
                            onClick = {
                                viewModel.saveOptionalAiConfig(aiEndpoint, aiModel, aiKey)
                                aiKey = ""
                            },
                            modifier = Modifier.weight(1f).testTag("save_ai_key_btn")
                        )
                        OutlinedButton(
                            onClick = {
                                viewModel.clearOptionalAiConfig()
                                aiEndpoint = ""
                                aiKey = ""
                            },
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("Clear", color = CoralError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountStatusCard(
    title: String,
    subtitle: String,
    isConnected: Boolean,
    statusMessage: String,
    expiresAt: Long?,
    actionLabel: String,
    onAction: () -> Unit,
    onDisconnect: (() -> Unit)?,
    badgeOverride: String? = null
) {
    val expired = expiresAt != null && expiresAt > 0L && System.currentTimeMillis() >= expiresAt
    val expiryText = expiresAt?.takeIf { it > 0L }?.let {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(it))
    }

    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            val badgeText = badgeOverride ?: when {
                expired -> "Token Expired"
                isConnected -> "Connected"
                else -> "Setup Needed"
            }
            val badgeColor = when {
                expired -> CoralError
                isConnected -> MintSuccess
                else -> AmberWarning
            }
            HonestBadge(badgeText, badgeColor)
        }
        Spacer(Modifier.height(6.dp))
        Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        if (expiryText != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (expired) "Expired on $expiryText — please reconnect." else "Session expires: $expiryText",
                style = MaterialTheme.typography.labelSmall,
                color = if (expired) CoralError else TextSecondary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAction, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Settings, null, tint = NeonCyan)
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, color = NeonCyan)
            }
            if (onDisconnect != null) {
                OutlinedButton(onClick = onDisconnect) {
                    Text("Disconnect", color = CoralError)
                }
            }
        }
    }
}
