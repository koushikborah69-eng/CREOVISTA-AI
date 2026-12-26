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
import com.example.data.local.entities.ConnectedAccount
import com.example.data.local.entities.ContentDraft
import com.example.data.local.entities.MediaAsset
import com.example.data.local.entities.MediaProject
import com.example.data.local.entities.PublishingRecord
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
import com.example.domain.model.TargetPlatform
import com.example.domain.model.VideoClipItem
import com.example.domain.model.VideoTemplateStyle
import com.example.media.PhotoExportResult
import com.example.media.TtsUiStatus
import com.example.platform.FacebookShareHelper
import com.example.platform.YouTubeUploadResult
import com.example.worker.AutoPilotWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CreatorViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    val videoEngine = container.videoEngine
    val photoEngine = container.photoEngine
    val ttsEngine = container.ttsEngine
    val voiceRecorder = container.voiceRecorder
    val youtubeClient = container.youtubeClient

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

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _recordedVoicePath = MutableStateFlow<String?>(null)
    val recordedVoicePath: StateFlow<String?> = _recordedVoicePath.asStateFlow()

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
        platform: TargetPlatform = TargetPlatform.BOTH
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

    // ---- Facebook Official Share Intent ----
    fun shareToFacebook(
        captionAndHashtags: String,
        mediaUriOrPath: String?,
        mediaType: MediaType,
        approvalItemId: Long? = null
    ) {
        viewModelScope.launch {
            if (approvalItemId != null) {
                val item = approvals.value.firstOrNull { it.id == approvalItemId }
                val allowed = item != null && (
                    item.status == ApprovalStatus.APPROVED.name ||
                        item.status == ApprovalStatus.SHARED.name ||
                        item.status == ApprovalStatus.PUBLISHED.name
                    )
                if (!allowed) {
                    _statusToast.value = "Approve this item before sharing to Facebook."
                    return@launch
                }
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

    // ---- YouTube OAuth & Upload ----
    fun saveYouTubeClientId(clientId: String) {
        youtubeClient.saveClientId(clientId)
        viewModelScope.launch {
            val existing = repo.getConnectedAccount("YOUTUBE") ?: ConnectedAccount(
                platform = "YOUTUBE",
                accountDisplayName = "smooth ff gaming",
                handleOrMode = "smooth_ff009"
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

    fun handleOAuthRedirectUri(uri: Uri) {
        if (uri.scheme != "com.koushik.aisocialcreator" || uri.host != "oauth2redirect") return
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
                            statusMessage = "Connected via official Google OAuth",
                            subscriberCountAvailable = !info.subscribersHidden && info.subscriberCount != null,
                            subscriberCount = info.subscriberCount,
                            videoCount = info.videoCount,
                            viewCount = info.viewCount
                        )
                    )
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
                            statusMessage = "Synced from YouTube Data API v3",
                            subscriberCountAvailable = !info.subscribersHidden && info.subscriberCount != null,
                            subscriberCount = info.subscriberCount,
                            videoCount = info.videoCount,
                            viewCount = info.viewCount
                        )
                    )
                    _statusToast.value = "Channel metrics refreshed from YouTube API."
                }
                .onFailure { err ->
                    _statusToast.value = err.message ?: "Could not refresh YouTube channel."
                }
        }
    }

    fun disconnectYouTube() {
        youtubeClient.disconnect()
        viewModelScope.launch {
            repo.upsertConnectedAccount(
                ConnectedAccount(
                    platform = "YOUTUBE",
                    accountDisplayName = "smooth ff gaming",
                    handleOrMode = "smooth_ff009",
                    isConnected = false,
                    oauthClientId = youtubeClient.getClientId(),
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
        privacyStatus: String
    ) {
        viewModelScope.launch {
            val cleanPath = videoPath.removePrefix("file://")
            val file = File(cleanPath)
            if (cleanPath.isBlank() || !file.exists() || file.length() <= 0L) {
                _statusToast.value = "Video file not found or empty. Re-export the video and try again."
                return@launch
            }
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
                onProgress = { pct -> _youtubeUploadProgress.value = pct }
            ).onSuccess { result ->
                _youtubeUploadProgress.value = null
                _lastYouTubeUpload.value = result
                repo.recordPublishingAction(
                    approvalItemId = approvalItemId,
                    platform = TargetPlatform.YOUTUBE.name,
                    action = "YOUTUBE_UPLOAD",
                    status = "SUCCESS",
                    remoteVideoId = result.videoId,
                    remoteUrl = result.videoUrl,
                    localOutputPath = videoPath,
                    detailMessage = "Uploaded to YouTube (${result.privacyStatus}): ${result.videoUrl}",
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
