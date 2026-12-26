package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.AutoPilotSettings
import com.example.ui.CreatorViewModel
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutoPilotScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val context = LocalContext.current
    val settingsState by viewModel.autoPilotSettings.collectAsStateWithLifecycle()
    val settings = settingsState ?: AutoPilotSettings()
    var sliderCount by remember { mutableFloatStateOf(settings.dailyItemCount.toFloat()) }
    LaunchedEffect(settings.dailyItemCount) {
        sliderCount = settings.dailyItemCount.toFloat()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.showMessage("Notification permission declined; Auto Pilot will still queue drafts silently.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Auto Pilot",
            subtitle = "WorkManager daily local draft queue",
            onBack = onBack,
            trailing = {
                HonestBadge(
                    if (settings.enabled) "ACTIVE" else "PAUSED",
                    if (settings.enabled) MintSuccess else AmberWarning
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
                    text = "Strict safety workflow: Auto Pilot prepares drafts from offline templates and adds them to the Approval Center. It NEVER publishes without your explicit approval.",
                    accentColor = AmberWarning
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
                            Text("Enable Daily Auto Pilot", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Runs once per day via Android WorkManager", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.enabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                                viewModel.updateAutoPilot(settings.copy(enabled = enable))
                            },
                            modifier = Modifier.testTag("autopilot_toggle")
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Daily Content Items: ${sliderCount.toInt()} / day",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan
                    )
                    Slider(
                        value = sliderCount,
                        onValueChange = { sliderCount = it },
                        onValueChangeFinished = {
                            viewModel.updateAutoPilot(
                                settings.copy(dailyItemCount = sliderCount.toInt().coerceIn(1, 6))
                            )
                        },
                        valueRange = 1f..6f,
                        steps = 4
                    )

                    Spacer(Modifier.height(8.dp))
                    Text("Languages", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.includeEnglish,
                            onClick = { viewModel.updateAutoPilot(settings.copy(includeEnglish = !settings.includeEnglish)) },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = settings.includeHindi,
                            onClick = { viewModel.updateAutoPilot(settings.copy(includeHindi = !settings.includeHindi)) },
                            label = { Text("Hindi") }
                        )
                        FilterChip(
                            selected = settings.includeAssamese,
                            onClick = { viewModel.updateAutoPilot(settings.copy(includeAssamese = !settings.includeAssamese)) },
                            label = { Text("Assamese") }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require Explicit Approval", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        HonestBadge("ALWAYS ON", MintSuccess)
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("7-Step Approval Pipeline", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    listOf(
                        "1. Prepare multilingual content from local templates",
                        "2. Save draft securely in Room database",
                        "3. Queue item in Approval Center (PENDING)",
                        "4. Display preview to creator",
                        "5. Wait for explicit Approve / Reject / Edit",
                        "6. Unlock Facebook Share Intent / YouTube Upload",
                        "7. Record actual result in local history"
                    ).forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    val lastRunText = settings.lastRunAt?.let {
                        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(it))
                    } ?: "Never"
                    Text("Last Run: $lastRunText", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    Text(settings.lastRunSummary, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    NeonPrimaryButton(
                        text = "Prepare Today's Batch Now",
                        icon = Icons.Filled.PlayArrow,
                        onClick = { viewModel.runAutoPilotNow() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("autopilot_run_now_btn")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenApprovalCenter,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, tint = MintSuccess)
                        Text("  Open Approval Center", color = MintSuccess)
                    }
                }
            }
        }
    }
}
