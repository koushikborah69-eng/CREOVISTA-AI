package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entities.ApprovalItem
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.MediaType
import com.example.ui.CreatorViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HonestBadge
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioTopBar
import com.example.ui.components.statusAccentColor
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ApprovalCenterScreen(
    viewModel: CreatorViewModel,
    onBack: (() -> Unit)? = null,
    onOpenYouTube: () -> Unit,
    onOpenGenerator: () -> Unit
) {
    val items by viewModel.approvals.collectAsStateWithLifecycle()
    val history by viewModel.publishingRecords.collectAsStateWithLifecycle()

    var filterStatus by remember { mutableStateOf("ALL") }
    var editingItem by remember { mutableStateOf<ApprovalItem?>(null) }

    val filtered = remember(items, filterStatus) {
        if (filterStatus == "ALL") items
        else items.filter { it.status.equals(filterStatus, ignoreCase = true) }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
    ) {
        StudioTopBar(
            title = "Approval Center",
            subtitle = "Explicit review required before sharing",
            onBack = onBack,
            trailing = { HonestBadge("${items.size} ITEMS", NeonCyan) }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL", "PENDING", "APPROVED", "SHARED", "PUBLISHED", "REJECTED").forEach { st ->
                        FilterChip(
                            selected = filterStatus == st,
                            onClick = { filterStatus = st },
                            label = { Text(st) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Inbox,
                        title = "No Items in Queue",
                        message = "Generate a caption/script, export a video/photo, or run Auto Pilot to fill your review queue.",
                        actionLabel = "Open Caption Generator",
                        onAction = onOpenGenerator
                    )
                }
            } else {
                items(filtered, key = { "approval_${it.id}" }) { item ->
                    val statusColor = statusAccentColor(item.status)
                    val isReadyToShare = item.status == ApprovalStatus.APPROVED.name ||
                        item.status == ApprovalStatus.SHARED.name ||
                        item.status == ApprovalStatus.PUBLISHED.name
                    NeonGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("approval_card_${item.id}"),
                        borderColor = statusColor.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HonestBadge(item.status, statusColor)
                                HonestBadge(item.mediaType, NeonViolet)
                            }
                            Text(
                                dateFormatter.format(Date(item.createdAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Preview thumbnail if available
                        val previewPath = item.thumbnailUri ?: item.mediaUri
                        if (!previewPath.isNullOrBlank() && item.mediaType != MediaType.TEXT.name) {
                            val model: Any = if (previewPath.startsWith("content://")) {
                                previewPath
                            } else {
                                File(previewPath.removePrefix("file://"))
                            }
                            AsyncImage(
                                model = model,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        Text(item.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(item.caption, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        if (item.hashtags.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(item.hashtags, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Platform: ${item.platform} • Lang: ${item.languageCode.uppercase()} • ${item.sourceLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )

                        Spacer(Modifier.height(10.dp))

                        // Action row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isReadyToShare) {
                                Button(
                                    onClick = { viewModel.approveItem(item) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("approve_btn_${item.id}")
                                ) {
                                    Icon(Icons.Filled.Check, null, tint = VoidBg)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve", color = VoidBg)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.rejectItem(item) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Close, null, tint = CoralError)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject", color = CoralError)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val mType = runCatching { MediaType.valueOf(item.mediaType) }
                                            .getOrDefault(MediaType.TEXT)
                                        viewModel.shareToFacebook(
                                            captionAndHashtags = "${item.title}\n\n${item.caption}\n\n${item.hashtags}",
                                            mediaUriOrPath = item.mediaUri,
                                            mediaType = mType,
                                            approvalItemId = item.id
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("FB", color = VoidBg)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val mType = runCatching { MediaType.valueOf(item.mediaType) }
                                            .getOrDefault(MediaType.TEXT)
                                        viewModel.shareToInstagram(
                                            captionAndHashtags = "${item.title}\n\n${item.caption}\n\n${item.hashtags}",
                                            mediaUriOrPath = item.mediaUri,
                                            mediaType = mType,
                                            approvalItemId = item.id
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("IG", color = NeonViolet)
                                }
                                OutlinedButton(
                                    onClick = onOpenYouTube,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("YT", color = NeonCyan)
                                }
                            }
                            IconButton(onClick = { editingItem = item }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit item", tint = TextPrimary)
                            }
                            IconButton(onClick = { viewModel.deleteApprovalItem(item) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete item", tint = CoralError)
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    SectionHeader("Local Action History")
                }
                items(history.take(15), key = { "history_${it.id}" }) { rec ->
                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.History, null, tint = statusAccentColor(rec.status))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${rec.action} • ${rec.platform} (${rec.status})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Text(rec.detailMessage, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text(
                                    dateFormatter.format(Date(rec.recordedAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editCaption by remember(target.id) { mutableStateOf(target.caption) }
        var editTags by remember(target.id) { mutableStateOf(target.hashtags) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Edit Queue Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editCaption,
                        onValueChange = { editCaption = it },
                        label = { Text("Caption") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editTags,
                        onValueChange = { editTags = it },
                        label = { Text("Hashtags") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.editApprovalItem(target, editTitle, editCaption, editTags)
                        editingItem = null
                    }
                ) { Text("Save (Reset Pending)") }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("Cancel") }
            }
        )
    }
}
