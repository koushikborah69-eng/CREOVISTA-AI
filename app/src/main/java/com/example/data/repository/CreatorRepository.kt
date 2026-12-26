package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.entities.ApprovalItem
import com.example.data.local.entities.AutoPilotSettings
import com.example.data.local.entities.ConnectedAccount
import com.example.data.local.entities.ContentDraft
import com.example.data.local.entities.ContentTemplate
import com.example.data.local.entities.MediaAsset
import com.example.data.local.entities.MediaProject
import com.example.data.local.entities.PublishingRecord
import com.example.domain.engine.TemplateContentEngine
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentKind
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.DashboardSummary
import com.example.domain.model.GeneratedContentResult
import com.example.domain.model.MediaType
import com.example.domain.model.TargetPlatform
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class CreatorRepository(private val db: AppDatabase) {

    val drafts: Flow<List<ContentDraft>> = db.contentDraftDao().observeAll()
    val projects: Flow<List<MediaProject>> = db.mediaProjectDao().observeAll()
    val approvals: Flow<List<ApprovalItem>> = db.approvalItemDao().observeAll()
    val publishingRecords: Flow<List<PublishingRecord>> = db.publishingRecordDao().observeAll()
    val autoPilotSettings: Flow<AutoPilotSettings?> = db.autoPilotSettingsDao().observeSettings()
    val connectedAccounts: Flow<List<ConnectedAccount>> = db.connectedAccountDao().observeAll()
    val templates: Flow<List<ContentTemplate>> = db.contentTemplateDao().observeAll()

    val dashboardSummary: Flow<DashboardSummary> = combine(
        db.contentDraftDao().observeCount(),
        db.approvalItemDao().observeAll(),
        db.mediaProjectDao().observeCount(),
        db.autoPilotSettingsDao().observeSettings(),
        db.connectedAccountDao().observeByPlatform("YOUTUBE")
    ) { draftCount, approvalList, projectCount, autoPilot, youtube ->
        DashboardSummary(
            totalDrafts = draftCount,
            pendingApprovals = approvalList.count { it.status == ApprovalStatus.PENDING.name },
            approvedItems = approvalList.count { it.status == ApprovalStatus.APPROVED.name },
            rejectedItems = approvalList.count { it.status == ApprovalStatus.REJECTED.name },
            sharedOrPublished = approvalList.count {
                it.status == ApprovalStatus.SHARED.name || it.status == ApprovalStatus.PUBLISHED.name
            },
            mediaProjects = projectCount,
            autoPilotEnabled = autoPilot?.enabled == true,
            youtubeConnected = youtube?.isConnected == true,
            youtubeChannelName = youtube?.let { "${it.accountDisplayName} (${it.handleOrMode})" }
                ?: "smooth ff gaming (smooth_ff009)"
        )
    }

    suspend fun generateFromTemplate(
        topic: String,
        language: CreatorLanguage,
        category: ContentCategory,
        kind: ContentKind
    ): GeneratedContentResult {
        val matching = db.contentTemplateDao().findMatching(
            languageCode = language.code,
            contentKind = kind.name,
            category = category.name
        )
        return TemplateContentEngine.generate(
            topic = topic,
            language = language,
            category = category,
            kind = kind,
            templates = matching
        )
    }

    suspend fun saveDraft(draft: ContentDraft): Long = db.contentDraftDao().insert(draft)

    suspend fun deleteDraft(draft: ContentDraft) = db.contentDraftDao().delete(draft)

    suspend fun saveMediaProjectWithAssets(
        project: MediaProject,
        assets: List<MediaAsset>
    ): Long {
        val id = db.mediaProjectDao().insert(project)
        db.mediaAssetDao().deleteForProject(id)
        if (assets.isNotEmpty()) {
            db.mediaAssetDao().insertAll(assets.map { it.copy(projectId = id) })
        }
        return id
    }

    suspend fun getProjectAssets(projectId: Long): List<MediaAsset> =
        db.mediaAssetDao().getForProject(projectId)

    suspend fun queueDraftForApproval(
        title: String,
        caption: String,
        hashtags: String,
        platform: TargetPlatform,
        mediaType: MediaType,
        mediaUri: String? = null,
        thumbnailUri: String? = null,
        language: CreatorLanguage = CreatorLanguage.ENGLISH,
        draftId: Long? = null,
        projectId: Long? = null,
        sourceLabel: String = TemplateContentEngine.SOURCE_LABEL,
        createdByAutoPilot: Boolean = false
    ): Long {
        val itemId = db.approvalItemDao().insert(
            ApprovalItem(
                draftId = draftId,
                projectId = projectId,
                title = title,
                caption = caption,
                hashtags = hashtags,
                platform = platform.name,
                mediaType = mediaType.name,
                mediaUri = mediaUri,
                thumbnailUri = thumbnailUri,
                languageCode = language.code,
                status = ApprovalStatus.PENDING.name,
                sourceLabel = sourceLabel,
                createdByAutoPilot = createdByAutoPilot
            )
        )
        db.publishingRecordDao().insert(
            PublishingRecord(
                approvalItemId = itemId,
                platform = platform.name,
                action = if (createdByAutoPilot) "AUTOPILOT_QUEUE" else "QUEUE_FOR_APPROVAL",
                status = "USER_ACTION_REQUIRED",
                localOutputPath = mediaUri,
                detailMessage = "Added to Approval Center — waiting for explicit user approval."
            )
        )
        return itemId
    }

    suspend fun approveItem(item: ApprovalItem): ApprovalItem {
        val updated = item.copy(
            status = ApprovalStatus.APPROVED.name,
            reviewedAt = System.currentTimeMillis()
        )
        db.approvalItemDao().update(updated)
        db.publishingRecordDao().insert(
            PublishingRecord(
                approvalItemId = item.id,
                platform = item.platform,
                action = "APPROVE",
                status = "SUCCESS",
                detailMessage = "Approved by user for sharing/upload."
            )
        )
        return updated
    }

    suspend fun rejectItem(item: ApprovalItem, reason: String = "Rejected by user"): ApprovalItem {
        val updated = item.copy(
            status = ApprovalStatus.REJECTED.name,
            notes = reason,
            reviewedAt = System.currentTimeMillis()
        )
        db.approvalItemDao().update(updated)
        db.publishingRecordDao().insert(
            PublishingRecord(
                approvalItemId = item.id,
                platform = item.platform,
                action = "REJECT",
                status = "SUCCESS",
                detailMessage = reason
            )
        )
        return updated
    }

    suspend fun updateApprovalContent(
        item: ApprovalItem,
        newTitle: String,
        newCaption: String,
        newHashtags: String
    ): ApprovalItem {
        val updated = item.copy(
            title = newTitle.trim(),
            caption = newCaption.trim(),
            hashtags = newHashtags.trim(),
            status = ApprovalStatus.PENDING.name
        )
        db.approvalItemDao().update(updated)
        db.publishingRecordDao().insert(
            PublishingRecord(
                approvalItemId = item.id,
                platform = item.platform,
                action = "EDIT",
                status = "SUCCESS",
                detailMessage = "Edited content; approval reset to Pending for safety."
            )
        )
        return updated
    }

    suspend fun deleteApprovalItem(item: ApprovalItem) = db.approvalItemDao().delete(item)

    suspend fun recordPublishingAction(
        approvalItemId: Long?,
        platform: String,
        action: String,
        status: String,
        detailMessage: String,
        remoteVideoId: String? = null,
        remoteUrl: String? = null,
        localOutputPath: String? = null,
        updateApprovalStatus: ApprovalStatus? = null
    ) {
        db.publishingRecordDao().insert(
            PublishingRecord(
                approvalItemId = approvalItemId,
                platform = platform,
                action = action,
                status = status,
                remoteVideoId = remoteVideoId,
                remoteUrl = remoteUrl,
                localOutputPath = localOutputPath,
                detailMessage = detailMessage
            )
        )
        if (approvalItemId != null && updateApprovalStatus != null) {
            val existing = db.approvalItemDao().getById(approvalItemId)
            if (existing != null) {
                db.approvalItemDao().update(
                    existing.copy(
                        status = updateApprovalStatus.name,
                        reviewedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun getAutoPilotSettings(): AutoPilotSettings =
        db.autoPilotSettingsDao().getSettings() ?: AutoPilotSettings()

    suspend fun saveAutoPilotSettings(settings: AutoPilotSettings) {
        db.autoPilotSettingsDao().upsert(settings)
    }

    suspend fun getConnectedAccount(platform: String): ConnectedAccount? =
        db.connectedAccountDao().getByPlatform(platform)

    suspend fun upsertConnectedAccount(account: ConnectedAccount) {
        db.connectedAccountDao().upsert(account)
    }

    suspend fun prepareAutoPilotDailyQueue(): Int {
        val settings = getAutoPilotSettings()
        val languages = buildList {
            if (settings.includeEnglish) add(CreatorLanguage.ENGLISH)
            if (settings.includeHindi) add(CreatorLanguage.HINDI)
            if (settings.includeAssamese) add(CreatorLanguage.ASSAMESE)
        }.ifEmpty { listOf(CreatorLanguage.ENGLISH) }

        val targetCategories = listOf(
            ContentCategory.GAMING,
            ContentCategory.TUTORIAL,
            ContentCategory.VLOG
        )
        val count = settings.dailyItemCount.coerceIn(1, 10)
        var created = 0

        for (i in 0 until count) {
            val lang = languages[i % languages.size]
            val cat = targetCategories[i % targetCategories.size]
            val topic = when (lang) {
                CreatorLanguage.ENGLISH -> listOf("Clutch Round Highlights", "Sensitivity Tips", "Daily Vlog Moment")[i % 3]
                CreatorLanguage.HINDI -> listOf("क्लच राउंड हाइलाइट्स", "सेंसिटिविटी टिप्स", "डेली व्लॉग मोमेंट")[i % 3]
                CreatorLanguage.ASSAMESE -> listOf("ক্লাচ ৰাউণ্ড হাইলাইটছ", "ছেন্সিটিভিটি টিপছ", "দৈনিক ভ্লগ মুহূর্ত")[i % 3]
            }
            val generated = generateFromTemplate(topic, lang, cat, ContentKind.CAPTION)
            val draftId = saveDraft(
                ContentDraft(
                    title = generated.title,
                    body = generated.body,
                    hashtags = generated.hashtags,
                    languageCode = lang.code,
                    category = cat.name,
                    contentKind = ContentKind.CAPTION.name,
                    targetPlatform = TargetPlatform.BOTH.name,
                    sourceType = "OFFLINE_TEMPLATE",
                    topic = topic
                )
            )
            queueDraftForApproval(
                title = generated.title,
                caption = generated.body,
                hashtags = generated.hashtags,
                platform = TargetPlatform.BOTH,
                mediaType = MediaType.TEXT,
                language = lang,
                draftId = draftId,
                sourceLabel = TemplateContentEngine.SOURCE_LABEL,
                createdByAutoPilot = true
            )
            created++
        }

        saveAutoPilotSettings(
            settings.copy(
                lastRunAt = System.currentTimeMillis(),
                lastRunSummary = "Prepared $created draft(s) across ${languages.joinToString { it.code.uppercase() }} — awaiting explicit approval."
            )
        )
        return created
    }
}
