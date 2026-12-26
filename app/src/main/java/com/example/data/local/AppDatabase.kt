package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ApprovalItemDao
import com.example.data.local.dao.AutoPilotSettingsDao
import com.example.data.local.dao.ConnectedAccountDao
import com.example.data.local.dao.ContentDraftDao
import com.example.data.local.dao.ContentTemplateDao
import com.example.data.local.dao.MediaAssetDao
import com.example.data.local.dao.MediaProjectDao
import com.example.data.local.dao.PublishingRecordDao
import com.example.data.local.entities.ApprovalItem
import com.example.data.local.entities.AutoPilotSettings
import com.example.data.local.entities.ConnectedAccount
import com.example.data.local.entities.ContentDraft
import com.example.data.local.entities.ContentTemplate
import com.example.data.local.entities.MediaAsset
import com.example.data.local.entities.MediaProject
import com.example.data.local.entities.PublishingRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ContentDraft::class,
        MediaProject::class,
        MediaAsset::class,
        ApprovalItem::class,
        PublishingRecord::class,
        AutoPilotSettings::class,
        ConnectedAccount::class,
        ContentTemplate::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contentDraftDao(): ContentDraftDao
    abstract fun mediaProjectDao(): MediaProjectDao
    abstract fun mediaAssetDao(): MediaAssetDao
    abstract fun approvalItemDao(): ApprovalItemDao
    abstract fun publishingRecordDao(): PublishingRecordDao
    abstract fun autoPilotSettingsDao(): AutoPilotSettingsDao
    abstract fun connectedAccountDao(): ConnectedAccountDao
    abstract fun contentTemplateDao(): ContentTemplateDao

    companion object {
        const val DB_NAME = "ai_social_creator.db"

        /**
         * Example explicit migration hook preserved for future schema evolution.
         * Never use destructive migrations silently for user-authored drafts/history.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved for future schema upgrades without losing user records.
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(SeedCallback())
                    .build()
                    .also { db ->
                        INSTANCE = db
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultsIfEmpty(db)
                        }
                    }
            }
        }

        suspend fun seedDefaultsIfEmpty(db: AppDatabase) {
            if (db.autoPilotSettingsDao().getSettings() == null) {
                db.autoPilotSettingsDao().upsert(AutoPilotSettings())
            }
            if (db.connectedAccountDao().getByPlatform("YOUTUBE") == null) {
                db.connectedAccountDao().upsert(
                    ConnectedAccount(
                        platform = "YOUTUBE",
                        accountDisplayName = "smooth ff gaming",
                        handleOrMode = "smooth_ff009",
                        isConnected = false,
                        statusMessage = "Not connected — Google OAuth Client ID required"
                    )
                )
            }
            if (db.connectedAccountDao().getByPlatform("FACEBOOK") == null) {
                db.connectedAccountDao().upsert(
                    ConnectedAccount(
                        platform = "FACEBOOK",
                        accountDisplayName = "Facebook Personal Profile",
                        handleOrMode = "Professional Mode (Share Intent)",
                        isConnected = false,
                        statusMessage = "Official Android Share Intent ready — user confirms Share"
                    )
                )
            }
            if (db.contentTemplateDao().count() == 0) {
                db.contentTemplateDao().insertAll(defaultTemplates())
            }
        }

        private class SeedCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { instance ->
                    CoroutineScope(Dispatchers.IO).launch {
                        seedDefaultsIfEmpty(instance)
                    }
                }
            }
        }

        fun defaultTemplates(): List<ContentTemplate> = listOf(
            // ENGLISH — Captions
            ContentTemplate(
                languageCode = "en",
                category = "GAMING",
                contentKind = "CAPTION",
                titlePattern = "{topic} — Clutch Highlight",
                bodyPattern = "Locked in for {topic}! Watch how that final round played out on smooth ff gaming. Drop your best sensitivity tip in the comments and subscribe for more daily highlights.",
                hashtagsPattern = "#FreeFire #GamingIndia #SmoothFF #ClutchPlay #MobileGaming #Shorts"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "ALL",
                contentKind = "CAPTION",
                titlePattern = "{topic} | Quick Creator Update",
                bodyPattern = "New drop: {topic}. Keeping it simple, authentic, and consistent every day. Save this post for later and share it with a friend who needs to see this!",
                hashtagsPattern = "#ContentCreator #DailyCreator #Reels #Shorts #AssamCreator #India"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "GAMING",
                contentKind = "SCRIPT",
                titlePattern = "60s Script: {topic}",
                bodyPattern = "[0-5s Hook] Stop scrolling — you have to see this {topic} moment!\n[5-20s Setup] Here is the loadout and map position I used before the rush started.\n[20-45s Action] Watch the timing on the glue wall and headshot rotation.\n[45-60s CTA] Would you take that fight? Comment your rank and subscribe to smooth ff gaming.",
                hashtagsPattern = "#GamingScript #FreeFireShorts #SmoothFF009 #Gameplay"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "ALL",
                contentKind = "TITLE",
                titlePattern = "{topic} — 3 Quick Tips You Should Try Today!",
                bodyPattern = "1) {topic} Explained in 30 Seconds\n2) Stop Making This Mistake in {topic}\n3) Pro Breakdown: {topic} (Full Guide)\n4) Unbelievable {topic} Moment Caught on Camera\n5) Smooth FF Plays: {topic}",
                hashtagsPattern = "#CreatorTitles #YouTubeShorts #GrowthTips"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "ALL",
                contentKind = "HASHTAGS",
                titlePattern = "Hashtag Set: {topic}",
                bodyPattern = "Broad reach: #Shorts #Reels #TrendingIndia #CreatorLife\nNiche tags: #SmoothFF #FreeFireIndia #GamingCommunity #MobileEsports\nTopic focus: #{topicTag} #DailyUpload #ViralClip #NortheastIndia",
                hashtagsPattern = "#Shorts #Reels #{topicTag} #SmoothFF #FreeFireIndia #Creator"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "ALL",
                contentKind = "DESCRIPTION",
                titlePattern = "YouTube Description: {topic}",
                bodyPattern = "Welcome back to smooth ff gaming (smooth_ff009)! In this video we cover {topic}.\n\nWhat you will see:\n- Key highlights & timing breakdown\n- Practical settings and tips\n- Real unscripted gameplay\n\nFollow & support by liking, commenting, and sharing responsibly. Note: Caption prepared using offline templates.",
                hashtagsPattern = "#SmoothFF009 #FreeFire #Gaming #Shorts"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "ALL",
                contentKind = "IDEAS",
                titlePattern = "5 Short-Form Ideas for {topic}",
                bodyPattern = "1. Before vs After showing progress in {topic}.\n2. 3 fast mistakes beginners make with {topic}.\n3. One-take reaction clip to a classic {topic} play.\n4. Quick HUD / setup tour tailored for {topic}.\n5. Answering the top viewer question about {topic}.",
                hashtagsPattern = "#ContentIdeas #ShortsIdeas #DailyCreator"
            ),
            ContentTemplate(
                languageCode = "en",
                category = "ALL",
                contentKind = "PHOTO_TEXT",
                titlePattern = "{topic}",
                bodyPattern = "LEVEL UP YOUR {topic} — New Upload Live Soon!",
                hashtagsPattern = "#CreatorPost #PhotoCard #{topicTag}"
            ),

            // HINDI — Templates
            ContentTemplate(
                languageCode = "hi",
                category = "GAMING",
                contentKind = "CAPTION",
                titlePattern = "{topic} — दमदार गेमप्ले क्लिप",
                bodyPattern = "आज के गेम में {topic} ने पूरा मैच पलट दिया! smooth ff gaming पर ऐसे ही धमाकेदार शॉर्ट्स के लिए लाइक करें, कमेंट में अपनी रैंक बताएं और शेयर करना न भूलें।",
                hashtagsPattern = "#FreeFireHindi #GamingIndia #SmoothFF #DesiGamer #ShortsHindi #Headshot"
            ),
            ContentTemplate(
                languageCode = "hi",
                category = "ALL",
                contentKind = "CAPTION",
                titlePattern = "{topic} | आज की खास पोस्ट",
                bodyPattern = "{topic} पर यह नया अपडेट जरूर देखें! सरल, साफ़ और असरदार कंटेंट हर रोज़। अगर यह पसंद आया हो तो सेव करें और दोस्तों के साथ शेयर करें।",
                hashtagsPattern = "#HindiCreator #DesiReels #TrendingHindi #India #DailyPost"
            ),
            ContentTemplate(
                languageCode = "hi",
                category = "ALL",
                contentKind = "SCRIPT",
                titlePattern = "वीडियो स्क्रिप्ट: {topic}",
                bodyPattern = "[0-5 सेकंड हुक] रुकिए! क्या आपने {topic} का यह कमाल पहले देखा है?\n[5-20 सेकंड सेटअप] आज हम बिल्कुल आसान भाषा में समझेंगे कि {topic} में सबसे सही रणनीति क्या है।\n[20-45 सेकंड मुख्य भाग] सही टाइमिंग और फोकस से आप भी अपना गेम या कंटेंट बेहतर बना सकते हैं।\n[45-60 सेकंड अपील] अपना अनुभव कमेंट में लिखें और smooth ff gaming को सब्सक्राइब करें!",
                hashtagsPattern = "#HindiScript #YouTubeShorts #CreatorHindi #GamingTips"
            ),
            ContentTemplate(
                languageCode = "hi",
                category = "ALL",
                contentKind = "TITLE",
                titlePattern = "{topic} — 3 जबरदस्त टिप्स हिंदी में!",
                bodyPattern = "1) {topic} का सबसे आसान तरीका (सिर्फ 60 सेकंड में)\n2) {topic} में ये बड़ी गलती कभी न करें!\n3) असली प्रो प्लेयर की तरह {topic} कैसे करें\n4) चौंका देने वाला {topic} मोमेंट\n5) Smooth FF स्पेशल: {topic}",
                hashtagsPattern = "#HindiTitle #YouTubeIndia #Shorts"
            ),
            ContentTemplate(
                languageCode = "hi",
                category = "ALL",
                contentKind = "HASHTAGS",
                titlePattern = "हैशटैग सेट: {topic}",
                bodyPattern = "लोकप्रिय: #ShortsHindi #DesiCreator #TrendingIndia #ViralReels\nगेमिंग: #FreeFireHindi #SmoothFF009 #HindiGamer #MobileGaming\nविषय: #{topicTag} #DailyHindi #YouTubeIndia",
                hashtagsPattern = "#ShortsHindi #FreeFireHindi #{topicTag} #SmoothFF #India"
            ),
            ContentTemplate(
                languageCode = "hi",
                category = "ALL",
                contentKind = "PHOTO_TEXT",
                titlePattern = "{topic}",
                bodyPattern = "{topic} • नया धमाकेदार वीडियो जल्द!",
                hashtagsPattern = "#HindiPost #DesiGamer #{topicTag}"
            ),

            // ASSAMESE — Templates
            ContentTemplate(
                languageCode = "as",
                category = "GAMING",
                contentKind = "CAPTION",
                titlePattern = "{topic} — দমদাৰ গেমপ্লে",
                bodyPattern = "আজিৰ মেচত {topic} সঁচাকৈয়ে অসাধাৰণ আছিল! smooth ff gaming চেনেলত এনেকুৱা অসমীয়া গেমিং শ্বৰ্টছ চাবলৈ লাইক, কমেন্ট আৰু শ্বেয়াৰ কৰিবলৈ নাপাহৰিব।",
                hashtagsPattern = "#AssameseGaming #FreeFireAssam #SmoothFF #AssamCreator #ShortsAssam #Axom"
            ),
            ContentTemplate(
                languageCode = "as",
                category = "ALL",
                contentKind = "CAPTION",
                titlePattern = "{topic} | আজিৰ বিশেষ আপডেট",
                bodyPattern = "{topic} বিষয়ক এই নতুন পোষ্টটো চাওক! অসমীয়া ভাষাত সহজ আৰু সুন্দৰ কন্টেন্ট প্ৰতিদিনে। ভাল লাগিলে ছেভ কৰক আৰু বন্ধুসকলৰ লগত শ্বেয়াৰ কৰক।",
                hashtagsPattern = "#Assam #AssameseCreator #NortheastIndia #ReelsAssam #Axom"
            ),
            ContentTemplate(
                languageCode = "as",
                category = "ALL",
                contentKind = "SCRIPT",
                titlePattern = "ভিডিঅ’ স্ক্ৰিপ্ট: {topic}",
                bodyPattern = "[০-৫ চেকেণ্ড হুক] নমস্কাৰ বন্ধু! {topic} ৰ এই বিশেষ মুহূর্তটো চাওক।\n[৫-২০ চেকেণ্ড আৰম্ভণি] আজি আমি সহজকৈ চাম {topic} ত কেনেকৈ ভাল ফলাফল পাব পাৰি।\n[২০-৪৫ চেকেণ্ড মূল অংশ] সঠিক সময়ত সিদ্ধান্ত আৰু অনুশীলনে আপোনাক সদায় আগুৱাই নিব।\n[৪৫-৬০ চেকেণ্ড শেষ] আপোনাৰ মতামত কমেন্টত লিখক আৰু smooth ff gaming চেনেলটো ছাবস্ক্ৰাইব কৰক।",
                hashtagsPattern = "#AssameseScript #AssamYouTuber #SmoothFF009 #Shorts"
            ),
            ContentTemplate(
                languageCode = "as",
                category = "ALL",
                contentKind = "TITLE",
                titlePattern = "{topic} — ৩টা সহজ উপায় অসমীয়াত!",
                bodyPattern = "1) {topic} বুজি লওক মাত্ৰ ১ মিনিটত\n2) {topic} ত এই ভুলটো কেতিয়াও নকৰিব\n3) অসমীয়া গেমাৰৰ {topic} হাইলাইট\n4) আজিৰ শ্ৰেষ্ঠ {topic} মুহূর্ত\n5) Smooth FF স্পেচিয়েল: {topic}",
                hashtagsPattern = "#AssameseTitle #AssamCreator #Shorts"
            ),
            ContentTemplate(
                languageCode = "as",
                category = "ALL",
                contentKind = "HASHTAGS",
                titlePattern = "হেশ্বটেগ চেট: {topic}",
                bodyPattern = "জনপ্ৰিয়: #Assam #Axom #AssameseReels #NortheastIndia\nগেমিং: #AssameseGaming #FreeFireAssam #SmoothFF009 #Guwahati\nবিষয়: #{topicTag} #DailyAssam #AssamCreator",
                hashtagsPattern = "#Assam #AssameseGaming #{topicTag} #SmoothFF #Axom"
            ),
            ContentTemplate(
                languageCode = "as",
                category = "ALL",
                contentKind = "PHOTO_TEXT",
                titlePattern = "{topic}",
                bodyPattern = "{topic} • নতুন ভিডিঅ’ আহি আছে!",
                hashtagsPattern = "#AssamesePost #AssamCreator #{topicTag}"
            )
        )
    }
}
