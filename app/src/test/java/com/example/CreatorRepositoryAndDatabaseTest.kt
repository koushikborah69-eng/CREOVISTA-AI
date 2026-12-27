package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.MediaAsset
import com.example.data.local.entities.MediaProject
import com.example.data.repository.CreatorRepository
import com.example.domain.model.ApprovalStatus
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.MediaType
import com.example.domain.model.TargetPlatform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CreatorRepositoryAndDatabaseTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: CreatorRepository

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        AppDatabase.seedDefaultsIfEmpty(db)
        repo = CreatorRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `seed defaults creates accounts autopilot and multilingual templates`() = runTest {
        val yt = repo.getConnectedAccount("YOUTUBE")
        val fb = repo.getConnectedAccount("FACEBOOK")
        val settings = repo.getAutoPilotSettings()
        val templates = repo.templates.first()

        assertNotNull(yt)
        assertEquals("smooth_ff009", yt?.handleOrMode)
        assertEquals(false, yt?.isConnected)
        assertNotNull(fb)
        assertEquals(3, settings.dailyItemCount)
        assertTrue(templates.any { it.languageCode == "en" })
        assertTrue(templates.any { it.languageCode == "hi" })
        assertTrue(templates.any { it.languageCode == "as" })
    }

    @Test
    fun `approval workflow enforces pending approve edit reset and reject with history`() = runTest {
        val id = repo.queueDraftForApproval(
            title = "Test Short",
            caption = "Original caption",
            hashtags = "#Test",
            platform = TargetPlatform.BOTH,
            mediaType = MediaType.VIDEO,
            language = CreatorLanguage.ENGLISH
        )
        val pending = repo.approvals.first().first { it.id == id }
        assertEquals(ApprovalStatus.PENDING.name, pending.status)

        val approved = repo.approveItem(pending)
        assertEquals(ApprovalStatus.APPROVED.name, approved.status)

        val edited = repo.updateApprovalContent(approved, "Edited Short", "New caption", "#Updated")
        assertEquals(ApprovalStatus.PENDING.name, edited.status)
        assertEquals("Edited Short", edited.title)

        val rejected = repo.rejectItem(edited, "Needs better thumbnail")
        assertEquals(ApprovalStatus.REJECTED.name, rejected.status)

        val history = repo.publishingRecords.first()
        assertTrue(history.any { it.action == "APPROVE" })
        assertTrue(history.any { it.action == "EDIT" })
        assertTrue(history.any { it.action == "REJECT" })
    }

    @Test
    fun `autopilot prepares default 3 pending items across languages and never auto publishes`() = runTest {
        val created = repo.prepareAutoPilotDailyQueue()
        assertEquals(3, created)

        val queued = repo.approvals.first()
        assertEquals(3, queued.size)
        assertTrue(queued.all { it.status == ApprovalStatus.PENDING.name })
        assertTrue(queued.all { it.createdByAutoPilot })
        assertEquals(setOf("en", "hi", "as"), queued.map { it.languageCode }.toSet())
    }

    @Test
    fun `media project saves and restores ordered assets`() = runTest {
        val projectId = repo.saveMediaProjectWithAssets(
            project = MediaProject(
                name = "Clutch Montage",
                projectType = "VIDEO_EDITOR",
                aspectRatio = "9:16",
                templateStyle = "NEON_PULSE",
                languageCode = "en"
            ),
            assets = listOf(
                MediaAsset(projectId = 0, uriString = "content://a", label = "Clip A", isVideo = true, orderIndex = 0),
                MediaAsset(projectId = 0, uriString = "content://b", label = "Clip B", isVideo = false, orderIndex = 1)
            )
        )
        val assets = repo.getProjectAssets(projectId)
        assertEquals(2, assets.size)
        assertEquals("Clip A", assets[0].label)
        assertEquals("Clip B", assets[1].label)
    }

    @Test
    fun `dashboard summary reflects real queue and draft transitions accurately`() = runTest {
        val draftId = repo.saveDraft(
            com.example.data.local.entities.ContentDraft(
                title = "Draft 1",
                body = "Body",
                hashtags = "#Tag",
                languageCode = "en",
                category = "GAMING",
                contentKind = "CAPTION",
                targetPlatform = "YOUTUBE"
            )
        )
        val itemId = repo.queueDraftForApproval(
            title = "Clip Post",
            caption = "Caption",
            hashtags = "#SmoothFF",
            platform = TargetPlatform.YOUTUBE,
            mediaType = MediaType.VIDEO,
            draftId = draftId
        )
        val initialSummary = repo.dashboardSummary.first()
        assertEquals(1, initialSummary.totalDrafts)
        assertEquals(1, initialSummary.pendingApprovals)
        assertEquals(0, initialSummary.approvedItems)

        val item = repo.approvals.first().first { it.id == itemId }
        repo.approveItem(item)
        val afterApprove = repo.dashboardSummary.first()
        assertEquals(0, afterApprove.pendingApprovals)
        assertEquals(1, afterApprove.approvedItems)

        repo.recordPublishingAction(
            approvalItemId = itemId,
            platform = TargetPlatform.YOUTUBE.name,
            action = "YOUTUBE_UPLOAD",
            status = "SUCCESS",
            remoteVideoId = "abc123",
            remoteUrl = "https://youtu.be/abc123",
            detailMessage = "Uploaded",
            updateApprovalStatus = ApprovalStatus.PUBLISHED
        )
        val afterPublish = repo.dashboardSummary.first()
        assertEquals(1, afterPublish.sharedOrPublished)
        assertEquals(0, afterPublish.approvedItems)
    }

    @Test
    fun `autopilot clamps daily item count and records run summary`() = runTest {
        val settings = repo.getAutoPilotSettings()
        repo.saveAutoPilotSettings(
            settings.copy(
                dailyItemCount = 50,
                includeEnglish = true,
                includeHindi = false,
                includeAssamese = false
            )
        )
        val created = repo.prepareAutoPilotDailyQueue()
        assertEquals(10, created)
        val updatedSettings = repo.getAutoPilotSettings()
        assertTrue(updatedSettings.lastRunAt != null)
        assertTrue(updatedSettings.lastRunSummary.contains("10 draft"))
    }

    @Test
    fun `v1_1 seeds facebook page and instagram accounts and persists chat messages`() = runTest {
        assertNotNull(repo.getConnectedAccount("FACEBOOK_PAGE"))
        assertNotNull(repo.getConnectedAccount("INSTAGRAM"))

        repo.saveChatMessage(
            com.example.data.local.entities.ChatMessage(
                role = "USER",
                text = "Create an Assamese comedy Reel"
            )
        )
        val messages = repo.chatMessages.first()
        assertEquals(1, messages.size)
        assertEquals("Create an Assamese comedy Reel", messages.first().text)

        repo.clearChat()
        assertTrue(repo.chatMessages.first().isEmpty())
    }

    @Test
    fun `three platform pack creates youtube instagram and facebook page pending items`() = runTest {
        val ids = repo.prepareThreePlatformPack(
            topic = "Bihu Comedy",
            language = CreatorLanguage.ASSAMESE,
            category = com.example.domain.model.ContentCategory.COMEDY
        )
        assertEquals(3, ids.size)
        val queued = repo.approvals.first()
        assertEquals(3, queued.size)
        assertEquals(
            setOf(
                TargetPlatform.YOUTUBE.name,
                TargetPlatform.INSTAGRAM.name,
                TargetPlatform.FACEBOOK_PAGE.name
            ),
            queued.map { it.platform }.toSet()
        )
        assertTrue(queued.all { it.status == ApprovalStatus.PENDING.name })
    }
}
