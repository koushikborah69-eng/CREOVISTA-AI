package com.example.domain.engine

import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentKind
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.TargetPlatform
import java.util.Locale

sealed interface AssistantIntent {
    data class CreateReelScript(
        val topic: String,
        val language: CreatorLanguage,
        val category: ContentCategory
    ) : AssistantIntent

    data class AnalyzeChannel(val platform: TargetPlatform?) : AssistantIntent

    data class PreparePlatformPost(
        val platform: TargetPlatform,
        val language: CreatorLanguage,
        val category: ContentCategory,
        val topic: String
    ) : AssistantIntent

    data class GenerateThumbnail(val topic: String) : AssistantIntent

    data class WriteCaptionsAndHashtags(
        val language: CreatorLanguage,
        val category: ContentCategory,
        val topic: String
    ) : AssistantIntent

    data object PrepareTodaysContent : AssistantIntent

    data class PrepareThreePlatformPack(
        val language: CreatorLanguage,
        val category: ContentCategory,
        val topic: String
    ) : AssistantIntent

    data object OpenVideoEditor : AssistantIntent

    data object OpenVoiceStudio : AssistantIntent

    data object OpenAccountManager : AssistantIntent

    data class GeneralHelp(val rawPrompt: String) : AssistantIntent
}

/**
 * Honest offline rule-based intent parser for English, Hindi, and Assamese creator commands.
 * Understands common prompts without requiring any paid API key.
 */
object AssistantCommandEngine {

    fun parse(rawInput: String): AssistantIntent {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.US)

        val language = detectLanguage(text, lower)
        val category = detectCategory(text, lower)

        return when {
            lower.contains("all three") || lower.contains("3 platform") ||
                lower.contains("three platform") || lower.contains("separate version") -> {
                AssistantIntent.PrepareThreePlatformPack(
                    language = language,
                    category = category,
                    topic = extractTopic(text, language, category)
                )
            }

            lower.contains("today's content") || lower.contains("todays content") ||
                lower.contains("today content") || lower.contains("daily content") ||
                lower.contains("auto pilot") || lower.contains("autopilot") -> {
                AssistantIntent.PrepareTodaysContent
            }

            lower.contains("analyze") || lower.contains("analytics") ||
                lower.contains("insights") || lower.contains("performance") -> {
                val target = when {
                    lower.contains("youtube") || lower.contains("yt") -> TargetPlatform.YOUTUBE
                    lower.contains("instagram") || lower.contains("ig") -> TargetPlatform.INSTAGRAM
                    lower.contains("facebook") || lower.contains("fb") -> TargetPlatform.FACEBOOK_PAGE
                    else -> null
                }
                AssistantIntent.AnalyzeChannel(target)
            }

            lower.contains("thumbnail") || lower.contains("cover") -> {
                AssistantIntent.GenerateThumbnail(extractTopic(text, language, category))
            }

            lower.contains("caption") && lower.contains("hashtag") ||
                lower.contains("write caption") || lower.contains("hashtag") -> {
                AssistantIntent.WriteCaptionsAndHashtags(
                    language = language,
                    category = category,
                    topic = extractTopic(text, language, category)
                )
            }

            lower.contains("edit this video") || lower.contains("edit video") ||
                lower.contains("trim") || lower.contains("video editor") -> {
                AssistantIntent.OpenVideoEditor
            }

            lower.contains("voice") || lower.contains("tts") || lower.contains("assamese voice") -> {
                AssistantIntent.OpenVoiceStudio
            }

            lower.contains("connect") || lower.contains("account") || lower.contains("login") -> {
                AssistantIntent.OpenAccountManager
            }

            lower.contains("reel") || lower.contains("short") ||
                (lower.contains("create") && lower.contains("comedy")) ||
                text.contains("ৰীল") || text.contains("रील") -> {
                AssistantIntent.CreateReelScript(
                    topic = extractTopic(text, language, category),
                    language = language,
                    category = category
                )
            }

            lower.contains("facebook") || lower.contains("fb post") -> {
                AssistantIntent.PreparePlatformPost(
                    platform = if (lower.contains("page")) TargetPlatform.FACEBOOK_PAGE else TargetPlatform.FACEBOOK,
                    language = language,
                    category = category,
                    topic = extractTopic(text, language, category)
                )
            }

            lower.contains("instagram") || lower.contains("ig post") -> {
                AssistantIntent.PreparePlatformPost(
                    platform = TargetPlatform.INSTAGRAM,
                    language = language,
                    category = category,
                    topic = extractTopic(text, language, category)
                )
            }

            lower.contains("youtube") || lower.contains("yt post") -> {
                AssistantIntent.PreparePlatformPost(
                    platform = TargetPlatform.YOUTUBE,
                    language = language,
                    category = category,
                    topic = extractTopic(text, language, category)
                )
            }

            else -> AssistantIntent.GeneralHelp(text)
        }
    }

    private fun detectLanguage(text: String, lower: String): CreatorLanguage = when {
        lower.contains("assamese") || lower.contains("axomiya") ||
            text.contains("অসমীয়া") || text.any { it in '\u0980'..'\u09FF' } -> CreatorLanguage.ASSAMESE
        lower.contains("hindi") || text.contains("हिंदी") ||
            text.any { it in '\u0900'..'\u097F' } -> CreatorLanguage.HINDI
        else -> CreatorLanguage.ENGLISH
    }

    private fun detectCategory(text: String, lower: String): ContentCategory = when {
        lower.contains("comedy") || lower.contains("funny") || lower.contains("joke") ||
            text.contains("কমেডী") || text.contains("कॉमेडी") -> ContentCategory.COMEDY
        lower.contains("game") || lower.contains("gaming") || lower.contains("free fire") ||
            lower.contains("clutch") -> ContentCategory.GAMING
        lower.contains("vlog") -> ContentCategory.VLOG
        lower.contains("motiv") -> ContentCategory.MOTIVATION
        lower.contains("tech") || lower.contains("tip") -> ContentCategory.TECH
        lower.contains("festival") || lower.contains("bihu") -> ContentCategory.FESTIVAL
        else -> ContentCategory.GAMING
    }

    private fun extractTopic(text: String, language: CreatorLanguage, category: ContentCategory): String {
        val aboutMatch = Regex("(?i)(?:about|on|for)\\s+(.+)").find(text)
        val raw = aboutMatch?.groupValues?.getOrNull(1)?.trim()
        if (!raw.isNullOrBlank()) return raw.take(48)
        return when (category) {
            ContentCategory.COMEDY -> when (language) {
                CreatorLanguage.ASSAMESE -> "বন্ধুৰ আড্ডা কমেডী"
                CreatorLanguage.HINDI -> "दोस्त का मजेदार बहाना"
                CreatorLanguage.ENGLISH -> "Relatable Friend Comedy"
            }
            ContentCategory.GAMING -> when (language) {
                CreatorLanguage.ASSAMESE -> "ফাইনেল জ’ন ক্লাচ"
                CreatorLanguage.HINDI -> "फाइनल ज़ोन क्लच"
                CreatorLanguage.ENGLISH -> "Final Zone Clutch"
            }
            ContentCategory.VLOG -> "Daily Creator Vlog"
            ContentCategory.MOTIVATION -> "Daily Focus & Hustle"
            ContentCategory.TECH -> "Android Creator Tips"
            ContentCategory.FESTIVAL -> "Bihu Celebration Reel"
            ContentCategory.TUTORIAL -> "Quick Editing Tip"
            ContentCategory.ALL -> "Today's Highlight"
        }
    }
}
