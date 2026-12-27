package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.TemplateContentEngine
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentKind
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.ExportState
import com.example.domain.model.MediaType
import com.example.domain.model.TargetPlatform
import com.example.domain.model.VideoClipItem
import com.example.domain.model.VideoTemplateStyle
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.HonestNoticeBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.components.VideoPlayerPreview
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun OneClickVideoScreen(
    viewModel: CreatorViewModel,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsStatus.collectAsStateWithLifecycle()

    val selectedClips = remember { mutableStateListOf<VideoClipItem>() }
    var projectTitle by remember { mutableStateOf("Daily Creator Short") }
    var topicInput by remember { mutableStateOf("") }
    var selectedAspect by remember { mutableStateOf(AspectRatioPreset.VERTICAL_9_16) }
    var selectedStyle by remember { mutableStateOf(VideoTemplateStyle.NEON_PULSE) }
    var selectedLanguage by remember { mutableStateOf(CreatorLanguage.ASSAMESE) }
    var selectedCategory by remember { mutableStateOf(ContentCategory.COMEDY) }
    var selectedPlatform by remember { mutableStateOf(TargetPlatform.ALL_PLATFORMS) }
    var captionOverlay by remember { mutableStateOf("Watch till the end!") }
    var scriptText by remember { mutableStateOf("") }
    var generatedHashtags by remember { mutableStateOf("#Shorts #Reels #SmoothFF") }
    var generatedKeywords by remember { mutableStateOf("") }
    var bgMusicUri by remember { mutableStateOf<String?>(null) }
    var bgMusicName by remember { mutableStateOf("None selected") }
    var voiceoverPath by remember { mutableStateOf<String?>(null) }

    val mediaAnalysis = remember(selectedClips.size, selectedClips.map { it.durationMs }.sum()) {
        TemplateContentEngine.analyzeSelectedClips(selectedClips)
    }

    val subtitleCues = remember(scriptText, mediaAnalysis.totalDurationMs) {
        if (scriptText.isBlank()) emptyList()
        else TemplateContentEngine.buildSubtitleCuesFromScript(
            scriptText,
            mediaAnalysis.totalDurationMs.coerceAtLeast(15_000L)
        )
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        uris.forEach { uri ->
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/")
            val duration = viewModel.resolveClipDurationMs(uri.toString(), isVideo)
            selectedClips.add(
                VideoClipItem(
                    id = UUID.randomUUID().toString(),
                    uriString = uri.toString(),
                    label = "${if (isVideo) "Video" else "Photo"} ${selectedClips.size + 1}",
                    isVideo = isVideo,
                    durationMs = duration,
                    trimStartMs = 0L,
                    trimEndMs = duration
                )
            )
        }
    }

    val musicPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            bgMusicUri = uri.toString()
            bgMusicName = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected audio"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "One-Click Video Create",
            subtitle = "Auto-script, analyze & Media3 MP4 export",
            onBack = onBack,
            trailing = { HonestBadge("OFFLINE", NeonCyan) }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HonestNoticeBanner(
                    text = "Analyzes and assembles your real phone photos/videos locally with Media3 Transformer, auto-scripts, timed subtitles, and permitted music. Does NOT synthesize fake footage.",
                    accentColor = NeonCyan,
                    backgroundColor = NeonCyan.copy(alpha = 0.08f)
                )
            }

            // 1. Pick media & analysis
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("1. Select Photos & Videos", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "${mediaAnalysis.videoCount} video(s), ${mediaAnalysis.photoCount} photo(s) • ${TemplateContentEngine.formatTimestamp(mediaAnalysis.totalDurationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Button(
                            onClick = {
                                mediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier.testTag("pick_media_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonViolet)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pick")
                        }
                    }

                    if (selectedClips.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        HonestNoticeBanner(
                            text = "Analysis: ${mediaAnalysis.pacingLabel}. Recommended: ${mediaAnalysis.recommendedAspect.ratioLabel}. ${mediaAnalysis.suggestedHook}",
                            accentColor = MintSuccess,
                            backgroundColor = MintSuccess.copy(alpha = 0.08f)
                        )
                        Spacer(Modifier.height(8.dp))
                        selectedClips.forEachIndexed { index, clip ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HonestBadge("${index + 1}", if (clip.isVideo) NeonCyan else NeonViolet)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${clip.label} (${TemplateContentEngine.formatTimestamp(clip.durationMs)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { selectedClips.removeAt(index) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove clip", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Auto-Generate Script, Title, Hashtags & Keywords
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("2. Auto-Script & Platform Metadata", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CreatorLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ContentCategory.COMEDY,
                            ContentCategory.GAMING,
                            ContentCategory.VLOG,
                            ContentCategory.FESTIVAL,
                            ContentCategory.MOTIVATION
                        ).forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it },
                        label = { Text("Topic / Idea (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = viewModel.generateInlineResult(
                                    topic = topicInput,
                                    language = selectedLanguage,
                                    category = selectedCategory,
                                    kind = ContentKind.SCRIPT
                                )
                                projectTitle = res.title
                                scriptText = res.body
                                generatedHashtags = res.hashtags
                                generatedKeywords = res.keywords
                                captionOverlay = res.title.take(44)
                                viewModel.showMessage("Generated script, title, hashtags & keywords (offline rule-based).")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("auto_generate_script_btn")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = NeonCyan)
                        Spacer(Modifier.width(6.dp))
                        Text("Auto-Generate Script, Hashtags & Keywords", color = NeonCyan)
                    }
                    if (generatedKeywords.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Keywords: $generatedKeywords", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            // 3. Title, Template, Aspect Ratio
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("3. Platform Format & Style", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = projectTitle,
                        onValueChange = { projectTitle = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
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
                                selected = selectedAspect == preset,
                                onClick = { selectedAspect = preset },
                                label = { Text("${preset.ratioLabel} ${preset.label}") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoTemplateStyle.entries.forEach { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style },
                                label = { Text(style.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            TargetPlatform.ALL_PLATFORMS,
                            TargetPlatform.YOUTUBE,
                            TargetPlatform.INSTAGRAM,
                            TargetPlatform.FACEBOOK_PAGE
                        ).forEach { platform ->
                            FilterChip(
                                selected = selectedPlatform == platform,
                                onClick = { selectedPlatform = platform },
                                label = { Text(platform.displayName) }
                            )
                        }
                    }
                }
            }

            // 4. Overlay & Subtitle cues
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("4. Overlay, Script & Subtitles", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = captionOverlay,
                        onValueChange = { captionOverlay = it },
                        label = { Text("On-Screen Caption Overlay") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = scriptText,
                        onValueChange = { scriptText = it },
                        label = { Text("Voiceover Script (Auto-generates subtitle cues)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (subtitleCues.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Subtitles, null, tint = NeonCyan)
                            Text(
                                "${subtitleCues.size} timed subtitle cue(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonCyan
                            )
                        }
                        subtitleCues.take(4).forEach { cue ->
                            Text(
                                "${TemplateContentEngine.formatTimestamp(cue.startMs)} → ${cue.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // 5. Audio: TTS Voiceover & Permitted Background Music
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("5. Audio (Free TTS + Permitted Music)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = scriptText.ifBlank { captionOverlay }
                                voiceoverPath = viewModel.ttsEngine.synthesizeToWav(text, selectedLanguage, preferMale = true)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Generate TTS")
                        }
                        OutlinedButton(
                            onClick = { musicPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.MusicNote, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Music")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Music (use only licensed/permitted audio): $bgMusicName", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        "TTS: ${ttsStatus.statusMessage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (voiceoverPath != null) MintSuccess else AmberWarning
                    )
                }
            }

            // 6. Export Controls & 3-Platform Pack
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonViolet.copy(alpha = 0.5f)) {
                    NeonPrimaryButton(
                        text = "Export MP4 to Movies",
                        icon = Icons.Filled.MovieCreation,
                        enabled = selectedClips.isNotEmpty() && exportState !is ExportState.Exporting,
                        onClick = {
                            viewModel.exportVideoProject(
                                projectName = projectTitle,
                                projectType = "ONE_CLICK_VIDEO",
                                clips = selectedClips.toList(),
                                aspectRatio = selectedAspect,
                                templateStyle = selectedStyle,
                                language = selectedLanguage,
                                overlayText = captionOverlay,
                                subtitleScript = scriptText,
                                bgMusicUri = bgMusicUri,
                                voiceoverPath = voiceoverPath
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_one_click_btn")
                    )

                    when (val state = exportState) {
                        is ExportState.Preparing -> {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        is ExportState.Exporting -> {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { state.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = NeonCyan
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(state.stage, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                                OutlinedButton(onClick = { viewModel.videoEngine.cancelExport() }) {
                                    Icon(Icons.Filled.Cancel, null, tint = CoralError)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel", color = CoralError)
                                }
                            }
                        }
                        is ExportState.Success -> {
                            Spacer(Modifier.height(12.dp))
                            HonestNoticeBanner(
                                text = state.message,
                                accentColor = MintSuccess,
                                backgroundColor = MintSuccess.copy(alpha = 0.1f)
                            )
                            Spacer(Modifier.height(10.dp))
                            VideoPlayerPreview(
                                mediaUriOrPath = state.outputPath,
                                aspectRatio = selectedAspect.ratioFloat
                            )
                            Spacer(Modifier.height(10.dp))
                            NeonPrimaryButton(
                                text = "Send to Approval Center",
                                icon = Icons.Filled.CheckCircle,
                                onClick = {
                                    viewModel.queueExportedVideoForApproval(
                                        title = projectTitle,
                                        caption = scriptText.ifBlank { captionOverlay },
                                        hashtags = generatedHashtags,
                                        language = selectedLanguage,
                                        platform = selectedPlatform,
                                        outputPath = state.outputPath,
                                        thumbnailPath = state.thumbnailPath
                                    )
                                    onOpenApprovalCenter()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    viewModel.prepareThreePlatformPack(
                                        topic = topicInput.ifBlank { projectTitle },
                                        language = selectedLanguage,
                                        category = selectedCategory,
                                        mediaType = MediaType.VIDEO,
                                        mediaUri = state.outputPath,
                                        thumbnailUri = state.thumbnailPath
                                    )
                                    onOpenApprovalCenter()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Prepare 3-Platform Pack (YT + IG + FB)", color = NeonCyan)
                            }
                        }
                        is ExportState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            HonestNoticeBanner(
                                text = "${state.message}${state.technicalDetail?.let { "\nDetail: $it" }.orEmpty()}",
                                accentColor = CoralError,
                                backgroundColor = CoralError.copy(alpha = 0.12f)
                            )
                        }
                        ExportState.Cancelled -> {
                            Spacer(Modifier.height(8.dp))
                            Text("Export cancelled by user.", style = MaterialTheme.typography.bodyMedium, color = AmberWarning)
                        }
                        ExportState.Idle -> Unit
                    }
                }
            }
        }
    }
}
