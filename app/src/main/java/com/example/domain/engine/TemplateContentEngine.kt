package com.example.domain.engine

import com.example.data.local.entities.ContentTemplate
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentKind
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.GeneratedContentResult
import com.example.domain.model.SubtitleCue

/**
 * Honest offline rule-based / template content generator.
 * Never claims output is produced by a generative LLM model.
 */
object TemplateContentEngine {

    const val SOURCE_LABEL = "Offline Template (Rule-Based)"

    fun generate(
        topic: String,
        language: CreatorLanguage,
        category: ContentCategory,
        kind: ContentKind,
        templates: List<ContentTemplate>
    ): GeneratedContentResult {
        val cleanTopic = topic.trim().ifBlank { defaultTopicFor(language, category) }
        val topicTag = cleanTopic
            .replace(Regex("[^\\p{L}\\p{N}]+"), "")
            .take(24)
            .ifBlank { "Creator" }

        val match = templates.firstOrNull {
            it.languageCode.equals(language.code, ignoreCase = true) &&
                it.contentKind.equals(kind.name, ignoreCase = true) &&
                it.category.equals(category.name, ignoreCase = true)
        } ?: templates.firstOrNull {
            it.languageCode.equals(language.code, ignoreCase = true) &&
                it.contentKind.equals(kind.name, ignoreCase = true)
        } ?: templates.firstOrNull {
            it.languageCode.equals(language.code, ignoreCase = true)
        }

        val rawTitle = match?.titlePattern ?: fallbackTitle(language, kind)
        val rawBody = match?.bodyPattern ?: fallbackBody(language, kind)
        val rawHashtags = match?.hashtagsPattern ?: fallbackHashtags(language)

        val title = applyTokens(rawTitle, cleanTopic, topicTag)
        val body = applyTokens(rawBody, cleanTopic, topicTag)
        val hashtags = applyTokens(rawHashtags, cleanTopic, topicTag)
        val cues = if (kind == ContentKind.SCRIPT || kind == ContentKind.CAPTION) {
            buildSubtitleCuesFromScript(body)
        } else {
            emptyList()
        }

        return GeneratedContentResult(
            kind = kind,
            language = language,
            category = category,
            topic = cleanTopic,
            title = title,
            body = body,
            hashtags = hashtags,
            subtitleCues = cues,
            sourceLabel = SOURCE_LABEL
        )
    }

    /**
     * Automatically slices a script or caption into readable timed subtitle cues.
     */
    fun buildSubtitleCuesFromScript(
        script: String,
        totalDurationMs: Long = 15_000L
    ): List<SubtitleCue> {
        val normalized = script
            .lines()
            .map { it.trim().replace(Regex("^\\[[^]]+]\\s*"), "") }
            .filter { it.isNotBlank() }

        val chunks = if (normalized.size >= 2) {
            normalized
        } else {
            script.split(Regex("[.!?।]+|\\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf(script.trim()).filter { it.isNotBlank() } }
        }

        if (chunks.isEmpty()) return emptyList()

        val perChunkMs = (totalDurationMs / chunks.size).coerceAtLeast(1500L)
        return chunks.mapIndexed { index, line ->
            val start = index * perChunkMs
            val end = start + perChunkMs
            SubtitleCue(
                index = index + 1,
                startMs = start,
                endMs = end,
                text = line.take(90)
            )
        }
    }

    fun formatTimestamp(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }

    private fun applyTokens(pattern: String, topic: String, topicTag: String): String =
        pattern
            .replace("{topic}", topic)
            .replace("{topicTag}", topicTag)

    private fun defaultTopicFor(language: CreatorLanguage, category: ContentCategory): String =
        when (language) {
            CreatorLanguage.ENGLISH -> if (category == ContentCategory.GAMING) "Final Zone Clutch" else "Daily Creator Tip"
            CreatorLanguage.HINDI -> if (category == ContentCategory.GAMING) "फाइनल ज़ोन क्लच" else "डेली क्रिएटर टिप"
            CreatorLanguage.ASSAMESE -> if (category == ContentCategory.GAMING) "ফাইনেল জ’ন ক্লাচ" else "দৈনিক ক্ৰিয়েটৰ টিপ"
        }

    private fun fallbackTitle(language: CreatorLanguage, kind: ContentKind): String = when (language) {
        CreatorLanguage.ENGLISH -> "{topic} — ${kind.displayName}"
        CreatorLanguage.HINDI -> "{topic} — ${kind.displayName}"
        CreatorLanguage.ASSAMESE -> "{topic} — ${kind.displayName}"
    }

    private fun fallbackBody(language: CreatorLanguage, kind: ContentKind): String = when (language) {
        CreatorLanguage.ENGLISH -> "Ready-to-edit offline ${kind.displayName.lowercase()} for {topic}. Share your thoughts below and follow for daily updates!"
        CreatorLanguage.HINDI -> "{topic} के लिए ऑफलाइन टेम्पलेट ${kind.displayName}। अपनी राय कमेंट में लिखें और रोज़ाना अपडेट के लिए फॉलो करें!"
        CreatorLanguage.ASSAMESE -> "{topic} ৰ বাবে অফলাইন টেমপ্লেট ${kind.displayName}। আপোনাৰ মতামত কমেন্টত জনাওক আৰু দৈনিক আপডেটৰ বাবে ফলো কৰক!"
    }

    private fun fallbackHashtags(language: CreatorLanguage): String = when (language) {
        CreatorLanguage.ENGLISH -> "#{topicTag} #Creator #Shorts #Reels #SmoothFF"
        CreatorLanguage.HINDI -> "#{topicTag} #HindiCreator #Shorts #FreeFireHindi #SmoothFF"
        CreatorLanguage.ASSAMESE -> "#{topicTag} #AssameseCreator #Assam #Axom #SmoothFF"
    }
}
