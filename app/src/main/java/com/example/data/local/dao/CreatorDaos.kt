package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.ApprovalItem
import com.example.data.local.entities.AutoPilotSettings
import com.example.data.local.entities.ConnectedAccount
import com.example.data.local.entities.ContentDraft
import com.example.data.local.entities.ContentTemplate
import com.example.data.local.entities.MediaAsset
import com.example.data.local.entities.MediaProject
import com.example.data.local.entities.PublishingRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentDraftDao {
    @Query("SELECT * FROM content_drafts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ContentDraft>>

    @Query("SELECT * FROM content_drafts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ContentDraft?

    @Query("SELECT COUNT(*) FROM content_drafts")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(draft: ContentDraft): Long

    @Update
    suspend fun update(draft: ContentDraft)

    @Delete
    suspend fun delete(draft: ContentDraft)
}

@Dao
interface MediaProjectDao {
    @Query("SELECT * FROM media_projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MediaProject>>

    @Query("SELECT * FROM media_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MediaProject?

    @Query("SELECT COUNT(*) FROM media_projects")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: MediaProject): Long

    @Update
    suspend fun update(project: MediaProject)

    @Query("DELETE FROM media_projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MediaAssetDao {
    @Query("SELECT * FROM media_assets WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeForProject(projectId: Long): Flow<List<MediaAsset>>

    @Query("SELECT * FROM media_assets WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getForProject(projectId: Long): List<MediaAsset>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(assets: List<MediaAsset>)

    @Query("DELETE FROM media_assets WHERE projectId = :projectId")
    suspend fun deleteForProject(projectId: Long)
}

@Dao
interface ApprovalItemDao {
    @Query("SELECT * FROM approval_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ApprovalItem>>

    @Query("SELECT * FROM approval_items WHERE status = :status ORDER BY createdAt DESC")
    fun observeByStatus(status: String): Flow<List<ApprovalItem>>

    @Query("SELECT * FROM approval_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ApprovalItem?

    @Query("SELECT COUNT(*) FROM approval_items WHERE status = :status")
    fun observeCountByStatus(status: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ApprovalItem): Long

    @Update
    suspend fun update(item: ApprovalItem)

    @Delete
    suspend fun delete(item: ApprovalItem)
}

@Dao
interface PublishingRecordDao {
    @Query("SELECT * FROM publishing_records ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<PublishingRecord>>

    @Query("SELECT * FROM publishing_records WHERE approvalItemId = :approvalId ORDER BY recordedAt DESC")
    fun observeForApproval(approvalId: Long): Flow<List<PublishingRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PublishingRecord): Long
}

@Dao
interface AutoPilotSettingsDao {
    @Query("SELECT * FROM auto_pilot_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AutoPilotSettings?>

    @Query("SELECT * FROM auto_pilot_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): AutoPilotSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AutoPilotSettings)
}

@Dao
interface ConnectedAccountDao {
    @Query("SELECT * FROM connected_accounts ORDER BY platform ASC")
    fun observeAll(): Flow<List<ConnectedAccount>>

    @Query("SELECT * FROM connected_accounts WHERE platform = :platform LIMIT 1")
    fun observeByPlatform(platform: String): Flow<ConnectedAccount?>

    @Query("SELECT * FROM connected_accounts WHERE platform = :platform LIMIT 1")
    suspend fun getByPlatform(platform: String): ConnectedAccount?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: ConnectedAccount)
}

@Dao
interface ContentTemplateDao {
    @Query("SELECT * FROM content_templates ORDER BY languageCode ASC, category ASC")
    fun observeAll(): Flow<List<ContentTemplate>>

    @Query(
        "SELECT * FROM content_templates " +
            "WHERE languageCode = :languageCode AND contentKind = :contentKind " +
            "AND (category = :category OR category = 'ALL')"
    )
    suspend fun findMatching(
        languageCode: String,
        contentKind: String,
        category: String
    ): List<ContentTemplate>

    @Query("SELECT COUNT(*) FROM content_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<ContentTemplate>)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC, id ASC")
    fun observeAll(): Flow<List<com.example.data.local.entities.ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: com.example.data.local.entities.ChatMessage): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}
