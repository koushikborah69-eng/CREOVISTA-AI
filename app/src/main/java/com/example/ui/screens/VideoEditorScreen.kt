package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.TemplateContentEngine
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.ExportState
import com.example.domain.model.TargetPlatform
import com.example.domain.model.VideoClipItem
import com.example.domain.model.VideoTemplateStyle
import com.example.ui.CreatorViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.components.VideoPlayerPreview
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import java.util.UUID

@Composable
fun VideoEditorScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val context = LocalContext.current
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordedVoicePath by viewModel.recordedVoicePath.collectAsStateWithLifecycle()

    val timeline = remember { mutableStateListOf<VideoClipItem>() }
    var activeAspect by remember { mutableStateOf(AspectRatioPreset.VERTICAL_9_16) }
    var overlayText by remember { mutableStateOf("") }
    var subtitleScript by remember { mutableStateOf("") }
    var bgMusicUri by remember { mutableStateOf<String?>(null) }
    var ttsPath by remember { mutableStateOf<String?>(null) }
    var language by remember { mutableStateOf(CreatorLanguage.ENGLISH) }
    var projectTitle by remember { mutableStateOf("Edited Clip Project") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceRecording()
        else viewModel.showMessage("Microphone permission denied. Voiceover recording unavailable.")
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        uris.forEach { uri ->
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/")
            val dur = viewModel.resolveClipDurationMs(uri.toString(), isVideo)
            timeline.add(
                VideoClipItem(
                    id = UUID.randomUUID().toString(),
                    uriString = uri.toString(),
                    label = "${if (isVideo) "Clip" else "Photo"} ${timeline.size + 1}",
                    isVideo = isVideo,
                    durationMs = dur,
                    trimStartMs = 0L,
                    trimEndMs = dur
                )
            )
        }
    }

    val musicPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            bgMusicUri = uri.toString()
            viewModel.showMessage("Background music attached.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Video Editor",
            subtitle = "Trim • Split • Merge • Speed • Audio • MP4",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.testTag("editor_add_clip_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonViolet)
                ) {
                    Icon(Icons.Filled.Add, null)
                    Text("Clip")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (timeline.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.MovieCreation,
                        title = "Timeline is Empty",
                        message = "Add videos or photos with the Photo Picker to trim, split, merge, reorder, adjust speed, mute, record voiceover, and export MP4.",
                        actionLabel = "Add Media",
                        onAction = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    )
                }
            } else {
                // Live preview of first clip
                item {
                    VideoPlayerPreview(
                        mediaUriOrPath = timeline.first().uriString,
                        aspectRatio = activeAspect.ratioFloat
                    )
                }

                // Aspect ratio bar
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            AspectRatioPreset.VERTICAL_9_16,
                            AspectRatioPreset.HORIZONTAL_16_9,
                            AspectRatioPreset.SQUARE_1_1
                        ).forEach { preset ->
                            FilterChip(
                                selected = activeAspect == preset,
                                onClick = { activeAspect = preset },
                                label = { Text("${preset.ratioLabel}") }
                            )
                        }
                    }
                }

                // Clip cards with trim/split/reorder/speed/volume/mute
                itemsIndexed(timeline, key = { _, c -> c.id }) { idx, clip ->
                    NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HonestBadge("#${idx + 1}", if (clip.isVideo) NeonCyan else NeonViolet)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(clip.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Range: ${TemplateContentEngine.formatTimestamp(clip.trimStartMs)} – ${TemplateContentEngine.formatTimestamp(clip.trimEndMs)} • ${"%.1f".format(clip.speed)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    val moved = timeline.removeAt(idx)
                                    timeline.add(idx - 1, moved)
                                }
                            ) {
                                Icon(Icons.Filled.ArrowUpward, "Move clip up", tint = TextPrimary)
                            }
                            IconButton(
                                enabled = idx < timeline.lastIndex,
                                onClick = {
                                    val moved = timeline.removeAt(idx)
                                    timeline.add(idx + 1, moved)
                                }
                            ) {
                                Icon(Icons.Filled.ArrowDownward, "Move clip down", tint = TextPrimary)
                            }
                            IconButton(onClick = { timeline.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, "Delete clip", tint = CoralError)
                            }
                        }

                        if (clip.isVideo && clip.durationMs > 1000L) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Trim Start (${TemplateContentEngine.formatTimestamp(clip.trimStartMs)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = clip.trimStartMs.toFloat(),
                                onValueChange = { newVal ->
                                    val clamped = newVal.toLong().coerceIn(0L, (clip.trimEndMs - 500L).coerceAtLeast(0L))
                                    timeline[idx] = clip.copy(trimStartMs = clamped)
                                },
                                valueRange = 0f..clip.durationMs.toFloat()
                            )
                            Text(
                                "Trim End (${TemplateContentEngine.formatTimestamp(clip.trimEndMs)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = clip.trimEndMs.toFloat(),
                                onValueChange = { newVal ->
                                    val clamped = newVal.toLong().coerceIn(clip.trimStartMs + 500L, clip.durationMs)
                                    timeline[idx] = clip.copy(trimEndMs = clamped)
                                },
                                valueRange = 0f..clip.durationMs.toFloat()
                            )
                        }

                        // Speed & Volume & Split/Mute actions
                        Text(
                            "Speed: ${"%.2f".format(clip.speed)}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Slider(
                            value = clip.speed,
                            onValueChange = { timeline[idx] = clip.copy(speed = it) },
                            valueRange = 0.5f..2.0f
                        )
                        Text(
                            "Volume: ${(clip.volume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Slider(
                            value = if (clip.isMuted) 0f else clip.volume,
                            onValueChange = { v ->
                                timeline[idx] = clip.copy(volume = v, isMuted = v <= 0.01f)
                            },
                            valueRange = 0f..1f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val mid = (clip.trimStartMs + clip.trimEndMs) / 2L
                                    if (mid > clip.trimStartMs + 500L && clip.trimEndMs > mid + 500L) {
                                        timeline[idx] = clip.copy(trimEndMs = mid, label = "${clip.label} A")
                                        timeline.add(
                                            idx + 1,
                                            clip.copy(
                                                id = UUID.randomUUID().toString(),
                                                trimStartMs = mid,
                                                label = "${clip.label} B"
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CallSplit, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Split")
                            }
                            OutlinedButton(
                                onClick = {
                                    timeline[idx] = clip.copy(
                                        isMuted = !clip.isMuted,
                                        volume = if (!clip.isMuted) 0f else 1f
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (clip.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                    null,
                                    tint = if (clip.isMuted) CoralError else MintSuccess
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (clip.isMuted) "Muted" else "Audio On")
                            }
                        }
                    }
                }
            }

            // Overlays, Audio & Voiceover
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Text Overlay, Subtitles & Voiceover", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = projectTitle,
                        onValueChange = { projectTitle = it },
                        label = { Text("Project Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = overlayText,
                        onValueChange = { overlayText = it },
                        label = { Text("Text Overlay (burned into exported MP4)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = subtitleScript,
                        onValueChange = { subtitleScript = it },
                        label = { Text("Subtitle / TTS Voiceover Script") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isRecording) {
                                    viewModel.stopVoiceRecording()
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) viewModel.startVoiceRecording()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                null,
                                tint = if (isRecording) CoralError else NeonCyan
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRecording) "Stop Mic" else "Record")
                        }
                        OutlinedButton(
                            onClick = {
                                ttsPath = viewModel.ttsEngine.synthesizeToWav(
                                    subtitleScript.ifBlank { overlayText },
                                    language
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add TTS")
                        }
                        OutlinedButton(
                            onClick = { musicPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.MusicNote, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Music")
                        }
                    }
                    if (recordedVoicePath != null || ttsPath != null || bgMusicUri != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Attached audio ready for export mix.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintSuccess
                        )
                    }
                }
            }

            // Export
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    NeonPrimaryButton(
                        text = "Merge & Export MP4",
                        icon = Icons.Filled.MovieCreation,
                        enabled = timeline.isNotEmpty() && exportState !is ExportState.Exporting,
                        onClick = {
                            viewModel.exportVideoProject(
                                projectName = projectTitle,
                                projectType = "VIDEO_EDITOR",
                                clips = timeline.toList(),
                                aspectRatio = activeAspect,
                                templateStyle = VideoTemplateStyle.NEON_PULSE,
                                language = language,
                                overlayText = overlayText,
                                subtitleScript = subtitleScript,
                                bgMusicUri = bgMusicUri,
                                voiceoverPath = recordedVoicePath ?: ttsPath
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_export_btn")
                    )

                    when (val state = exportState) {
                        is ExportState.Exporting -> {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { state.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(state.stage, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                                OutlinedButton(onClick = { viewModel.videoEngine.cancelExport() }) {
                                    Icon(Icons.Filled.Cancel, null, tint = CoralError)
                                    Text("Cancel", color = CoralError)
                                }
                            }
                        }
                        is ExportState.Success -> {
                            Spacer(Modifier.height(10.dp))
                            HonestNoticeBanner(state.message, accentColor = MintSuccess, backgroundColor = MintSuccess.copy(alpha = 0.1f))
                            Spacer(Modifier.height(10.dp))
                            VideoPlayerPreview(mediaUriOrPath = state.outputPath, aspectRatio = activeAspect.ratioFloat)
                            Spacer(Modifier.height(8.dp))
                            NeonPrimaryButton(
                                text = "Queue for Approval",
                                icon = Icons.Filled.CheckCircle,
                                onClick = {
                                    viewModel.queueExportedVideoForApproval(
                                        title = projectTitle,
                                        caption = subtitleScript.ifBlank { overlayText },
                                        hashtags = "#VideoEditor #SmoothFF #Shorts",
                                        language = language,
                                        platform = TargetPlatform.BOTH,
                                        outputPath = state.outputPath,
                                        thumbnailPath = state.thumbnailPath
                                    )
                                    onOpenApprovalCenter()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is ExportState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            HonestNoticeBanner(
                                "${state.message}${state.technicalDetail?.let { "\n$it" }.orEmpty()}",
                                accentColor = CoralError,
                                backgroundColor = CoralError.copy(alpha = 0.1f)
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
