package com.example.domain.model

enum class CreatorLanguage(val code: String, val displayName: String, val bcp47: String) {
    ENGLISH("en", "English", "en-IN"),
    HINDI("hi", "हिन्दी (Hindi)", "hi-IN"),
    ASSAMESE("as", "অসমীয়া (Assamese)", "as-IN");

    companion object {
        fun fromCode(code: String): CreatorLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class ContentCategory(val displayName: String) {
    ALL("All Categories"),
    GAMING("Gaming"),
    COMEDY("Comedy"),
    VLOG("Vlog"),
    MOTIVATION("Motivation"),
    TECH("Tech"),
    FESTIVAL("Culture & Festival"),
    TUTORIAL("Tips & Tutorial");

    companion object {
        fun fromName(name: String): ContentCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GAMING
    }
}

enum class TargetPlatform(val displayName: String) {
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook Profile"),
    FACEBOOK_PAGE("Facebook Page"),
    INSTAGRAM("Instagram Professional"),
    BOTH("YouTube & Facebook"),
    ALL_PLATFORMS("YouTube, Instagram & Facebook");

    companion object {
        fun fromName(name: String): TargetPlatform =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BOTH
    }
}

enum class ApprovalStatus(val displayName: String) {
    DRAFT("Draft"),
    PENDING("Pending Approval"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SHARED("Shared via Intent"),
    PUBLISHED("Published"),
    FAILED("Failed");

    companion object {
        fun fromName(name: String): ApprovalStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PENDING
    }
}

enum class MediaType(val displayName: String) {
    VIDEO("Video (MP4)"),
    PHOTO("Photo (PNG)"),
    TEXT("Text Post")
}

enum class AspectRatioPreset(
    val label: String,
    val ratioLabel: String,
    val width: Int,
    val height: Int
) {
    VERTICAL_9_16("Reels / Shorts", "9:16", 1080, 1920),
    HORIZONTAL_16_9("YouTube Video", "16:9", 1920, 1080),
    SQUARE_1_1("Feed Post", "1:1", 1080, 1080),
    PORTRAIT_4_5("Facebook / IG", "4:5", 1080, 1350);

    val ratioFloat: Float get() = width.toFloat() / height.toFloat()
}

enum class VideoTemplateStyle(val displayName: String, val subtitle: String, val filterName: String) {
    NEON_PULSE("Neon Pulse", "Bold cyber gaming vibe", "VIVID"),
    CLEAN_MINIMAL("Clean Minimal", "Sharp modern creator look", "NATURAL"),
    WARM_STORY("Warm Story", "Smooth vlog contrast", "WARM"),
    DARK_CINEMA("Dark Cinema", "High-contrast dramatic tone", "CINEMA")
}

enum class ContentKind(val displayName: String) {
    CAPTION("Post Caption"),
    SCRIPT("Video Script"),
    HASHTAGS("Hashtags"),
    TITLE("Video Title"),
    DESCRIPTION("Description"),
    IDEAS("Short-Form Ideas"),
    PHOTO_TEXT("Photo Post Text")
}

data class VideoClipItem(
    val id: String,
    val uriString: String,
    val label: String,
    val isVideo: Boolean,
    val durationMs: Long = 3500L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 3500L,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false
) {
    val effectiveDurationMs: Long
        get() = (((trimEndMs - trimStartMs).coerceAtLeast(500L)) / speed.coerceIn(0.25f, 4.0f)).toLong()
}

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class MediaAnalysisSummary(
    val clipCount: Int,
    val videoCount: Int,
    val photoCount: Int,
    val totalDurationMs: Long,
    val recommendedAspect: AspectRatioPreset,
    val suggestedHook: String,
    val pacingLabel: String
)

data class VoiceOption(
    val name: String,
    val localeTag: String,
    val displayLabel: String,
    val isMaleCandidate: Boolean,
    val genderKnown: Boolean,
    val isOffline: Boolean
)

data class RecentMediaStat(
    val id: String,
    val platform: String,
    val title: String,
    val publishedAt: String,
    val views: Long?,
    val likes: Long?,
    val comments: Long?,
    val permalink: String? = null
)

data class PlatformInsightReport(
    val platform: String,
    val accountTitle: String,
    val isConnected: Boolean,
    val primaryMetricLabel: String,
    val primaryMetricValue: Long?,
    val secondaryMetricLabel: String,
    val secondaryMetricValue: Long?,
    val contentCountLabel: String,
    val contentCount: Long?,
    val engagementRateLabel: String,
    val bestContentTitle: String?,
    val bestContentViews: Long?,
    val trendSummary: String,
    val suggestions: List<String>,
    val recommendedSchedule: String,
    val recentMedia: List<RecentMediaStat>,
    val honestyNote: String
)

sealed interface ExportState {
    data object Idle : ExportState
    data class Preparing(val message: String) : ExportState
    data class Exporting(val progressPercent: Int, val stage: String) : ExportState
    data class Success(
        val outputPath: String,
        val mediaStoreUri: String?,
        val thumbnailPath: String? = null,
        val message: String
    ) : ExportState
    data class Error(val message: String, val technicalDetail: String? = null) : ExportState
    data object Cancelled : ExportState
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class GeneratedContentResult(
    val kind: ContentKind,
    val language: CreatorLanguage,
    val category: ContentCategory,
    val topic: String,
    val title: String,
    val body: String,
    val hashtags: String,
    val keywords: String = "",
    val subtitleCues: List<SubtitleCue> = emptyList(),
    val sourceLabel: String = "Offline Template"
)

data class DashboardSummary(
    val totalDrafts: Int = 0,
    val pendingApprovals: Int = 0,
    val approvedItems: Int = 0,
    val rejectedItems: Int = 0,
    val sharedOrPublished: Int = 0,
    val mediaProjects: Int = 0,
    val autoPilotEnabled: Boolean = false,
    val youtubeConnected: Boolean = false,
    val youtubeChannelName: String = "smooth ff gaming (smooth_ff009)",
    val facebookPageConnected: Boolean = false,
    val facebookPageName: String = "No Facebook Page connected",
    val instagramConnected: Boolean = false,
    val instagramHandle: String = "Instagram Professional not connected"
)
