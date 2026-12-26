package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.example.R
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.TargetPlatform
import com.example.domain.model.VideoTemplateStyle
import com.example.ui.CreatorViewModel
import com.example.ui.components.HonestBadge
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import com.example.ui.theme.VoidBorder
import com.example.ui.theme.VoidSurfaceHigh

@Composable
fun PhotoCreatorScreen(
    viewModel: CreatorViewModel,
    isThumbnailMode: Boolean,
    onBack: () -> Unit,
    onOpenApprovalCenter: () -> Unit
) {
    val previewBitmap by viewModel.lastPhotoPreview.collectAsStateWithLifecycle()

    var sourceUri by remember { mutableStateOf<String?>(null) }
    var useGamingBackdrop by remember { mutableStateOf(isThumbnailMode) }
    var aspectRatio by remember {
        mutableStateOf(if (isThumbnailMode) AspectRatioPreset.HORIZONTAL_16_9 else AspectRatioPreset.SQUARE_1_1)
    }
    var style by remember { mutableStateOf(VideoTemplateStyle.NEON_PULSE) }
    var headline by remember {
        mutableStateOf(if (isThumbnailMode) "EPIC CLUTCH MOMENT!" else "NEW POST LIVE")
    }
    var caption by remember {
        mutableStateOf(if (isThumbnailMode) "smooth ff gaming • smooth_ff009" else "Daily creator update — drop a comment below")
    }
    var hashtags by remember { mutableStateOf("#AISocialCreator #SmoothFF #Creator") }
    var includeWatermark by remember { mutableStateOf(true) }

    val fallbackDrawable = remember(useGamingBackdrop) {
        if (useGamingBackdrop) R.drawable.img_thumb_gaming else R.drawable.img_thumb_vlog
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) sourceUri = uri.toString()
    }

    LaunchedEffect(sourceUri, fallbackDrawable, aspectRatio, style, headline, caption, includeWatermark) {
        delay(150L)
        viewModel.renderPhotoPreview(
            sourceUri = sourceUri,
            fallbackDrawableRes = fallbackDrawable,
            aspectRatio = aspectRatio,
            style = style,
            headline = headline,
            caption = caption,
            includeWatermark = includeWatermark
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = if (isThumbnailMode) "Thumbnail Creator" else "Photo Creator",
            subtitle = if (isThumbnailMode) "16:9 YouTube cover studio" else "Social photo cards & watermark",
            onBack = onBack,
            trailing = {
                HonestBadge(
                    if (isThumbnailMode) "16:9 PNG" else "LOCAL PNG",
                    if (isThumbnailMode) AmberWarning else CyberMagenta
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Preview Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, VoidBorder, RoundedCornerShape(18.dp))
                        .background(VoidSurfaceHigh)
                        .aspectRatio(aspectRatio.ratioFloat.coerceIn(0.6f, 1.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Rendered creator graphic preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Filled.Preview, null, tint = NeonViolet)
                    }
                }
            }

            // Source Media Controls
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Background Source", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("photo_pick_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonViolet)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery Photo")
                        }
                        OutlinedButton(
                            onClick = {
                                sourceUri = null
                                useGamingBackdrop = true
                            }
                        ) { Text("Neon Gaming") }
                        OutlinedButton(
                            onClick = {
                                sourceUri = null
                                useGamingBackdrop = false
                            }
                        ) { Text("Vlog Mood") }
                    }
                }
            }

            // Text & Template Controls
            item {
                NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Text, Template & Size", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = headline,
                        onValueChange = { headline = it },
                        label = { Text("Headline Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Caption / Subtitle") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hashtags,
                        onValueChange = { hashtags = it },
                        label = { Text("Hashtags (for queue)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = aspectRatio == preset,
                                onClick = { aspectRatio = preset },
                                label = { Text("${preset.ratioLabel} ${preset.label}") }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoTemplateStyle.entries.forEach { tpl ->
                            FilterChip(
                                selected = style == tpl,
                                onClick = { style = tpl },
                                label = { Text(tpl.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Watermark Toggle", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Adds subtle AI SOCIAL CREATOR tag", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Switch(checked = includeWatermark, onCheckedChange = { includeWatermark = it })
                    }
                }
            }

            // Export Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeonPrimaryButton(
                        text = "Save PNG & Send to Approval",
                        icon = Icons.Filled.CheckCircle,
                        onClick = {
                            viewModel.exportPhotoAndQueue(
                                sourceUri = sourceUri,
                                fallbackDrawableRes = fallbackDrawable,
                                aspectRatio = aspectRatio,
                                style = style,
                                headline = headline,
                                caption = caption,
                                hashtags = hashtags,
                                includeWatermark = includeWatermark,
                                isThumbnail = isThumbnailMode,
                                queueForApproval = true,
                                platform = if (isThumbnailMode) TargetPlatform.YOUTUBE else TargetPlatform.BOTH
                            )
                            onOpenApprovalCenter()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("photo_export_queue_btn")
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.exportPhotoAndQueue(
                                sourceUri = sourceUri,
                                fallbackDrawableRes = fallbackDrawable,
                                aspectRatio = aspectRatio,
                                style = style,
                                headline = headline,
                                caption = caption,
                                hashtags = hashtags,
                                includeWatermark = includeWatermark,
                                isThumbnail = isThumbnailMode,
                                queueForApproval = false
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, null, tint = NeonCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Only to Pictures", color = NeonCyan)
                    }
                }
            }
        }
    }
}
