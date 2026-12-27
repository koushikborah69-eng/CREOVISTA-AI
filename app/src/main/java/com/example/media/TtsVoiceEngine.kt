package com.example.media

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.domain.model.CreatorLanguage
import com.example.domain.model.VoiceOption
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
    val availableVoices: Map<CreatorLanguage, List<VoiceOption>> = emptyMap(),
    val selectedVoiceName: String? = null,
    val assameseTrulyInstalled: Boolean = false,
    val lastAudioFilePath: String? = null,
    val estimatedDurationMs: Long = 0L
)

/**
 * Pure helper functions separated for JVM unit testing.
 * Strictly refuses to label Bengali (`bn`) voices as Assamese (`as`).
 */
object TtsLanguageGuard {

    fun isMatchingLanguageStrict(voiceLocaleTag: String, language: CreatorLanguage): Boolean {
        val tag = voiceLocaleTag.lowercase(Locale.US).replace('_', '-')
        val primary = tag.substringBefore('-')
        return when (language) {
            CreatorLanguage.ASSAMESE -> primary == "as" // NEVER accept "bn" / Bengali as Assamese!
            CreatorLanguage.HINDI -> primary == "hi"
            CreatorLanguage.ENGLISH -> primary == "en"
        }
    }

    fun isMaleVoiceCandidate(voiceName: String, features: Set<String> = emptySet()): Boolean {
        val lowerName = voiceName.lowercase(Locale.US)
        val lowerFeatures = features.map { it.lowercase(Locale.US) }
        if (lowerFeatures.any { it.contains("gender=male") || it.contains("male") && !it.contains("female") }) {
            return true
        }
        val maleTokens = listOf("male", "iod", "iom", "hie", "hid", "end", "ene", "man", "-m-")
        val femaleTokens = listOf("female", "hia", "hif", "ena", "enc", "enf", "iob", "iof", "woman", "-f-")
        if (femaleTokens.any { lowerName.contains(it) }) return false
        return maleTokens.any { lowerName.contains(it) }
    }

    fun estimateSpeechDurationMs(text: String, rate: Float = 1.0f): Long {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
        if (words == 0) return 0L
        val baseMs = (words * 420L).coerceAtLeast(1500L)
        return (baseMs / rate.coerceIn(0.5f, 2.0f)).toLong()
    }
}

/**
 * Built-in Android Text-to-Speech engine (100% free, zero API keys).
 * - Strictly refuses to pass Bengali (bn) voices off as Assamese (as).
 * - Exposes installed voice list & male voice preference heuristics honestly.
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
        val allVoices: List<Voice> = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())

        val voicesByLang = CreatorLanguage.entries.associateWith { lang ->
            allVoices
                .filter { v -> TtsLanguageGuard.isMatchingLanguageStrict(v.locale.toLanguageTag(), lang) }
                .map { v ->
                    val feat = v.features.orEmpty()
                    val isMale = TtsLanguageGuard.isMaleVoiceCandidate(v.name, feat)
                    val genderKnown = v.name.lowercase(Locale.US).let {
                        it.contains("male") || it.contains("female")
                    } || feat.any { it.lowercase(Locale.US).contains("gender=") }
                    val offline = !v.isNetworkConnectionRequired
                    val tag = if (genderKnown) {
                        if (isMale) "Male" else "Female"
                    } else {
                        if (isMale) "Possible Male" else "Voice"
                    }
                    VoiceOption(
                        name = v.name,
                        localeTag = v.locale.toLanguageTag(),
                        displayLabel = "${v.locale.toLanguageTag()} • $tag ${if (offline) "(Offline)" else "(Online)"}",
                        isMaleCandidate = isMale,
                        genderKnown = genderKnown,
                        isOffline = offline
                    )
                }
                .sortedByDescending { it.isMaleCandidate }
        }

        val availability = CreatorLanguage.entries.associateWith { lang ->
            val strictVoices = voicesByLang[lang].orEmpty()
            val result = engine.isLanguageAvailable(Locale.forLanguageTag(lang.bcp47))
            when {
                lang == CreatorLanguage.ASSAMESE && strictVoices.isEmpty() ->
                    "Unavailable — No true Assamese (as-IN) voice installed (Bengali is NOT substituted)"
                strictVoices.isNotEmpty() ->
                    "${strictVoices.size} voice(s) installed"
                result == TextToSpeech.LANG_AVAILABLE ||
                    result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                    result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE ->
                    "Voice Installed"
                result == TextToSpeech.LANG_MISSING_DATA ->
                    "Voice Pack Missing (Open TTS Settings)"
                else -> "Unavailable on device"
            }
        }

        val assameseReady = voicesByLang[CreatorLanguage.ASSAMESE].orEmpty().isNotEmpty()
        _status.value = _status.value.copy(
            isReady = true,
            languageAvailability = availability,
            availableVoices = voicesByLang,
            assameseTrulyInstalled = assameseReady,
            statusMessage = if (assameseReady) {
                "Android TTS ready (Assamese voice detected)"
            } else {
                "Android TTS ready — note: no true Assamese (as-IN) voice installed yet"
            }
        )
    }

    fun selectVoice(voiceName: String?) {
        _status.value = _status.value.copy(selectedVoiceName = voiceName)
    }

    fun openTtsSettings(activityContext: Context): Boolean {
        return runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            activityContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun speak(
        text: String,
        language: CreatorLanguage,
        rate: Float = 1.0f,
        pitch: Float = 1.0f,
        preferMale: Boolean = true,
        selectedVoiceName: String? = _status.value.selectedVoiceName
    ) {
        val engine = tts ?: return
        if (text.isBlank()) {
            _status.value = _status.value.copy(statusMessage = "Enter a script before speaking.")
            return
        }
        val configured = applyLanguageAndVoice(engine, language, rate, pitch, preferMale, selectedVoiceName)
        if (configured.blockedAssamese) {
            _status.value = _status.value.copy(
                statusMessage = "No true Assamese (as-IN) voice installed on this phone. We never substitute Bengali for Assamese — record your own Assamese voiceover or install an as-IN pack in TTS Settings."
            )
            return
        }
        _status.value = _status.value.copy(
            statusMessage = configured.note,
            estimatedDurationMs = TtsLanguageGuard.estimateSpeechDurationMs(text, rate)
        )
        engine.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, "speak_${System.currentTimeMillis()}")
    }

    fun synthesizeToWav(
        text: String,
        language: CreatorLanguage,
        rate: Float = 1.0f,
        pitch: Float = 1.0f,
        preferMale: Boolean = true,
        selectedVoiceName: String? = _status.value.selectedVoiceName
    ): String? {
        val engine = tts ?: return null
        if (text.isBlank()) {
            _status.value = _status.value.copy(statusMessage = "Enter a script before saving audio.")
            return null
        }
        val configured = applyLanguageAndVoice(engine, language, rate, pitch, preferMale, selectedVoiceName)
        if (configured.blockedAssamese) {
            _status.value = _status.value.copy(
                isSynthesizing = false,
                statusMessage = "Cannot export Assamese TTS: no true as-IN voice installed (Bengali is never labeled as Assamese). Record your own voiceover instead."
            )
            return null
        }
        val voiceDir = File(context.filesDir, "voice").apply { mkdirs() }
        val file = File(voiceDir, "tts_${language.code}_${System.currentTimeMillis()}.wav")
        _status.value = _status.value.copy(
            isSynthesizing = true,
            statusMessage = "Saving WAV audio file... ${configured.note}",
            lastAudioFilePath = file.absolutePath,
            estimatedDurationMs = TtsLanguageGuard.estimateSpeechDurationMs(text, rate)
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

    private data class VoiceConfigResult(val blockedAssamese: Boolean, val note: String)

    private fun applyLanguageAndVoice(
        engine: TextToSpeech,
        language: CreatorLanguage,
        rate: Float,
        pitch: Float,
        preferMale: Boolean,
        selectedVoiceName: String?
    ): VoiceConfigResult {
        val allVoices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val matchingVoices = allVoices.filter {
            TtsLanguageGuard.isMatchingLanguageStrict(it.locale.toLanguageTag(), language)
        }

        if (language == CreatorLanguage.ASSAMESE && matchingVoices.isEmpty()) {
            return VoiceConfigResult(blockedAssamese = true, note = "No true Assamese voice installed.")
        }

        val chosen = matchingVoices.firstOrNull { it.name == selectedVoiceName }
            ?: if (preferMale) {
                matchingVoices.firstOrNull { TtsLanguageGuard.isMaleVoiceCandidate(it.name, it.features.orEmpty()) }
                    ?: matchingVoices.firstOrNull()
            } else {
                matchingVoices.firstOrNull()
            }

        var note = "Speaking (${language.displayName})."
        if (chosen != null) {
            engine.voice = chosen
            note = "Using ${chosen.locale.toLanguageTag()} voice${if (preferMale) " (lower pitch if gender unreported)" else ""}."
        } else {
            val localeRes = engine.setLanguage(Locale.forLanguageTag(language.bcp47))
            if (localeRes == TextToSpeech.LANG_MISSING_DATA || localeRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                note = "${language.displayName} pack not installed; device fallback used."
            }
        }
        engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        return VoiceConfigResult(blockedAssamese = false, note = note)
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
