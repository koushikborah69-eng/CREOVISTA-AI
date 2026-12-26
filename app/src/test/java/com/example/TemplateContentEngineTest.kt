package com.example

import com.example.data.local.AppDatabase
import com.example.domain.engine.TemplateContentEngine
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentKind
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.VideoClipItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateContentEngineTest {

    private val templates = AppDatabase.defaultTemplates()

    @Test
    fun `english gaming caption is clearly labeled as offline template`() {
        val res = TemplateContentEngine.generate(
            topic = "1v4 Final Zone",
            language = CreatorLanguage.ENGLISH,
            category = ContentCategory.GAMING,
            kind = ContentKind.CAPTION,
            templates = templates
        )
        assertTrue(res.sourceLabel.contains("Offline Template", ignoreCase = true))
        assertTrue(res.body.contains("1v4 Final Zone"))
        assertTrue(res.hashtags.contains("#FreeFire"))
    }

    @Test
    fun `hindi and assamese generation preserves script and topic`() {
        val hi = TemplateContentEngine.generate(
            topic = "हेडशॉट टिप्स",
            language = CreatorLanguage.HINDI,
            category = ContentCategory.GAMING,
            kind = ContentKind.CAPTION,
            templates = templates
        )
        val asRes = TemplateContentEngine.generate(
            topic = "গেমিং হাইলাইট",
            language = CreatorLanguage.ASSAMESE,
            category = ContentCategory.GAMING,
            kind = ContentKind.CAPTION,
            templates = templates
        )
        assertTrue(hi.body.contains("हेडशॉट टिप्स"))
        assertTrue(asRes.body.contains("গেমিং হাইলাইট"))
    }

    @Test
    fun `script builds timed subtitle cues`() {
        val script = """
            [0-5s Hook] Watch this clutch play!
            [5-15s Setup] I stayed behind the glue wall.
            [15-30s Action] One tap headshot to end it.
        """.trimIndent()
        val cues = TemplateContentEngine.buildSubtitleCuesFromScript(script, totalDurationMs = 9000L)
        assertEquals(3, cues.size)
        assertEquals("00:00", TemplateContentEngine.formatTimestamp(cues.first().startMs))
        assertTrue(cues.first().text.contains("Watch this clutch play"))
    }

    @Test
    fun `video clip effective duration respects trim and speed`() {
        val clip = VideoClipItem(
            id = "c1",
            uriString = "content://media/1",
            label = "Clip 1",
            isVideo = true,
            durationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L,
            speed = 2.0f
        )
        assertEquals(3_000L, clip.effectiveDurationMs)
    }

    @Test
    fun `video clip effective duration clamps very low speed and short trim`() {
        val clip = VideoClipItem(
            id = "c2",
            uriString = "content://media/2",
            label = "Clip 2",
            isVideo = true,
            durationMs = 1000L,
            trimStartMs = 800L,
            trimEndMs = 800L,
            speed = 0.1f
        )
        // Minimum trim range is 500ms, speed clamped to 0.25f -> 2000ms
        assertEquals(2_000L, clip.effectiveDurationMs)
    }
}
