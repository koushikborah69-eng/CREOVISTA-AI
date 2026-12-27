package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.StudioTopBar
import com.example.ui.navigation.NavRoutes
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

@Composable
fun SettingsScreen(
    viewModel: CreatorViewModel,
    onBack: (() -> Unit)? = null,
    onNavigate: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Settings & Security",
            subtitle = "AI Social Creator v1.1 (code 2) • Free-Only Build",
            onBack = onBack,
            trailing = { HonestBadge("OFFLINE FIRST", MintSuccess) }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Strict Free-Only Architecture", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Zero paid API keys required (optional user AI key supported)\n• Zero Firebase / paid cloud backend required\n• Built-in Android Text-to-Speech (Assamese never replaced with Bengali)\n• Local Media3 Transformer & ExoPlayer\n• Local Room SQLite database (non-destructive v1→v2 migration)\n• Zero-permission Android Photo Picker\n• WorkManager local Auto Pilot queue",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Security & Least-Privilege Privacy", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Package ID: com.koushik.aisocialcreator\n• OAuth tokens & optional AI keys encrypted via Android Keystore AES-256-GCM\n• No client secrets or private keys embedded in APK\n• Media never leaves your device without explicit Approval + Publish/Share tap\n• Storage permissions minimized (Photo Picker + MediaStore)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.disconnectYouTube()
                            viewModel.disconnectFacebookPage()
                            viewModel.disconnectInstagram()
                            viewModel.clearOptionalAiConfig()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear All Stored Tokens & Keys", color = NeonCyan)
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Studios & Connections", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(NavRoutes.ACCOUNT_MANAGER) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Account Manager (All Platforms + Optional AI Key)", color = MintSuccess) }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onNavigate(NavRoutes.YOUTUBE_STUDIO) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("YouTube Studio & OAuth Setup", color = NeonCyan) }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onNavigate(NavRoutes.FACEBOOK_STUDIO) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Facebook Studio (Pages API + Profile Share)", color = NeonViolet) }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onNavigate(NavRoutes.INSTAGRAM_STUDIO) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Instagram Studio (Creator / Business)", color = CyberMagenta) }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onNavigate(NavRoutes.AUTO_PILOT) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Auto Pilot Schedule (Default 3/day)", color = NeonViolet) }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onNavigate(NavRoutes.VOICE_STUDIO) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Check Device TTS Voice Packs (as-IN / hi-IN / en-IN)", color = TextPrimary) }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Device Compatibility", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Minimum Android 8.0 (API 26) • Lightweight dark OLED layout tuned for 6 GB RAM phones. Hardware codecs, TTS packs, and OAuth redirects must be verified on a physical device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
