package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "content_drafts")
data class ContentDraft(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val hashtags: String,
    val languageCode: String,
    val category: String,
    val contentKind: String,
    val targetPlatform: String,
    val sourceType: String = "OFFLINE_TEMPLATE",
    val topic: String = "",
    val mediaUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_projects")
data class MediaProject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val projectType: String, // ONE_CLICK_VIDEO, VIDEO_EDITOR, PHOTO, THUMBNAIL
    val aspectRatio: String,
    val templateStyle: String,
    val languageCode: String,
    val overlayText: String = "",
    val subtitleScript: String = "",
    val bgMusicUri: String? = null,
    val voiceoverPath: String? = null,
    val exportedOutputPath: String? = null,
    val exportedMediaUri: String? = null,
    val thumbnailPath: String? = null,
    val exportStatus: String = "DRAFT",
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_assets")
data class MediaAsset(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val uriString: String,
    val label: String,
    val isVideo: Boolean,
    val orderIndex: Int,
    val durationMs: Long = 3500L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 3500L,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false
)

@Entity(tableName = "approval_items")
data class ApprovalItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val draftId: Long? = null,
    val projectId: Long? = null,
    val title: String,
    val caption: String,
    val hashtags: String,
    val platform: String, // YOUTUBE, FACEBOOK, FACEBOOK_PAGE, INSTAGRAM, BOTH, ALL_PLATFORMS
    val mediaType: String, // VIDEO, PHOTO, TEXT
    val mediaUri: String? = null,
    val thumbnailUri: String? = null,
    val languageCode: String = "en",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED, SHARED, PUBLISHED, FAILED
    val sourceLabel: String = "Offline Template",
    val createdByAutoPilot: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long? = null
)

@Entity(tableName = "publishing_records")
data class PublishingRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val approvalItemId: Long? = null,
    val platform: String,
    val action: String, // APPROVE, REJECT, EDIT, SHARE_INTENT, YOUTUBE_UPLOAD, FACEBOOK_PAGE_PUBLISH, INSTAGRAM_PUBLISH, EXPORT_MP4, EXPORT_PHOTO
    val status: String, // SUCCESS, FAILED, USER_ACTION_REQUIRED
    val remoteVideoId: String? = null,
    val remoteUrl: String? = null,
    val localOutputPath: String? = null,
    val detailMessage: String,
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "auto_pilot_settings")
data class AutoPilotSettings(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = false,
    val dailyItemCount: Int = 3,
    val includeHindi: Boolean = true,
    val includeAssamese: Boolean = true,
    val includeEnglish: Boolean = true,
    val categoriesCsv: String = "ALL",
    val reminderHour: Int = 10,
    val reminderMinute: Int = 0,
    val requireExplicitApproval: Boolean = true,
    val lastRunAt: Long? = null,
    val lastRunSummary: String = "Not run yet"
)

@Entity(tableName = "connected_accounts")
data class ConnectedAccount(
    @PrimaryKey val platform: String, // YOUTUBE, FACEBOOK, FACEBOOK_PAGE, INSTAGRAM
    val accountDisplayName: String,
    val handleOrMode: String,
    val isConnected: Boolean = false,
    val oauthClientId: String = "",
    val channelId: String? = null,
    val lastSyncAt: Long? = null,
    val statusMessage: String = "Not connected",
    val subscriberCountAvailable: Boolean = false,
    val subscriberCount: Long? = null,
    val videoCount: Long? = null,
    val viewCount: Long? = null,
    val tokenExpiresAt: Long? = null,
    val accountType: String = "",
    val followersOrReachLabel: String = "",
    val recentSummaryJson: String = ""
)

@Entity(tableName = "content_templates")
data class ContentTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val languageCode: String,
    val category: String,
    val contentKind: String,
    val titlePattern: String,
    val bodyPattern: String,
    val hashtagsPattern: String,
    val isBuiltIn: Boolean = true
)

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // USER, ASSISTANT
    val text: String,
    val sourceLabel: String = "Offline Rule Engine",
    val actionRoute: String? = null,
    val actionLabel: String? = null,
    val statusBadge: String = "INFO", // INFO, DONE, NEEDS_SETUP, ERROR
    val createdAt: Long = System.currentTimeMillis()
)
