package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.engine.TemplateContentEngine
import com.example.domain.model.CreatorLanguage
import com.example.media.TtsLanguageGuard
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
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import java.util.Locale

@Composable
fun VoiceStudioScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val status by viewModel.ttsStatus.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordedPath by viewModel.recordedVoicePath.collectAsStateWithLifecycle()

    var language by remember { mutableStateOf(CreatorLanguage.ASSAMESE) }
    var text by remember {
        mutableStateOf("নমস্কাৰ বন্ধুসকল! আজিৰ নতুন কমেডী ৰীলটো শেষলৈকে চাওক আৰু ভাল লাগিলে শ্বেয়াৰ কৰক।")
    }
    var speechRate by remember { mutableFloatStateOf(1.0f) }
    var pitch by remember { mutableFloatStateOf(0.92f) }
    var preferMale by remember { mutableStateOf(true) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceRecording()
        else viewModel.showMessage("Microphone permission denied. Grant it to record your own voiceover.")
    }

    val voicesForSelected = status.availableVoices[language].orEmpty()
    val estDurationMs = remember(text, speechRate) {
        TtsLanguageGuard.estimateSpeechDurationMs(text, speechRate)
    }
    val cues = remember(text, estDurationMs) {
        if (estDurationMs > 0L) TemplateContentEngine.buildSubtitleCuesFromScript(text, estDurationMs)
        else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Voice Studio",
            subtitle = "Assamese (as-IN), Hindi & English",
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
            if (!status.assameseTrulyInstalled) {
                item {
                    HonestNoticeBanner(
                        text = stringResource(R.string.assamese_tts_warning),
                        accentColor = AmberWarning,
                        backgroundColor = AmberWarning.copy(alpha = 0.10f)
                    )
                }
            } else {
                item {
                    HonestNoticeBanner(
                        text = "Built-in Android TTS ready (free & offline). True Assamese (as-IN) voice detected.",
                        accentColor = MintSuccess,
                        backgroundColor = MintSuccess.copy(alpha = 0.08f)
                    )
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Device Voice Availability", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        OutlinedButton(
                            onClick = {
                                if (!viewModel.ttsEngine.openTtsSettings(context)) {
                                    viewModel.showMessage("Could not open Android TTS settings.")
                                }
                            },
                            modifier = Modifier.testTag("open_tts_settings_btn")
                        ) {
                            Icon(Icons.Filled.Settings, null, tint = NeonCyan)
                            Spacer(Modifier.width(4.dp))
                            Text("TTS Settings", color = NeonCyan)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CreatorLanguage.entries.forEach { lang ->
                        val avail = status.languageAvailability[lang] ?: "Checking..."
                        val accent = when {
                            avail.startsWith("Unavailable") || avail.contains("Missing") -> AmberWarning
                            else -> MintSuccess
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lang.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            HonestBadge(
                                text = if (lang == CreatorLanguage.ASSAMESE && !status.assameseTrulyInstalled) "Missing (No Bengali fallback)" else avail,
                                accentColor = accent
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Voiceover Script & Voice", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
                                    viewModel.ttsEngine.selectVoice(null)
                                    text = when (lang) {
                                        CreatorLanguage.ENGLISH -> "Welcome back! Watch till the end for the best moment and share with a friend."
                                        CreatorLanguage.HINDI -> "नमस्कार दोस्तों! आज की नई रील आखिर तक देखिए और पसंद आए तो शेयर कीजिए।"
                                        CreatorLanguage.ASSAMESE -> "নমস্কাৰ বন্ধুসকল! আজিৰ নতুন কমেডী ৰীলটো শেষলৈকে চাওক আৰু ভাল লাগিলে শ্বেয়াৰ কৰক।"
                                    }
                                },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prefer Male Voice", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                "Uses voice metadata/name when exposed by device engine; otherwise adjusts pitch.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = preferMale,
                            onCheckedChange = {
                                preferMale = it
                                pitch = if (it) 0.92f else 1.05f
                            }
                        )
                    }

                    if (voicesForSelected.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Installed Voices (${language.code.uppercase(Locale.US)})", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            voicesForSelected.forEach { v ->
                                FilterChip(
                                    selected = status.selectedVoiceName == v.name,
                                    onClick = { viewModel.ttsEngine.selectVoice(v.name) },
                                    label = { Text(v.displayLabel) }
                                )
                            }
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
                    Text("Speed: ${"%.2f".format(Locale.US, speechRate)}x", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.6f..1.8f)
                    Text("Pitch: ${"%.2f".format(Locale.US, pitch)}x", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.6f)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeonPrimaryButton(
                            text = if (status.isSpeaking) "Speaking..." else "Speak",
                            icon = Icons.Filled.PlayArrow,
                            onClick = {
                                viewModel.ttsEngine.speak(
                                    text = text,
                                    language = language,
                                    rate = speechRate,
                                    pitch = pitch,
                                    preferMale = preferMale
                                )
                            },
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
                            val out = viewModel.ttsEngine.synthesizeToWav(
                                text = text,
                                language = language,
                                rate = speechRate,
                                pitch = pitch,
                                preferMale = preferMale
                            )
                            if (out != null) viewModel.showMessage("Synthesizing WAV voiceover locally...")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_export_wav_btn")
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

            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Record Your Own Assamese / Custom Voice", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Best natural pronunciation for Assamese comedy & storytelling. Recorded audio saves locally for your Video Editor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    NeonPrimaryButton(
                        text = if (isRecording) "Stop Recording" else "Record Voiceover (Mic)",
                        icon = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        onClick = {
                            if (isRecording) {
                                viewModel.stopVoiceRecording()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.startVoiceRecording()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_record_btn")
                    )
                    recordedPath?.let { path ->
                        Spacer(Modifier.height(6.dp))
                        Text("Recorded: ${path.substringAfterLast('/')}", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                    }
                }
            }

            if (cues.isNotEmpty()) {
                item {
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Synced Subtitle Cues (Estimated)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            HonestBadge("${TemplateContentEngine.formatTimestamp(estDurationMs)} est.", NeonViolet)
                        }
                        Spacer(Modifier.height(8.dp))
                        cues.forEach { cue ->
                            Text(
                                "[${TemplateContentEngine.formatTimestamp(cue.startMs)} - ${TemplateContentEngine.formatTimestamp(cue.endMs)}] ${cue.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}
