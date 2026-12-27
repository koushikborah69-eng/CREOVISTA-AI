package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.DashboardSummary
import com.example.ui.components.HonestBadge
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusDot
import com.example.ui.navigation.NavRoutes
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import com.example.ui.theme.VoidBorder
import com.example.ui.theme.VoidSurface
import com.example.ui.theme.VoidSurfaceHigh

private data class StudioTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val route: String,
    val tag: String? = null
)

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    onNavigate: (String) -> Unit
) {
    val creationTools = listOf(
        StudioTile("One-Click Video", "Photo & clip reel maker", Icons.Filled.AutoAwesome, NeonCyan, NavRoutes.ONE_CLICK_VIDEO, "MEDIA3"),
        StudioTile("Video Editor", "Trim, split, merge, speed", Icons.Filled.ContentCut, NeonViolet, NavRoutes.VIDEO_EDITOR, "MP4"),
        StudioTile("Photo Creator", "Social cards & watermark", Icons.Filled.Image, CyberMagenta, NavRoutes.PHOTO_CREATOR),
        StudioTile("Thumbnail Creator", "YouTube 16:9 covers", Icons.Filled.Wallpaper, AmberWarning, NavRoutes.THUMBNAIL_CREATOR)
    )

    val writingTools = listOf(
        StudioTile("Caption Generator", "HI / AS / EN templates", Icons.Filled.EditNote, NeonCyan, NavRoutes.CAPTION_GENERATOR, "TEMPLATE"),
        StudioTile("Hashtag Generator", "Targeted tag sets", Icons.Filled.Tag, NeonViolet, NavRoutes.HASHTAG_GENERATOR, "TEMPLATE"),
        StudioTile("Script Writer", "Hook to CTA scripts", Icons.Filled.Description, CyberMagenta, NavRoutes.SCRIPT_WRITER, "TEMPLATE"),
        StudioTile("Voice Studio", "Built-in Android TTS", Icons.Filled.RecordVoiceOver, MintSuccess, NavRoutes.VOICE_STUDIO, "OFFLINE")
    )

    val publishingTools = listOf(
        StudioTile("AI Chat Assistant", "Text + voice creator commands", Icons.Filled.AutoAwesome, NeonCyan, NavRoutes.AI_CHAT, "FREE"),
        StudioTile("Account Manager", "YT, FB Pages & IG status", Icons.Filled.Settings, NeonViolet, NavRoutes.ACCOUNT_MANAGER, "OAUTH"),
        StudioTile("YouTube Studio", if (summary.youtubeConnected) "Connected" else "OAuth Not Connected", Icons.Filled.PlayArrow, CyberMagenta, NavRoutes.YOUTUBE_STUDIO),
        StudioTile("Facebook Studio", if (summary.facebookPageConnected) summary.facebookPageName else "Pages API + Profile", Icons.Filled.Share, NeonCyan, NavRoutes.FACEBOOK_STUDIO),
        StudioTile("Instagram Studio", if (summary.instagramConnected) summary.instagramHandle else "Creator / Business", Icons.Filled.Image, CyberMagenta, NavRoutes.INSTAGRAM_STUDIO),
        StudioTile("Auto Pilot", "Daily local draft queue", Icons.Filled.AutoMode, AmberWarning, NavRoutes.AUTO_PILOT),
        StudioTile("Approval Center", "${summary.pendingApprovals} waiting review", Icons.Filled.CheckCircle, MintSuccess, NavRoutes.APPROVAL_CENTER),
        StudioTile("Analytics", "Real API insights & trends", Icons.Filled.Analytics, NeonViolet, NavRoutes.ANALYTICS),
        StudioTile("Settings", "Privacy, AI key & storage", Icons.Filled.Settings, TextSecondary, NavRoutes.SETTINGS)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Hero Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        1.dp,
                        Brush.horizontalGradient(listOf(NeonViolet.copy(alpha = 0.6f), NeonCyan.copy(alpha = 0.45f))),
                        RoundedCornerShape(24.dp)
                    )
                    .background(VoidSurface)
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_hero_studio)
                } else null

                AsyncImage(
                    model = R.drawable.img_hero_studio,
                    contentDescription = "AI Social Creator Studio banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    VoidBg.copy(alpha = 0.94f),
                                    VoidBg.copy(alpha = 0.72f),
                                    VoidBg.copy(alpha = 0.25f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HonestBadge(text = "FREE-ONLY • OFFLINE READY", accentColor = NeonCyan)
                        StatusDot(
                            color = if (summary.autoPilotEnabled) MintSuccess else TextMuted,
                            label = if (summary.autoPilotEnabled) "Auto Pilot ON" else "Manual"
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "AI SOCIAL CREATOR",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Hindi • Assamese • English creator suite with explicit approval",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(NeonViolet, CyberMagenta)))
                                .clickable { onNavigate(NavRoutes.ONE_CLICK_VIDEO) }
                                .testTag("hero_create_video_btn")
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.MovieCreation, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Create Video", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .background(VoidSurfaceHigh.copy(alpha = 0.8f))
                                .clickable { onNavigate(NavRoutes.APPROVAL_CENTER) }
                                .testTag("hero_approval_btn")
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                "Queue (${summary.pendingApprovals})",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonCyan
                            )
                        }
                    }
                }
            }
        }

        // Local Queue Metrics Strip (100% real Room data)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    MiniStatCard("Drafts", summary.totalDrafts.toString(), NeonViolet) {
                        onNavigate(NavRoutes.CAPTION_GENERATOR)
                    }
                }
                item {
                    MiniStatCard("Pending", summary.pendingApprovals.toString(), AmberWarning) {
                        onNavigate(NavRoutes.APPROVAL_CENTER)
                    }
                }
                item {
                    MiniStatCard("Approved", summary.approvedItems.toString(), MintSuccess) {
                        onNavigate(NavRoutes.APPROVAL_CENTER)
                    }
                }
                item {
                    MiniStatCard("Projects", summary.mediaProjects.toString(), NeonCyan) {
                        onNavigate(NavRoutes.VIDEO_EDITOR)
                    }
                }
                item {
                    MiniStatCard("Shared/Pub", summary.sharedOrPublished.toString(), CyberMagenta) {
                        onNavigate(NavRoutes.ANALYTICS)
                    }
                }
            }
        }

        // Video & Photo Studio
        item {
            SectionHeader("Media Studios", "Open Hub") { onNavigate(NavRoutes.CREATE_HUB) }
        }
        item {
            StudioGrid(creationTools, onNavigate)
        }

        // Multilingual Content & Voice (Offline Templates / TTS)
        item {
            SectionHeader("Templates & Voice Studio")
        }
        item {
            StudioGrid(writingTools, onNavigate)
        }

        // Automation, Approval & Publishing
        item {
            SectionHeader("Workflow & Channels")
        }
        item {
            StudioGrid(publishingTools, onNavigate)
        }
    }
}

@Composable
private fun MiniStatCard(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    NeonGlassCard(
        modifier = Modifier.width(104.dp),
        borderColor = accent.copy(alpha = 0.35f),
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioGrid(
    tiles: List<StudioTile>,
    onNavigate: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { tile ->
                    StudioTileCard(
                        tile = tile,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(tile.route) }
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StudioTileCard(
    tile: StudioTile,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    NeonGlassCard(
        modifier = modifier.testTag("tile_${tile.route}"),
        borderColor = VoidBorder,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tile.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.title,
                    tint = tile.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (tile.tag != null) {
                Text(
                    text = tile.tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = tile.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(tile.accent.copy(alpha = 0.12f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = tile.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = tile.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CreateHubScreen(onNavigate: (String) -> Unit) {
    val items = listOf(
        StudioTile("One-Click Video Create", "Pick photos/videos, pick template, TTS voice, export MP4", Icons.Filled.AutoAwesome, NeonCyan, NavRoutes.ONE_CLICK_VIDEO, "MEDIA3"),
        StudioTile("Video Editor", "Trim, split, merge, reorder, speed, mute, overlays", Icons.Filled.ContentCut, NeonViolet, NavRoutes.VIDEO_EDITOR, "EDITOR"),
        StudioTile("Photo Creator", "Social aspect ratios, text, templates & watermark", Icons.Filled.Image, CyberMagenta, NavRoutes.PHOTO_CREATOR, "PNG"),
        StudioTile("Thumbnail Creator", "Gaming & vlog 16:9 YouTube covers", Icons.Filled.Wallpaper, AmberWarning, NavRoutes.THUMBNAIL_CREATOR, "16:9"),
        StudioTile("Caption Generator", "Offline Hindi, Assamese & English captions", Icons.Filled.EditNote, NeonCyan, NavRoutes.CAPTION_GENERATOR, "TEMPLATE"),
        StudioTile("Hashtag Generator", "Targeted social hashtag clusters", Icons.Filled.Tag, NeonViolet, NavRoutes.HASHTAG_GENERATOR, "TEMPLATE"),
        StudioTile("Script Writer", "Structured 60-second short scripts + cues", Icons.Filled.Description, CyberMagenta, NavRoutes.SCRIPT_WRITER, "TEMPLATE"),
        StudioTile("Voice Studio", "Free Android TTS playback & WAV export", Icons.Filled.RecordVoiceOver, MintSuccess, NavRoutes.VOICE_STUDIO, "TTS")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Create Studio", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(
                "All video, photo, audio, and template tools work offline without paid API keys.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        items(items) { tool ->
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = tool.accent.copy(alpha = 0.35f),
                onClick = { onNavigate(tool.route) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tool.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tool.icon, null, tint = tool.accent, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(tool.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            tool.tag?.let { HonestBadge(it, tool.accent) }
                        }
                        Text(tool.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
    }
}
