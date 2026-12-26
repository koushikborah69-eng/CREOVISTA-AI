package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.SecureTokenStore
import com.example.data.repository.CreatorRepository
import com.example.media.PhotoCreatorEngine
import com.example.media.TtsVoiceEngine
import com.example.media.VideoEngine
import com.example.media.VoiceRecorderEngine
import com.example.platform.YouTubeOAuthClient

class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    val repository: CreatorRepository by lazy { CreatorRepository(database) }
    val tokenStore: SecureTokenStore by lazy { SecureTokenStore(context) }
    val videoEngine: VideoEngine by lazy { VideoEngine(context) }
    val photoEngine: PhotoCreatorEngine by lazy { PhotoCreatorEngine(context) }
    val ttsEngine: TtsVoiceEngine by lazy { TtsVoiceEngine(context) }
    val voiceRecorder: VoiceRecorderEngine by lazy { VoiceRecorderEngine(context) }
    val youtubeClient: YouTubeOAuthClient by lazy { YouTubeOAuthClient(context, tokenStore) }
}

class CreatorApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.ttsEngine.release()
        super.onTerminate()
    }
}
