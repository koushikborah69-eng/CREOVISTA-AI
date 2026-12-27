package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entities.ApprovalItem
import com.example.data.local.entities.AutoPilotSettings
import com.example.data.local.entities.ChatMessage
import com.example.data.local.entities.ConnectedAccount
import com.example.data.local.entities.ContentDraft
import com.example.data.local.entities.MediaAsset
import com.example.data.local.entities.MediaProject
import com.example.data.local.entities.PublishingRecord
import com.example.domain.engine.AssistantCommandEngine
import com.example.domain.engine.AssistantIntent
import com.example.domain.engine.ChannelAnalyticsAnalyzer
import com.example.domain.engine.TemplateContentEngine
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentKind
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.DashboardSummary
import com.example.domain.model.ExportState
import com.example.domain.model.GeneratedContentResult
import com.example.domain.model.MediaType
import com.example.domain.model.PlatformInsightReport
import com.example.domain.model.RecentMediaStat
import com.example.domain.model.TargetPlatform
import com.example.domain.model.VideoClipItem
import com.example.domain.model.VideoTemplateStyle
import com.example.media.PhotoExportResult
import com.example.media.TtsUiStatus
import com.example.platform.FacebookPageInfo
import com.example.platform.FacebookShareHelper
import com.example.platform.InstagramShareHelper
import com.example.platform.YouTubeUploadResult
import com.example.ui.navigation.NavRoutes
import com.example.worker.AutoPilotWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CreatorViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    val tokenStore = container.tokenStore
    val videoEngine = container.videoEngine
    val photoEngine = container.photoEngine
    val ttsEngine = container.ttsEngine
    val voiceRecorder = container.voiceRecorder
    val youtubeClient = container.youtubeClient
    val facebookGraphClient = container.facebookGraphClient
    val instagramGraphClient = container.instagramGraphClient
    val optionalAiClient = container.optionalAiClient

    val dashboardSummary: StateFlow<DashboardSummary> = repo.dashboardSummary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val drafts: StateFlow<List<ContentDraft>> = repo.drafts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<MediaProject>> = repo.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val approvals: StateFlow<List<ApprovalItem>> = repo.approvals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val publishingRecords: StateFlow<List<PublishingRecord>> = repo.publishingRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autoPilotSettings: StateFlow<AutoPilotSettings?> = repo.autoPilotSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoPilotSettings())

    val connectedAccounts: StateFlow<List<ConnectedAccount>> = repo.connectedAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessage>> = repo.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportState: StateFlow<ExportState> = videoEngine.exportState
    val ttsStatus: StateFlow<TtsUiStatus> = ttsEngine.status

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _lastGeneratedContent = MutableStateFlow<GeneratedContentResult?>(null)
    val lastGeneratedContent: StateFlow<GeneratedContentResult?> = _lastGeneratedContent.asStateFlow()

    private val _lastPhotoPreview = MutableStateFlow<Bitmap?>(null)
    val lastPhotoPreview: StateFlow<Bitmap?> = _lastPhotoPreview.asStateFlow()

    private val _lastPhotoExport = MutableStateFlow<PhotoExportResult?>(null)
    val lastPhotoExport: StateFlow<PhotoExportResult?> = _lastPhotoExport.asStateFlow()

    private val _youtubeUploadProgress = MutableStateFlow<Int?>(null)
    val youtubeUploadProgress: StateFlow<Int?> = _youtubeUploadProgress.asStateFlow()

    private val _lastYouTubeUpload = MutableStateFlow<YouTubeUploadResult?>(null)
    val lastYouTubeUpload: StateFlow<YouTubeUploadResult?> = _lastYouTubeUpload.asStateFlow()

    private val _youtubeRecentVideos = MutableStateFlow<List<RecentMediaStat>>(emptyList())
    val youtubeRecentVideos: StateFlow<List<RecentMediaStat>> = _youtubeRecentVideos.asStateFlow()

    private val _facebookPages = MutableStateFlow<List<FacebookPageInfo>>(emptyList())
    val facebookPages: StateFlow<List<FacebookPageInfo>> = _facebookPages.asStateFlow()

    private val _facebookRecentPosts = MutableStateFlow<List<RecentMediaStat>>(emptyList())
    val facebookRecentPosts: StateFlow<List<RecentMediaStat>> = _facebookRecentPosts.asStateFlow()

    private val _facebookInsightNote = MutableStateFlow<String?>(null)
    val facebookInsightNote: StateFlow<String?> = _facebookInsightNote.asStateFlow()

    private val _instagramRecentMedia = MutableStateFlow<List<RecentMediaStat>>(emptyList())
    val instagramRecentMedia: StateFlow<List<RecentMediaStat>> = _instagramRecentMedia.asStateFlow()

    private val _instagramInsightNote = MutableStateFlow<String?>(null)
    val instagramInsightNote: StateFlow<String?> = _instagramInsightNote.asStateFlow()

    private val _isChatProcessing = MutableStateFlow(false)
    val isChatProcessing: StateFlow<Boolean> = _isChatProcessing.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _recordedVoicePath = MutableStateFlow<String?>(null)
    val recordedVoicePath: StateFlow<String?> = _recordedVoicePath.asStateFlow()

    val platformInsightReports: StateFlow<List<PlatformInsightReport>> = combine(
        connectedAccounts,
        youtubeRecentVideos,
        facebookRecentPosts,
        instagramRecentMedia,
        facebookInsightNote
    ) { accounts, ytRecent, fbRecent, igRecent, fbNote ->
        val ytAcc = accounts.firstOrNull { it.platform == "YOUTUBE" }
        val fbPageAcc = accounts.firstOrNull { it.platform == "FACEBOOK_PAGE" }
        val igAcc = accounts.firstOrNull { it.platform == "INSTAGRAM" }
        listOf(
            ChannelAnalyticsAnalyzer.buildReport(ytAcc, "YOUTUBE", ytRecent),
            ChannelAnalyticsAnalyzer.buildReport(fbPageAcc, "FACEBOOK_PAGE", fbRecent, fbNote),
            ChannelAnalyticsAnalyzer.buildReport(igAcc, "INSTAGRAM", igRecent, _instagramInsightNote.value)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearToast() {
        _statusToast.value = null
    }

    fun showMessage(msg: String) {
        _statusToast.value = msg
    }

    // ---- Content Generator (Offline Templates / Rule-Based) ----
    fun generateContent(
        topic: String,
        language: CreatorLanguage,
        category: ContentCategory,
        kind: ContentKind
    ) {
        viewModelScope.launch {
            val result = repo.generateFromTemplate(topic, language, category, kind)
            _lastGeneratedContent.value = result
        }
    }

    suspend fun generateInlineResult(
        topic: String,
        language: CreatorLanguage,
        category: ContentCategory,
        kind: ContentKind
    ): GeneratedContentResult = repo.generateFromTemplate(topic, language, category, kind)

    fun saveGeneratedToQueue(
        result: GeneratedContentResult,
        platform: TargetPlatform,
        sendToApproval: Boolean
    ) {
        viewModelScope.launch {
            val draftId = repo.saveDraft(
                ContentDraft(
                    title = result.title,
                    body = result.body,
                    hashtags = result.hashtags,
                    languageCode = result.language.code,
                    category = result.category.name,
                    contentKind = result.kind.name,
                    targetPlatform = platform.name,
                    sourceType = "OFFLINE_TEMPLATE",
                    topic = result.topic
                )
            )
            if (sendToApproval) {
                repo.queueDraftForApproval(
                    title = result.title,
                    caption = result.body,
                    hashtags = result.hashtags,
                    platform = platform,
                    mediaType = if (result.kind == ContentKind.PHOTO_TEXT) MediaType.PHOTO else MediaType.TEXT,
                    language = result.language,
                    draftId = draftId,
                    sourceLabel = result.sourceLabel
                )
                _statusToast.value = "Saved draft & queued for explicit approval."
            } else {
                _statusToast.value = "Saved offline draft locally."
            }
        }
    }

    fun prepareThreePlatformPack(
        topic: String,
        language: CreatorLanguage,
        category: ContentCategory,
        mediaType: MediaType = MediaType.TEXT,
        mediaUri: String? = null,
        thumbnailUri: String? = null
    ) {
        viewModelScope.launch {
            val ids = repo.prepareThreePlatformPack(
                topic = topic,
                language = language,
                category = category,
                mediaType = mediaType,
                mediaUri = mediaUri,
                thumbnailUri = thumbnailUri
            )
            _statusToast.value = "Prepared ${ids.size} platform-specific drafts (YouTube, Instagram, Facebook) in Approval Center."
        }
    }

    // ---- AI Chat Assistant (Offline Rule Engine + Optional User-Key AI) ----
    fun sendChatPrompt(rawPrompt: String) {
        val text = rawPrompt.trim()
        if (text.isBlank()) return
        viewModelScope.launch {
            _isChatProcessing.value = true
            repo.saveChatMessage(ChatMessage(role = "USER", text = text, sourceLabel = "User"))
            try {
                val intent = AssistantCommandEngine.parse(text)
                when (intent) {
                    is AssistantIntent.CreateReelScript -> {
                        val res = repo.generateFromTemplate(intent.topic, intent.language, intent.category, ContentKind.SCRIPT)
                        val cap = repo.generateFromTemplate(intent.topic, intent.language, intent.category, ContentKind.CAPTION)
                        repo.queueDraftForApproval(
                            title = res.title,
                            caption = "${res.body}\n\nCaption:\n${cap.body}",
                            hashtags = res.hashtags,
                            platform = TargetPlatform.ALL_PLATFORMS,
                            mediaType = MediaType.VIDEO,
                            language = intent.language,
                            sourceLabel = "AI Chat (Rule-Based)"
                        )
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Prepared ${intent.language.displayName} ${intent.category.displayName} Reel script & queued for approval:\n\n${res.title}\n${res.body}\n\n${res.hashtags}\n\nKeywords: ${res.keywords}",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.ONE_CLICK_VIDEO,
                                actionLabel = "Open One-Click Video",
                                statusBadge = "DONE"
                            )
                        )
                    }
                    is AssistantIntent.PrepareThreePlatformPack -> {
                        repo.prepareThreePlatformPack(intent.topic, intent.language, intent.category)
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Created 3 separate drafts tailored for YouTube Shorts, Instagram Reels, and Facebook Page (${intent.language.displayName}, topic: ${intent.topic}). All require your explicit approval before publishing.",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.APPROVAL_CENTER,
                                actionLabel = "Review in Approval Center",
                                statusBadge = "DONE"
                            )
                        )
                    }
                    is AssistantIntent.PrepareTodaysContent -> {
                        val count = repo.prepareAutoPilotDailyQueue()
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Prepared $count draft(s) across your selected Auto Pilot languages and queued them in Approval Center. Nothing is published automatically.",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.APPROVAL_CENTER,
                                actionLabel = "Open Approval Center",
                                statusBadge = "DONE"
                            )
                        )
                    }
                    is AssistantIntent.AnalyzeChannel -> {
                        val reports = platformInsightReports.value
                        val targetReport = when (intent.platform) {
                            TargetPlatform.YOUTUBE -> reports.firstOrNull { it.platform == "YOUTUBE" }
                            TargetPlatform.INSTAGRAM -> reports.firstOrNull { it.platform == "INSTAGRAM" }
                            TargetPlatform.FACEBOOK_PAGE -> reports.firstOrNull { it.platform == "FACEBOOK_PAGE" }
                            else -> reports.firstOrNull { it.isConnected } ?: reports.firstOrNull()
                        }
                        val reply = if (targetReport == null || !targetReport.isConnected) {
                            "No connected official API account found for ${intent.platform?.displayName ?: "your channels"}. Connect YouTube, Facebook Page, or Instagram Professional in Account Manager to sync real metrics — I never fabricate analytics."
                        } else {
                            buildString {
                                append("${targetReport.accountTitle} (${targetReport.platform})\n")
                                append("${targetReport.primaryMetricLabel}: ${targetReport.primaryMetricValue ?: "Unavailable"}\n")
                                append("${targetReport.secondaryMetricLabel}: ${targetReport.secondaryMetricValue ?: "Unavailable"}\n")
                                append("Engagement: ${targetReport.engagementRateLabel}\n")
                                append("Trend: ${targetReport.trendSummary}\n")
                                targetReport.bestContentTitle?.let { append("Top recent content: $it\n") }
                                append("Next step: ${targetReport.suggestions.firstOrNull().orEmpty()}")
                            }
                        }
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = reply,
                                sourceLabel = "Real API Analyzer",
                                actionRoute = if (targetReport?.isConnected == true) NavRoutes.ANALYTICS else NavRoutes.ACCOUNT_MANAGER,
                                actionLabel = if (targetReport?.isConnected == true) "Open Analytics" else "Connect Account",
                                statusBadge = if (targetReport?.isConnected == true) "DONE" else "NEEDS_SETUP"
                            )
                        )
                    }
                    is AssistantIntent.PreparePlatformPost -> {
                        val res = repo.generateFromTemplate(intent.topic, intent.language, intent.category, ContentKind.CAPTION)
                        repo.queueDraftForApproval(
                            title = res.title,
                            caption = res.body,
                            hashtags = res.hashtags,
                            platform = intent.platform,
                            mediaType = MediaType.TEXT,
                            language = intent.language,
                            sourceLabel = "AI Chat (Rule-Based)"
                        )
                        val route = when (intent.platform) {
                            TargetPlatform.INSTAGRAM -> NavRoutes.INSTAGRAM_STUDIO
                            TargetPlatform.YOUTUBE -> NavRoutes.YOUTUBE_STUDIO
                            else -> NavRoutes.FACEBOOK_STUDIO
                        }
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Drafted a ${intent.platform.displayName} post and sent it to Approval Center:\n\n${res.title}\n${res.body}\n\n${res.hashtags}",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = route,
                                actionLabel = "Open ${intent.platform.displayName}",
                                statusBadge = "DONE"
                            )
                        )
                    }
                    is AssistantIntent.WriteCaptionsAndHashtags -> {
                        val res = repo.generateFromTemplate(intent.topic, intent.language, intent.category, ContentKind.CAPTION)
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "${res.title}\n\n${res.body}\n\nHashtags: ${res.hashtags}\nKeywords: ${res.keywords}",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.CAPTION_GENERATOR,
                                actionLabel = "Open Content Generator",
                                statusBadge = "DONE"
                            )
                        )
                    }
                    is AssistantIntent.GenerateThumbnail -> {
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Ready to design a 16:9 / 9:16 thumbnail for \"${intent.topic}\". Open Thumbnail Creator to pick a photo/template and export PNG.",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.THUMBNAIL_CREATOR,
                                actionLabel = "Open Thumbnail Creator",
                                statusBadge = "INFO"
                            )
                        )
                    }
                    AssistantIntent.OpenVideoEditor -> {
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Opening Video Editor to trim, reorder, mute, adjust speed, or export your local clips with Media3.",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.VIDEO_EDITOR,
                                actionLabel = "Open Video Editor",
                                statusBadge = "INFO"
                            )
                        )
                    }
                    AssistantIntent.OpenVoiceStudio -> {
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Open Voice Studio to check Assamese (as-IN), Hindi, and English voices, prefer a male voice, or record your own Assamese voiceover.",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.VOICE_STUDIO,
                                actionLabel = "Open Voice Studio",
                                statusBadge = "INFO"
                            )
                        )
                    }
                    AssistantIntent.OpenAccountManager -> {
                        repo.saveChatMessage(
                            ChatMessage(
                                role = "ASSISTANT",
                                text = "Connect or check YouTube, Facebook Profile/Pages, Instagram Professional, and optional AI keys inside Account Manager.",
                                sourceLabel = "Offline Rule Engine",
                                actionRoute = NavRoutes.ACCOUNT_MANAGER,
                                actionLabel = "Open Account Manager",
                                statusBadge = "INFO"
                            )
                        )
                    }
                    is AssistantIntent.GeneralHelp -> {
                        if (optionalAiClient.isConfigured()) {
                            optionalAiClient.generateReply(text)
                                .onSuccess { aiText ->
                                    repo.saveChatMessage(
                                        ChatMessage(
                                            role = "ASSISTANT",
                                            text = aiText,
                                            sourceLabel = "User-Configured AI",
                                            statusBadge = "DONE"
                                        )
                                    )
                                }
                                .onFailure { err ->
                                    repo.saveChatMessage(
                                        ChatMessage(
                                            role = "ASSISTANT",
                                            text = "${err.message}\n\nTry commands like: \"Create an Assamese comedy Reel\", \"Prepare a Facebook post\", \"Analyze my YouTube channel\", or \"Create separate versions for all three platforms\".",
                                            sourceLabel = "Offline Rule Engine",
                                            statusBadge = "ERROR"
                                        )
                                    )
                                }
                        } else {
                            repo.saveChatMessage(
                                ChatMessage(
                                    role = "ASSISTANT",
                                    text = "I'm running in free offline mode. Try:\n• \"Create an Assamese comedy Reel\"\n• \"Analyze my YouTube channel\"\n• \"Prepare a Facebook post\"\n• \"Generate a thumbnail\"\n• \"Write captions and hashtags\"\n• \"Prepare today's content\"\n• \"Create separate versions for all three platforms\"\n\nYou can also add an optional AI API key in Settings.",
                                    sourceLabel = "Offline Rule Engine",
                                    statusBadge = "INFO"
                                )
                            )
                        }
                    }
                }
            } finally {
                _isChatProcessing.value = false
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repo.clearChat()
            _statusToast.value = "Chat history cleared."
        }
    }

    // ---- Video Creation & Editing (Media3) ----
    fun resolveClipDurationMs(uriString: String, isVideo: Boolean): Long {
        return if (isVideo) videoEngine.readMediaDurationMs(uriString, 5000L) else 3500L
    }

    fun exportVideoProject(
        projectName: String,
        projectType: String,
        clips: List<VideoClipItem>,
        aspectRatio: AspectRatioPreset,
        templateStyle: VideoTemplateStyle,
        language: CreatorLanguage,
        overlayText: String,
        subtitleScript: String,
        bgMusicUri: String?,
        voiceoverPath: String?
    ) {
        videoEngine.exportVideo(
            clips = clips,
            aspectRatio = aspectRatio,
            overlayText = overlayText,
            backgroundMusicUri = bgMusicUri,
            voiceoverPath = voiceoverPath,
            fileNamePrefix = projectType.lowercase()
        )
        viewModelScope.launch {
            repo.saveMediaProjectWithAssets(
                project = MediaProject(
                    name = projectName.ifBlank { "Creator Video" },
                    projectType = projectType,
                    aspectRatio = aspectRatio.ratioLabel,
                    templateStyle = templateStyle.name,
                    languageCode = language.code,
                    overlayText = overlayText,
                    subtitleScript = subtitleScript,
                    bgMusicUri = bgMusicUri,
                    voiceoverPath = voiceoverPath,
                    exportStatus = "EXPORTING"
                ),
                assets = clips.mapIndexed { idx, clip ->
                    MediaAsset(
                        projectId = 0,
                        uriString = clip.uriString,
                        label = clip.label,
                        isVideo = clip.isVideo,
                        orderIndex = idx,
                        durationMs = clip.durationMs,
                        trimStartMs = clip.trimStartMs,
                        trimEndMs = clip.trimEndMs,
                        speed = clip.speed,
                        volume = clip.volume,
                        isMuted = clip.isMuted
                    )
                }
            )
        }
    }

    fun queueExportedVideoForApproval(
        title: String,
        caption: String,
        hashtags: String,
        language: CreatorLanguage,
        platform: TargetPlatform,
        outputPath: String,
        thumbnailPath: String?
    ) {
        viewModelScope.launch {
            repo.queueDraftForApproval(
                title = title.ifBlank { "Exported Video" },
                caption = caption,
                hashtags = hashtags,
                platform = platform,
                mediaType = MediaType.VIDEO,
                mediaUri = outputPath,
                thumbnailUri = thumbnailPath,
                language = language,
                sourceLabel = "Local Media3 Export"
            )
            repo.recordPublishingAction(
                approvalItemId = null,
                platform = platform.name,
                action = "EXPORT_MP4",
                status = "SUCCESS",
                localOutputPath = outputPath,
                detailMessage = "Exported MP4 locally and queued for approval."
            )
            _statusToast.value = "Video added to Approval Center."
        }
    }

    // ---- Photo & Thumbnail Creator ----
    fun renderPhotoPreview(
        sourceUri: String?,
        fallbackDrawableRes: Int?,
        aspectRatio: AspectRatioPreset,
        style: VideoTemplateStyle,
        headline: String,
        caption: String,
        includeWatermark: Boolean
    ) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                photoEngine.renderStyledBitmap(
                    sourceUri = sourceUri,
                    fallbackDrawableRes = fallbackDrawableRes,
                    aspectRatio = aspectRatio,
                    style = style,
                    headline = headline,
                    caption = caption,
                    includeWatermark = includeWatermark
                )
            }
            _lastPhotoPreview.value = bitmap
        }
    }

    fun exportPhotoAndQueue(
        sourceUri: String?,
        fallbackDrawableRes: Int?,
        aspectRatio: AspectRatioPreset,
        style: VideoTemplateStyle,
        headline: String,
        caption: String,
        hashtags: String,
        includeWatermark: Boolean,
        isThumbnail: Boolean,
        queueForApproval: Boolean,
        platform: TargetPlatform = TargetPlatform.ALL_PLATFORMS
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val bmp = photoEngine.renderStyledBitmap(
                    sourceUri = sourceUri,
                    fallbackDrawableRes = fallbackDrawableRes,
                    aspectRatio = aspectRatio,
                    style = style,
                    headline = headline,
                    caption = caption,
                    includeWatermark = includeWatermark
                )
                val saved = photoEngine.saveBitmap(
                    bmp,
                    filePrefix = if (isThumbnail) "thumbnail" else "photo_post"
                )
                _lastPhotoPreview.value = bmp
                saved
            }
            _lastPhotoExport.value = result
            repo.recordPublishingAction(
                approvalItemId = null,
                platform = platform.name,
                action = if (isThumbnail) "EXPORT_THUMBNAIL" else "EXPORT_PHOTO",
                status = "SUCCESS",
                localOutputPath = result.cacheFilePath,
                detailMessage = if (result.mediaStoreUri != null) {
                    "Saved PNG to Pictures/AI Social Creator"
                } else {
                    "Saved PNG to local app cache"
                }
            )
            if (queueForApproval) {
                repo.queueDraftForApproval(
                    title = headline.ifBlank { if (isThumbnail) "Thumbnail Graphic" else "Photo Post" },
                    caption = caption,
                    hashtags = hashtags,
                    platform = platform,
                    mediaType = MediaType.PHOTO,
                    mediaUri = result.cacheFilePath,
                    thumbnailUri = result.cacheFilePath,
                    sourceLabel = if (isThumbnail) "Local Thumbnail Creator" else "Local Photo Creator"
                )
                _statusToast.value = "Saved PNG & sent to Approval Center."
            } else {
                _statusToast.value = "Saved PNG to Pictures/AI Social Creator."
            }
        }
    }

    // ---- Voice Studio & Recorder ----
    fun startVoiceRecording() {
        voiceRecorder.startRecording()
            .onSuccess { path ->
                _isRecordingVoice.value = true
                _recordedVoicePath.value = path
                _statusToast.value = "Recording voiceover..."
            }
            .onFailure { err ->
                _isRecordingVoice.value = false
                _statusToast.value = "Mic recording failed: ${err.message}"
            }
    }

    fun stopVoiceRecording() {
        val path = voiceRecorder.stopRecording()
        _isRecordingVoice.value = false
        if (path != null) {
            _recordedVoicePath.value = path
            _statusToast.value = "Voiceover recording saved locally."
        }
    }

    // ---- Approval Center ----
    fun approveItem(item: ApprovalItem) {
        viewModelScope.launch {
            repo.approveItem(item)
            _statusToast.value = "Approved! Share/Upload action is now unlocked."
        }
    }

    fun rejectItem(item: ApprovalItem) {
        viewModelScope.launch {
            repo.rejectItem(item, "Rejected in Approval Center")
            _statusToast.value = "Item marked Rejected."
        }
    }

    fun editApprovalItem(item: ApprovalItem, title: String, caption: String, hashtags: String) {
        viewModelScope.launch {
            repo.updateApprovalContent(item, title, caption, hashtags)
            _statusToast.value = "Updated content. Status reset to Pending for safety."
        }
    }

    fun deleteApprovalItem(item: ApprovalItem) {
        viewModelScope.launch {
            repo.deleteApprovalItem(item)
            _statusToast.value = "Removed from queue."
        }
    }

    // ---- Auto Pilot ----
    fun updateAutoPilot(settings: AutoPilotSettings) {
        viewModelScope.launch {
            repo.saveAutoPilotSettings(settings)
            if (settings.enabled) {
                AutoPilotWorker.scheduleDaily(appContext)
                _statusToast.value = "Auto Pilot scheduled (${settings.dailyItemCount}/day, approval required)."
            } else {
                AutoPilotWorker.cancelDaily(appContext)
                _statusToast.value = "Auto Pilot schedule paused."
            }
        }
    }

    fun runAutoPilotNow() {
        viewModelScope.launch {
            val count = repo.prepareAutoPilotDailyQueue()
            _statusToast.value = "Prepared $count draft(s) locally — waiting in Approval Center."
        }
    }

    // ---- Official OAuth Redirect Router (YouTube, Facebook Pages, Instagram) ----
    fun handleOAuthRedirectUri(uri: Uri) {
        if (uri.scheme != "com.koushik.aisocialcreator" || uri.host != "oauth2redirect") return
        val path = uri.path.orEmpty()
        when {
            path.contains("facebook", ignoreCase = true) ||
                tokenStore.getActiveOAuthProvider() == "FACEBOOK" && path.isBlank() -> handleFacebookOAuthRedirect(uri)
            path.contains("instagram", ignoreCase = true) ||
                tokenStore.getActiveOAuthProvider() == "INSTAGRAM" && path.isBlank() -> handleInstagramOAuthRedirect(uri)
            else -> handleYouTubeOAuthRedirect(uri)
        }
    }

    // ---- Facebook Profile Share Intent + Facebook Pages (Meta Graph API) ----
    fun shareToFacebook(
        captionAndHashtags: String,
        mediaUriOrPath: String?,
        mediaType: MediaType,
        approvalItemId: Long? = null
    ) {
        viewModelScope.launch {
            if (!isItemApprovedOrShared(approvalItemId)) {
                _statusToast.value = "Approve this item before sharing to Facebook."
                return@launch
            }
            val mime = when (mediaType) {
                MediaType.VIDEO -> "video/mp4"
                MediaType.PHOTO -> "image/png"
                MediaType.TEXT -> "text/plain"
            }
            FacebookShareHelper.launchShareIntent(
                context = appContext,
                captionAndHashtags = captionAndHashtags,
                mediaUriOrPath = mediaUriOrPath,
                mimeType = mime,
                preferFacebookApp = true
            ).onSuccess { msg ->
                _statusToast.value = msg
                repo.recordPublishingAction(
                    approvalItemId = approvalItemId,
                    platform = TargetPlatform.FACEBOOK.name,
                    action = "SHARE_INTENT",
                    status = "USER_ACTION_REQUIRED",
                    localOutputPath = mediaUriOrPath,
                    detailMessage = msg,
                    updateApprovalStatus = ApprovalStatus.SHARED
                )
            }.onFailure { err ->
                _statusToast.value = "Share intent error: ${err.message}"
            }
        }
    }

    fun saveMetaAppId(appId: String) {
        facebookGraphClient.saveAppId(appId)
        viewModelScope.launch {
            val existing = repo.getConnectedAccount("FACEBOOK_PAGE") ?: ConnectedAccount(
                platform = "FACEBOOK_PAGE",
                accountDisplayName = "Facebook Page",
                handleOrMode = "Meta Graph API v21.0",
                accountType = "Page"
            )
            repo.upsertConnectedAccount(
                existing.copy(
                    oauthClientId = appId.trim(),
                    statusMessage = if (appId.isBlank()) "Not connected — Meta App ID required" else "Meta App ID saved. Tap Connect Meta Account."
                )
            )
            _statusToast.value = "Meta App ID saved."
        }
    }

    private fun handleFacebookOAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            _statusToast.value = "Completing Meta OAuth sign-in..."
            facebookGraphClient.handleOAuthRedirect(uri)
                .onSuccess { pages ->
                    _facebookPages.value = pages
                    val selected = pages.firstOrNull()
                    if (selected != null) {
                        syncSelectedFacebookPage(selected)
                    } else {
                        repo.upsertConnectedAccount(
                            ConnectedAccount(
                                platform = "FACEBOOK_PAGE",
                                accountDisplayName = "No Pages Found",
                                handleOrMode = "Meta Graph API v21.0",
                                isConnected = false,
                                oauthClientId = facebookGraphClient.getAppId(),
                                accountType = "Page",
                                tokenExpiresAt = tokenStore.getFacebookTokenExpiry(),
                                statusMessage = "Connected Meta user, but no Facebook Pages returned. Verify pages_show_list permission."
                            )
                        )
                        _statusToast.value = "No Facebook Pages found on this Meta account."
                    }
                }
                .onFailure { err ->
                    _statusToast.value = "Facebook Page OAuth failed: ${err.message}"
                }
        }
    }

    fun selectFacebookPage(page: FacebookPageInfo) {
        facebookGraphClient.selectPage(page)
        viewModelScope.launch {
            syncSelectedFacebookPage(page)
            refreshFacebookPageInsights()
        }
    }

    private suspend fun syncSelectedFacebookPage(page: FacebookPageInfo) {
        repo.upsertConnectedAccount(
            ConnectedAccount(
                platform = "FACEBOOK_PAGE",
                accountDisplayName = page.name,
                handleOrMode = page.category,
                isConnected = true,
                oauthClientId = facebookGraphClient.getAppId(),
                channelId = page.pageId,
                lastSyncAt = System.currentTimeMillis(),
                tokenExpiresAt = tokenStore.getFacebookTokenExpiry(),
                accountType = "Page",
                subscriberCountAvailable = page.followersCount != null,
                subscriberCount = page.followersCount ?: page.fanCount,
                statusMessage = "Connected via Meta Graph API v21.0"
            )
        )
        _statusToast.value = "Selected Facebook Page: ${page.name}"
    }

    fun refreshFacebookPageInsights() {
        viewModelScope.launch {
            facebookGraphClient.fetchPageInsights()
                .onSuccess { insights ->
                    _facebookRecentPosts.value = insights.recentPosts
                    _facebookInsightNote.value = insights.note
                    val existing = repo.getConnectedAccount("FACEBOOK_PAGE") ?: ConnectedAccount(
                        platform = "FACEBOOK_PAGE",
                        accountDisplayName = insights.pageName,
                        handleOrMode = "Meta Graph API v21.0",
                        accountType = "Page"
                    )
                    repo.upsertConnectedAccount(
                        existing.copy(
                            accountDisplayName = insights.pageName,
                            isConnected = true,
                            lastSyncAt = System.currentTimeMillis(),
                            tokenExpiresAt = tokenStore.getFacebookTokenExpiry(),
                            subscriberCountAvailable = insights.followersCount != null,
                            subscriberCount = insights.followersCount,
                            viewCount = insights.impressions,
                            statusMessage = insights.note
                        )
                    )
                    _statusToast.value = "Facebook Page insights refreshed."
                }
                .onFailure { err ->
                    _facebookInsightNote.value = err.message
                    _statusToast.value = err.message ?: "Facebook Page sync failed."
                }
        }
    }

    fun publishApprovedToFacebookPage(item: ApprovalItem) {
        viewModelScope.launch {
            if (item.status != ApprovalStatus.APPROVED.name) {
                _statusToast.value = "Approve this item before publishing to Facebook Page."
                return@launch
            }
            val message = listOf(item.caption, item.hashtags).filter { it.isNotBlank() }.joinToString("\n\n")
            val result = when (item.mediaType) {
                MediaType.PHOTO.name -> {
                    val file = item.mediaUri?.let { File(it.removePrefix("file://")) }
                    if (file != null && file.exists()) facebookGraphClient.publishPhotoPost(file, message)
                    else facebookGraphClient.publishTextPost(message)
                }
                MediaType.VIDEO.name -> {
                    val file = item.mediaUri?.let { File(it.removePrefix("file://")) }
                    if (file != null && file.exists()) facebookGraphClient.publishVideoPost(file, item.title, message)
                    else Result.failure(IllegalStateException("Video file not found locally. Re-export or use Share Intent."))
                }
                else -> facebookGraphClient.publishTextPost(message)
            }
            result.onSuccess { pub ->
                repo.recordPublishingAction(
                    approvalItemId = item.id,
                    platform = TargetPlatform.FACEBOOK_PAGE.name,
                    action = "FACEBOOK_PAGE_PUBLISH",
                    status = "SUCCESS",
                    remoteVideoId = pub.postId,
                    remoteUrl = pub.permalinkUrl,
                    localOutputPath = item.mediaUri,
                    detailMessage = "Published to ${pub.pageName} (Post ID: ${pub.postId})",
                    updateApprovalStatus = ApprovalStatus.PUBLISHED
                )
                _statusToast.value = "Published to Facebook Page! ID: ${pub.postId}"
            }.onFailure { err ->
                repo.recordPublishingAction(
                    approvalItemId = item.id,
                    platform = TargetPlatform.FACEBOOK_PAGE.name,
                    action = "FACEBOOK_PAGE_PUBLISH",
                    status = "FAILED",
                    localOutputPath = item.mediaUri,
                    detailMessage = err.message ?: "Facebook Page publish failed",
                    updateApprovalStatus = ApprovalStatus.FAILED
                )
                _statusToast.value = "Facebook Page publish failed: ${err.message}"
            }
        }
    }

    fun disconnectFacebookPage() {
        facebookGraphClient.disconnect()
        _facebookPages.value = emptyList()
        _facebookRecentPosts.value = emptyList()
        viewModelScope.launch {
            repo.upsertConnectedAccount(
                ConnectedAccount(
                    platform = "FACEBOOK_PAGE",
                    accountDisplayName = "Facebook Page",
                    handleOrMode = "Meta Graph API v21.0",
                    isConnected = false,
                    oauthClientId = facebookGraphClient.getAppId(),
                    accountType = "Page",
                    statusMessage = "Disconnected. Tokens erased from Keystore vault."
                )
            )
            _statusToast.value = "Facebook Page disconnected."
        }
    }

    // ---- Instagram Professional (Instagram Login API + Share Intent) ----
    fun saveInstagramAppId(appId: String) {
        instagramGraphClient.saveAppId(appId)
        viewModelScope.launch {
            val existing = repo.getConnectedAccount("INSTAGRAM") ?: ConnectedAccount(
                platform = "INSTAGRAM",
                accountDisplayName = "Instagram Professional",
                handleOrMode = "Instagram Login API",
                accountType = "Creator / Business"
            )
            repo.upsertConnectedAccount(
                existing.copy(
                    oauthClientId = appId.trim(),
                    statusMessage = if (appId.isBlank()) "Not connected — Instagram App ID required" else "Instagram App ID saved."
                )
            )
            _statusToast.value = "Instagram App ID saved."
        }
    }

    fun connectInstagramWithToken(token: String) {
        viewModelScope.launch {
            _statusToast.value = "Verifying Instagram token via graph.instagram.com..."
            instagramGraphClient.saveUserAccessTokenAndVerify(token)
                .onSuccess { info -> applyInstagramProfile(info) }
                .onFailure { err -> _statusToast.value = "Instagram token failed: ${err.message}" }
        }
    }

    private fun handleInstagramOAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            _statusToast.value = "Completing Instagram OAuth..."
            instagramGraphClient.handleOAuthRedirect(uri)
                .onSuccess { info -> applyInstagramProfile(info) }
                .onFailure { err -> _statusToast.value = "Instagram OAuth: ${err.message}" }
        }
    }

    private suspend fun applyInstagramProfile(info: com.example.platform.InstagramProfileInfo) {
        _instagramRecentMedia.value = info.recentMedia
        _instagramInsightNote.value = info.note
        repo.upsertConnectedAccount(
            ConnectedAccount(
                platform = "INSTAGRAM",
                accountDisplayName = "@${info.username}",
                handleOrMode = info.username,
                isConnected = true,
                oauthClientId = instagramGraphClient.getAppId(),
                channelId = info.userId,
                lastSyncAt = System.currentTimeMillis(),
                tokenExpiresAt = tokenStore.getInstagramTokenExpiry(),
                accountType = info.accountType,
                subscriberCountAvailable = info.followersCount != null,
                subscriberCount = info.followersCount,
                videoCount = info.mediaCount,
                statusMessage = info.note
            )
        )
        _statusToast.value = "Connected Instagram @${info.username} (${info.accountType})"
    }

    fun refreshInstagramProfile() {
        viewModelScope.launch {
            instagramGraphClient.fetchProfileAndMedia()
                .onSuccess { info -> applyInstagramProfile(info) }
                .onFailure { err ->
                    _instagramInsightNote.value = err.message
                    _statusToast.value = err.message ?: "Instagram refresh failed."
                }
        }
    }

    fun publishHostedInstagramMedia(
        approvalItemId: Long?,
        publicHttpsUrl: String,
        caption: String,
        isReelVideo: Boolean
    ) {
        viewModelScope.launch {
            if (!isItemApprovedOrShared(approvalItemId)) {
                _statusToast.value = "Approve this item before publishing to Instagram."
                return@launch
            }
            instagramGraphClient.publishHostedMedia(publicHttpsUrl, caption, isReelVideo)
                .onSuccess { res ->
                    repo.recordPublishingAction(
                        approvalItemId = approvalItemId,
                        platform = TargetPlatform.INSTAGRAM.name,
                        action = "INSTAGRAM_PUBLISH",
                        status = "SUCCESS",
                        remoteVideoId = res.mediaId,
                        detailMessage = res.statusMessage,
                        updateApprovalStatus = ApprovalStatus.PUBLISHED
                    )
                    _statusToast.value = res.statusMessage
                }
                .onFailure { err ->
                    repo.recordPublishingAction(
                        approvalItemId = approvalItemId,
                        platform = TargetPlatform.INSTAGRAM.name,
                        action = "INSTAGRAM_PUBLISH",
                        status = "FAILED",
                        detailMessage = err.message ?: "Instagram API publish failed",
                        updateApprovalStatus = ApprovalStatus.FAILED
                    )
                    _statusToast.value = "Instagram publish failed: ${err.message}"
                }
        }
    }

    fun shareToInstagram(
        captionAndHashtags: String,
        mediaUriOrPath: String?,
        mediaType: MediaType,
        approvalItemId: Long? = null
    ) {
        viewModelScope.launch {
            if (!isItemApprovedOrShared(approvalItemId)) {
                _statusToast.value = "Approve this item before sharing to Instagram."
                return@launch
            }
            val mime = when (mediaType) {
                MediaType.VIDEO -> "video/mp4"
                MediaType.PHOTO -> "image/png"
                MediaType.TEXT -> "text/plain"
            }
            InstagramShareHelper.launchShareIntent(
                context = appContext,
                captionAndHashtags = captionAndHashtags,
                mediaUriOrPath = mediaUriOrPath,
                mimeType = mime
            ).onSuccess { msg ->
                _statusToast.value = msg
                repo.recordPublishingAction(
                    approvalItemId = approvalItemId,
                    platform = TargetPlatform.INSTAGRAM.name,
                    action = "SHARE_INTENT",
                    status = "USER_ACTION_REQUIRED",
                    localOutputPath = mediaUriOrPath,
                    detailMessage = msg,
                    updateApprovalStatus = ApprovalStatus.SHARED
                )
            }.onFailure { err ->
                _statusToast.value = "Instagram share error: ${err.message}"
            }
        }
    }

    fun disconnectInstagram() {
        instagramGraphClient.disconnect()
        _instagramRecentMedia.value = emptyList()
        viewModelScope.launch {
            repo.upsertConnectedAccount(
                ConnectedAccount(
                    platform = "INSTAGRAM",
                    accountDisplayName = "Instagram Professional",
                    handleOrMode = "Instagram Login API",
                    isConnected = false,
                    oauthClientId = instagramGraphClient.getAppId(),
                    accountType = "Creator / Business",
                    statusMessage = "Disconnected. Tokens erased from Keystore vault."
                )
            )
            _statusToast.value = "Instagram disconnected."
        }
    }

    // ---- YouTube OAuth & Upload ----
    fun saveYouTubeClientId(clientId: String) {
        youtubeClient.saveClientId(clientId)
        viewModelScope.launch {
            val existing = repo.getConnectedAccount("YOUTUBE") ?: ConnectedAccount(
                platform = "YOUTUBE",
                accountDisplayName = "smooth ff gaming",
                handleOrMode = "smooth_ff009",
                accountType = "YouTube Channel"
            )
            repo.upsertConnectedAccount(
                existing.copy(
                    oauthClientId = clientId.trim(),
                    statusMessage = if (clientId.isBlank()) {
                        "Not connected — Google OAuth Client ID required"
                    } else {
                        "Client ID saved. Tap Connect Google Account to sign in."
                    }
                )
            )
            _statusToast.value = if (clientId.isBlank()) "Cleared OAuth Client ID." else "OAuth Client ID saved locally."
        }
    }

    fun buildYouTubeAuthIntent(): Result<Intent> = youtubeClient.buildAuthorizationIntent()

    private fun handleYouTubeOAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            _statusToast.value = "Completing Google OAuth sign-in..."
            youtubeClient.handleOAuthRedirect(uri)
                .onSuccess { info ->
                    repo.upsertConnectedAccount(
                        ConnectedAccount(
                            platform = "YOUTUBE",
                            accountDisplayName = info.title,
                            handleOrMode = info.handle,
                            isConnected = true,
                            oauthClientId = youtubeClient.getClientId(),
                            channelId = info.channelId,
                            lastSyncAt = System.currentTimeMillis(),
                            tokenExpiresAt = youtubeClient.getTokenExpiry(),
                            accountType = "YouTube Channel",
                            statusMessage = "Connected via official Google OAuth",
                            subscriberCountAvailable = !info.subscribersHidden && info.subscriberCount != null,
                            subscriberCount = info.subscriberCount,
                            videoCount = info.videoCount,
                            viewCount = info.viewCount
                        )
                    )
                    refreshYouTubeChannelStats()
                    _statusToast.value = "Connected YouTube channel: ${info.title}"
                }
                .onFailure { err ->
                    _statusToast.value = "YouTube OAuth failed: ${err.message}"
                    repo.recordPublishingAction(
                        approvalItemId = null,
                        platform = TargetPlatform.YOUTUBE.name,
                        action = "OAUTH_CONNECT",
                        status = "FAILED",
                        detailMessage = err.message ?: "OAuth error"
                    )
                }
        }
    }

    fun refreshYouTubeChannelStats() {
        viewModelScope.launch {
            youtubeClient.fetchMyChannel()
                .onSuccess { info ->
                    repo.upsertConnectedAccount(
                        ConnectedAccount(
                            platform = "YOUTUBE",
                            accountDisplayName = info.title,
                            handleOrMode = info.handle,
                            isConnected = true,
                            oauthClientId = youtubeClient.getClientId(),
                            channelId = info.channelId,
                            lastSyncAt = System.currentTimeMillis(),
                            tokenExpiresAt = youtubeClient.getTokenExpiry(),
                            accountType = "YouTube Channel",
                            statusMessage = "Synced from YouTube Data API v3",
                            subscriberCountAvailable = !info.subscribersHidden && info.subscriberCount != null,
                            subscriberCount = info.subscriberCount,
                            videoCount = info.videoCount,
                            viewCount = info.viewCount
                        )
                    )
                    youtubeClient.fetchRecentVideos(10).onSuccess { vids ->
                        _youtubeRecentVideos.value = vids
                    }
                    _statusToast.value = "Channel metrics refreshed from YouTube API."
                }
                .onFailure { err ->
                    _statusToast.value = err.message ?: "Could not refresh YouTube channel."
                }
        }
    }

    fun refreshAllConnectedStats() {
        if (tokenStore.isYouTubeTokenValid()) refreshYouTubeChannelStats()
        if (facebookGraphClient.isConnected()) refreshFacebookPageInsights()
        if (instagramGraphClient.isConnected()) refreshInstagramProfile()
    }

    fun disconnectYouTube() {
        youtubeClient.disconnect()
        _youtubeRecentVideos.value = emptyList()
        viewModelScope.launch {
            repo.upsertConnectedAccount(
                ConnectedAccount(
                    platform = "YOUTUBE",
                    accountDisplayName = "smooth ff gaming",
                    handleOrMode = "smooth_ff009",
                    isConnected = false,
                    oauthClientId = youtubeClient.getClientId(),
                    accountType = "YouTube Channel",
                    statusMessage = "Disconnected. Tokens cleared from Keystore vault."
                )
            )
            _statusToast.value = "YouTube disconnected and tokens erased."
        }
    }

    fun uploadApprovedVideoToYouTube(
        approvalItemId: Long?,
        videoPath: String,
        title: String,
        description: String,
        tagsCsv: String,
        privacyStatus: String,
        categoryId: String = "20",
        thumbnailPath: String? = null
    ) {
        viewModelScope.launch {
            val cleanPath = videoPath.removePrefix("file://")
            val file = File(cleanPath)
            if (cleanPath.isBlank() || !file.exists() || file.length() <= 0L) {
                _statusToast.value = "Video file not found or empty. Re-export the video and try again."
                return@launch
            }
            val thumbFile = thumbnailPath
                ?.removePrefix("file://")
                ?.let { File(it) }
                ?.takeIf { it.exists() && it.length() > 0L }

            val tags = tagsCsv.split(",", " ")
                .map { it.trim().removePrefix("#") }
                .filter { it.isNotBlank() }
                .distinct()

            _youtubeUploadProgress.value = 5
            youtubeClient.uploadVideo(
                file = file,
                title = title,
                description = description,
                tags = tags,
                privacyStatus = privacyStatus,
                categoryId = categoryId,
                thumbnailFile = thumbFile,
                onProgress = { pct -> _youtubeUploadProgress.value = pct }
            ).onSuccess { result ->
                _youtubeUploadProgress.value = null
                _lastYouTubeUpload.value = result
                val detail = buildString {
                    append("Uploaded to YouTube (${result.privacyStatus}): ${result.videoUrl}")
                    result.thumbnailNote?.let { append(" • $it") }
                }
                repo.recordPublishingAction(
                    approvalItemId = approvalItemId,
                    platform = TargetPlatform.YOUTUBE.name,
                    action = "YOUTUBE_UPLOAD",
                    status = "SUCCESS",
                    remoteVideoId = result.videoId,
                    remoteUrl = result.videoUrl,
                    localOutputPath = videoPath,
                    detailMessage = detail,
                    updateApprovalStatus = ApprovalStatus.PUBLISHED
                )
                _statusToast.value = "Uploaded! Video ID: ${result.videoId}"
            }.onFailure { err ->
                _youtubeUploadProgress.value = null
                repo.recordPublishingAction(
                    approvalItemId = approvalItemId,
                    platform = TargetPlatform.YOUTUBE.name,
                    action = "YOUTUBE_UPLOAD",
                    status = "FAILED",
                    localOutputPath = videoPath,
                    detailMessage = err.message ?: "YouTube upload error",
                    updateApprovalStatus = ApprovalStatus.FAILED
                )
                _statusToast.value = "Upload failed: ${err.message}"
            }
        }
    }

    // ---- Optional User-Configured AI Provider ----
    fun saveOptionalAiConfig(endpoint: String, model: String, apiKey: String) {
        tokenStore.saveOptionalAiConfig(endpoint, model, apiKey)
        _statusToast.value = "Optional AI provider saved encrypted in Keystore vault."
    }

    fun clearOptionalAiConfig() {
        tokenStore.clearOptionalAiConfig()
        _statusToast.value = "Optional AI provider cleared. Using offline rule engine."
    }

    private fun isItemApprovedOrShared(approvalItemId: Long?): Boolean {
        if (approvalItemId == null) return true
        val item = approvals.value.firstOrNull { it.id == approvalItemId } ?: return false
        return item.status == ApprovalStatus.APPROVED.name ||
            item.status == ApprovalStatus.SHARED.name ||
            item.status == ApprovalStatus.PUBLISHED.name
    }

    override fun onCleared() {
        runCatching { voiceRecorder.stopRecording() }
        runCatching { ttsEngine.stop() }
        super.onCleared()
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CreatorViewModel(context.applicationContext, container) as T
        }
    }
}
