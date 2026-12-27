package com.example

import com.example.domain.model.CreatorLanguage
import com.example.media.TtsLanguageGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsVoiceEngineSafetyTest {

    @Test
    fun neverAcceptsBengaliVoiceAsAssamese() {
        assertFalse(TtsLanguageGuard.isMatchingLanguageStrict("bn-IN", CreatorLanguage.ASSAMESE))
        assertFalse(TtsLanguageGuard.isMatchingLanguageStrict("bn-BD", CreatorLanguage.ASSAMESE))
        assertFalse(TtsLanguageGuard.isMatchingLanguageStrict("bn", CreatorLanguage.ASSAMESE))
        assertTrue(TtsLanguageGuard.isMatchingLanguageStrict("as-IN", CreatorLanguage.ASSAMESE))
        assertTrue(TtsLanguageGuard.isMatchingLanguageStrict("as", CreatorLanguage.ASSAMESE))
    }

    @Test
    fun matchesHindiAndEnglishStrictly() {
        assertTrue(TtsLanguageGuard.isMatchingLanguageStrict("hi-IN", CreatorLanguage.HINDI))
        assertFalse(TtsLanguageGuard.isMatchingLanguageStrict("bn-IN", CreatorLanguage.HINDI))
        assertTrue(TtsLanguageGuard.isMatchingLanguageStrict("en-IN", CreatorLanguage.ENGLISH))
        assertTrue(TtsLanguageGuard.isMatchingLanguageStrict("en_US", CreatorLanguage.ENGLISH))
    }

    @Test
    fun identifiesMaleVoiceCandidatesAndRejectsFemale() {
        assertTrue(TtsLanguageGuard.isMaleVoiceCandidate("hi-in-x-hid-local"))
        assertTrue(TtsLanguageGuard.isMaleVoiceCandidate("en-in-male-voice", setOf("gender=male")))
        assertFalse(TtsLanguageGuard.isMaleVoiceCandidate("hi-in-x-hia-female-local"))
        assertFalse(TtsLanguageGuard.isMaleVoiceCandidate("en-in-x-ena-local"))
    }

    @Test
    fun estimatesSpeechDurationRespectingRate() {
        val normal = TtsLanguageGuard.estimateSpeechDurationMs("one two three four five six seven eight nine ten", 1.0f)
        val fast = TtsLanguageGuard.estimateSpeechDurationMs("one two three four five six seven eight nine ten", 2.0f)
        assertTrue(normal > fast)
        assertTrue(normal >= 1500L)
    }
}
