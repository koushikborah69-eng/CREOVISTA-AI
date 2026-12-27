package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.SecureTokenStore
import com.example.data.repository.CreatorRepository
import com.example.domain.engine.OptionalAiClient
import com.example.media.PhotoCreatorEngine
import com.example.media.TtsVoiceEngine
import com.example.media.VideoEngine
import com.example.media.VoiceRecorderEngine
import com.example.platform.FacebookGraphClient
import com.example.platform.InstagramGraphClient
import com.example.platform.YouTubeOAuthClient

class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    val repository: CreatorRepository by lazy { CreatorRepository(database) }
    val tokenStore: SecureTokenStore by lazy { SecureTokenStore(context) }
    val videoEngine: VideoEngine by lazy { VideoEngine(context) }
    val photoEngine: PhotoCreatorEngine by lazy { PhotoCreatorEngine(context) }
    private var _ttsEngine: TtsVoiceEngine? = null
    val ttsEngine: TtsVoiceEngine
        get() = _ttsEngine ?: TtsVoiceEngine(appContext).also { _ttsEngine = it }
    private val appContext: Context = context.applicationContext
    val voiceRecorder: VoiceRecorderEngine by lazy { VoiceRecorderEngine(context) }
    val youtubeClient: YouTubeOAuthClient by lazy { YouTubeOAuthClient(context, tokenStore) }
    val facebookGraphClient: FacebookGraphClient by lazy { FacebookGraphClient(tokenStore) }
    val instagramGraphClient: InstagramGraphClient by lazy { InstagramGraphClient(tokenStore) }
    val optionalAiClient: OptionalAiClient by lazy { OptionalAiClient(tokenStore) }

    fun releaseIfInitialized() {
        _ttsEngine?.release()
        _ttsEngine = null
    }
}

class CreatorApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.releaseIfInitialized()
        super.onTerminate()
    }
}
