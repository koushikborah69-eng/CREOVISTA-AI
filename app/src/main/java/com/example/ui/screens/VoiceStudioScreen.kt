package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CreatorLanguage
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

@Composable
fun VoiceStudioScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit
) {
    val status by viewModel.ttsStatus.collectAsStateWithLifecycle()

    var language by remember { mutableStateOf(CreatorLanguage.ENGLISH) }
    var text by remember {
        mutableStateOf("Welcome back to smooth ff gaming! Watch till the end for the clutch round.")
    }
    var speechRate by remember { mutableFloatStateOf(1.0f) }
    var pitch by remember { mutableFloatStateOf(1.0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Voice Studio",
            subtitle = "Built-in Android Text-to-Speech",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { viewModel.ttsEngine.refreshLanguageAvailability() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh TTS voices", tint = NeonCyan)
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
                    text = "Uses your phone's built-in Android TTS engine (free & offline). Assamese/Hindi voices depend on installed system voice packs in Android Settings.",
                    accentColor = MintSuccess,
                    backgroundColor = MintSuccess.copy(alpha = 0.08f)
                )
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Device Voice Availability", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    CreatorLanguage.entries.forEach { lang ->
                        val avail = status.languageAvailability[lang] ?: "Checking..."
                        val accent = if (avail.contains("Installed")) MintSuccess else AmberWarning
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lang.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            HonestBadge(avail, accent)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Voiceover Script", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CreatorLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = {
                                    language = lang
                                    if (lang == CreatorLanguage.HINDI && text.startsWith("Welcome")) {
                                        text = "नमस्कार दोस्तों! smooth ff gaming के नए वीडियो में आपका स्वागत है।"
                                    } else if (lang == CreatorLanguage.ASSAMESE && text.startsWith("Welcome")) {
                                        text = "নমস্কাৰ বন্ধুসকল! smooth ff gaming ৰ নতুন ভিডিঅ’লৈ আপোনাক স্বাগতম।"
                                    }
                                },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Text to speak / save as WAV") },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_text_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Speed: ${"%.2f".format(speechRate)}x", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.6f..1.8f)
                    Text("Pitch: ${"%.2f".format(pitch)}x", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.6f)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeonPrimaryButton(
                            text = if (status.isSpeaking) "Speaking..." else "Speak",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { viewModel.ttsEngine.speak(text, language, speechRate, pitch) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tts_speak_btn")
                        )
                        OutlinedButton(
                            onClick = { viewModel.ttsEngine.stop() },
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.Filled.Stop, null, tint = CoralError)
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", color = CoralError)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val out = viewModel.ttsEngine.synthesizeToWav(text, language, speechRate, pitch)
                            if (out != null) viewModel.showMessage("Synthesizing WAV voiceover locally...")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, null, tint = NeonCyan)
                        Spacer(Modifier.width(6.dp))
                        Text("Export WAV Voiceover File", color = NeonCyan)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(status.statusMessage, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    status.lastAudioFilePath?.let { path ->
                        Text("Last WAV: ${path.substringAfterLast('/')}", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                    }
                }
            }
        }
    }
}
