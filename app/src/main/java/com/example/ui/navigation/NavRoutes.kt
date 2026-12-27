package com.example.ui.navigation

object NavRoutes {
    const val DASHBOARD = "dashboard"
    const val CREATE_HUB = "create_hub"
    const val ONE_CLICK_VIDEO = "one_click_video"
    const val VIDEO_EDITOR = "video_editor"
    const val PHOTO_CREATOR = "photo_creator"
    const val THUMBNAIL_CREATOR = "thumbnail_creator"
    const val CONTENT_GENERATOR = "content_generator"
    const val CAPTION_GENERATOR = "content_generator/CAPTION"
    const val HASHTAG_GENERATOR = "content_generator/HASHTAGS"
    const val SCRIPT_WRITER = "content_generator/SCRIPT"
    const val VOICE_STUDIO = "voice_studio"
    const val AUTO_PILOT = "auto_pilot"
    const val APPROVAL_CENTER = "approval_center"
    const val FACEBOOK_STUDIO = "facebook_studio"
    const val INSTAGRAM_STUDIO = "instagram_studio"
    const val YOUTUBE_STUDIO = "youtube_studio"
    const val AI_CHAT = "ai_chat"
    const val ACCOUNT_MANAGER = "account_manager"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"

    fun contentGeneratorRoute(initialKind: String = "CAPTION"): String =
        "content_generator/$initialKind"
}
