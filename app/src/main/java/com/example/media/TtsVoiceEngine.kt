package com.example.media

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.domain.model.CreatorLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

data class TtsUiStatus(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isSynthesizing: Boolean = false,
    val statusMessage: String = "Initializing Android Text-to-Speech...",
    val languageAvailability: Map<CreatorLanguage, String> = emptyMap(),
    val lastAudioFilePath: String? = null
)

/**
 * Built-in Android Text-to-Speech engine (100% free, zero API keys).
 * Honestly reports when Assamese/Hindi offline voices are not installed on device.
 */
class TtsVoiceEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private val _status = MutableStateFlow(TtsUiStatus())
    val status: StateFlow<TtsUiStatus> = _status.asStateFlow()

    init {
        initEngine()
    }

    private fun initEngine() {
        tts = TextToSpeech(context.applicationContext) { code ->
            if (code == TextToSpeech.SUCCESS) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _status.value = _status.value.copy(
                            isSpeaking = true,
                            statusMessage = "Speaking voiceover..."
                        )
                    }

                    override fun onDone(utteranceId: String?) {
                        val wasSynth = utteranceId?.startsWith("synth_") == true
                        _status.value = _status.value.copy(
                            isSpeaking = false,
                            isSynthesizing = false,
                            statusMessage = if (wasSynth) {
                                "WAV voiceover saved locally and ready to attach."
                            } else {
                                "Playback finished."
                            }
                        )
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _status.value = _status.value.copy(
                            isSpeaking = false,
                            isSynthesizing = false,
                            statusMessage = "TTS error. Check installed device voice data."
                        )
                    }
                })
                refreshLanguageAvailability()
            } else {
                _status.value = _status.value.copy(
                    isReady = false,
                    statusMessage = "Android TTS service is unavailable on this device."
                )
            }
        }
    }

    fun refreshLanguageAvailability() {
        val engine = tts ?: return
        val map = CreatorLanguage.entries.associateWith { lang ->
            val result = engine.isLanguageAvailable(Locale.forLanguageTag(lang.bcp47))
            when (result) {
                TextToSpeech.LANG_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> "Voice Installed"
                TextToSpeech.LANG_MISSING_DATA -> "Voice Pack Missing (System Settings)"
                else -> "Fallback Voice Used"
            }
        }
        _status.value = _status.value.copy(
            isReady = true,
            languageAvailability = map,
            statusMessage = "Android TTS ready (offline built-in)"
        )
    }

    fun speak(
        text: String,
        language: CreatorLanguage,
        rate: Float = 1.0f,
        pitch: Float = 1.0f
    ) {
        val engine = tts ?: return
        if (text.isBlank()) {
            _status.value = _status.value.copy(statusMessage = "Enter a script before speaking.")
            return
        }
        val localeResult = engine.setLanguage(Locale.forLanguageTag(language.bcp47))
        val fallbackNote = if (localeResult == TextToSpeech.LANG_MISSING_DATA ||
            localeResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            " (${language.displayName} pack not installed; using device default)"
        } else ""
        engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        _status.value = _status.value.copy(statusMessage = "Speaking...$fallbackNote")
        engine.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, "speak_${System.currentTimeMillis()}")
    }

    fun synthesizeToWav(
        text: String,
        language: CreatorLanguage,
        rate: Float = 1.0f,
        pitch: Float = 1.0f
    ): String? {
        val engine = tts ?: return null
        if (text.isBlank()) {
            _status.value = _status.value.copy(statusMessage = "Enter a script before saving audio.")
            return null
        }
        val voiceDir = File(context.filesDir, "voice").apply { mkdirs() }
        val file = File(voiceDir, "tts_${language.code}_${System.currentTimeMillis()}.wav")
        engine.setLanguage(Locale.forLanguageTag(language.bcp47))
        engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        _status.value = _status.value.copy(
            isSynthesizing = true,
            statusMessage = "Saving WAV audio file...",
            lastAudioFilePath = file.absolutePath
        )
        val res = engine.synthesizeToFile(text.trim(), null, file, "synth_${System.currentTimeMillis()}")
        if (res != TextToSpeech.SUCCESS) {
            _status.value = _status.value.copy(
                isSynthesizing = false,
                statusMessage = "Could not synthesize audio on this device."
            )
            return null
        }
        return file.absolutePath
    }

    fun stop() {
        tts?.stop()
        _status.value = _status.value.copy(isSpeaking = false, isSynthesizing = false, statusMessage = "Stopped.")
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
