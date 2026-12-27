package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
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
import com.example.ui.theme.VoidSurface
import com.example.ui.theme.VoidSurfaceHigh

private val quickCommands = listOf(
    "Create an Assamese comedy Reel",
    "Analyze my YouTube channel",
    "Prepare a Facebook post",
    "Prepare today's content",
    "Create separate versions for all three platforms",
    "Write captions and hashtags",
    "Generate a thumbnail"
)

@Composable
fun AiChatScreen(
    viewModel: CreatorViewModel,
    onBack: (() -> Unit)?,
    onNavigate: (String) -> Unit
) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val processing by viewModel.isChatProcessing.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    val hasUserAi = viewModel.optionalAiClient.isConfigured()

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = spoken
                viewModel.sendChatPrompt(spoken)
                input = ""
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "AI Creator Assistant",
            subtitle = if (hasUserAi) "Rule Engine + Optional User AI Key" else "Free Offline Rule Engine",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { viewModel.clearChatHistory() }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear chat", tint = TextSecondary)
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickCommands.forEach { cmd ->
                AssistChip(
                    onClick = { viewModel.sendChatPrompt(cmd) },
                    label = { Text(cmd) }
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Surface(
                        color = VoidSurface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            HonestBadge(
                                text = if (hasUserAi) "USER AI KEY READY" else "OFFLINE RULE ENGINE",
                                accentColor = if (hasUserAi) MintSuccess else NeonCyan
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Ask by typing or tapping the mic. Commands create real drafts, queue items in Approval Center, analyze connected APIs, or open the right Studio — never claiming unverified publishes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "USER"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (isUser) NeonViolet.copy(alpha = 0.25f) else VoidSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(if (isUser) 0.85f else 0.94f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (!isUser) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val badgeColor = when (msg.statusBadge) {
                                            "DONE" -> MintSuccess
                                            "NEEDS_SETUP" -> AmberWarning
                                            "ERROR" -> CoralError
                                            else -> NeonCyan
                                        }
                                        HonestBadge(msg.sourceLabel, badgeColor)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                                if (!msg.actionRoute.isNullOrBlank() && !msg.actionLabel.isNullOrBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { onNavigate(msg.actionRoute) }) {
                                        Text(msg.actionLabel, color = NeonCyan)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = NeonCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = VoidSurfaceHigh, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a creator command...")
                            }
                            voiceLauncher.launch(intent)
                        }.onFailure {
                            viewModel.showMessage("Voice recognition is not available on this device.")
                        }
                    },
                    modifier = Modifier.testTag("chat_mic_btn")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = "Voice command", tint = NeonCyan)
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Type command (e.g. Assamese comedy Reel)", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("chat_input")
                )

                IconButton(
                    onClick = {
                        if (input.isNotBlank() && !processing) {
                            val toSend = input
                            input = ""
                            viewModel.sendChatPrompt(toSend)
                        }
                    },
                    enabled = !processing,
                    modifier = Modifier.testTag("chat_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = NeonViolet)
                }
            }
        }
    }
}
