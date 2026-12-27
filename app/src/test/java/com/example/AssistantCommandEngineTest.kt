package com.example

import com.example.domain.engine.AssistantCommandEngine
import com.example.domain.engine.AssistantIntent
import com.example.domain.model.ContentCategory
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.TargetPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantCommandEngineTest {

    @Test
    fun parsesAssameseComedyReel() {
        val intent = AssistantCommandEngine.parse("Create an Assamese comedy Reel")
        assertTrue(intent is AssistantIntent.CreateReelScript)
        val reel = intent as AssistantIntent.CreateReelScript
        assertEquals(CreatorLanguage.ASSAMESE, reel.language)
        assertEquals(ContentCategory.COMEDY, reel.category)
    }

    @Test
    fun parsesYouTubeAnalysis() {
        val intent = AssistantCommandEngine.parse("Analyze my YouTube channel")
        assertTrue(intent is AssistantIntent.AnalyzeChannel)
        assertEquals(TargetPlatform.YOUTUBE, (intent as AssistantIntent.AnalyzeChannel).platform)
    }

    @Test
    fun parsesThreePlatformPack() {
        val intent = AssistantCommandEngine.parse("Create separate versions for all three platforms")
        assertTrue(intent is AssistantIntent.PrepareThreePlatformPack)
    }

    @Test
    fun parsesFacebookPost() {
        val intent = AssistantCommandEngine.parse("Prepare a Facebook post about morning vlog")
        assertTrue(intent is AssistantIntent.PreparePlatformPost)
        val post = intent as AssistantIntent.PreparePlatformPost
        assertEquals(TargetPlatform.FACEBOOK, post.platform)
        assertEquals(ContentCategory.VLOG, post.category)
    }

    @Test
    fun parsesTodaysContentAndThumbnail() {
        assertTrue(AssistantCommandEngine.parse("Prepare today's content") is AssistantIntent.PrepareTodaysContent)
        assertTrue(AssistantCommandEngine.parse("Generate a thumbnail") is AssistantIntent.GenerateThumbnail)
        assertTrue(AssistantCommandEngine.parse("Write captions and hashtags") is AssistantIntent.WriteCaptionsAndHashtags)
    }
}
