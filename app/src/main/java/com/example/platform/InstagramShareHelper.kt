package com.example.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Official Android Share Intent integration for Instagram Reels / Feed posts.
 * Always copies caption/hashtags to clipboard so user can paste seamlessly inside Instagram.
 * User explicitly confirms final publishing inside the Instagram app.
 */
object InstagramShareHelper {

    private const val INSTAGRAM_PKG = "com.instagram.android"

    fun isInstagramInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(INSTAGRAM_PKG, 0)
        true
    }.getOrDefault(false)

    fun copyCaptionToClipboard(context: Context, captionAndHashtags: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("AI Social Creator Instagram Caption", captionAndHashtags))
    }

    fun launchShareIntent(
        context: Context,
        captionAndHashtags: String,
        mediaUriOrPath: String?,
        mimeType: String
    ): Result<String> = runCatching {
        if (captionAndHashtags.isNotBlank()) {
            copyCaptionToClipboard(context, captionAndHashtags)
        }
        val shareUri = resolveShareableUri(context, mediaUriOrPath)
        val hasMissingMedia = !mediaUriOrPath.isNullOrBlank() && shareUri == null
        val intent = Intent(Intent.ACTION_SEND).apply {
            if (shareUri != null) {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            if (captionAndHashtags.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, captionAndHashtags)
            }
        }
        val targeted = if (isInstagramInstalled(context)) {
            Intent(intent).setPackage(INSTAGRAM_PKG)
        } else null

        val canHandle = targeted != null && targeted.resolveActivity(context.packageManager) != null
        val launchIntent = if (canHandle) {
            targeted
        } else {
            Intent.createChooser(intent, "Share to Instagram")
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)

        val missingSuffix = if (hasMissingMedia) " (Media file missing; sharing caption text only.)" else ""
        if (canHandle) {
            "Opened Instagram share sheet (caption copied). Complete final Share tap in Instagram.$missingSuffix"
        } else {
            "Opened Android share chooser (caption copied). Choose Instagram to publish.$missingSuffix"
        }
    }

    private fun resolveShareableUri(context: Context, mediaUriOrPath: String?): Uri? {
        if (mediaUriOrPath.isNullOrBlank()) return null
        return if (mediaUriOrPath.startsWith("content://")) {
            Uri.parse(mediaUriOrPath)
        } else {
            val file = File(mediaUriOrPath.removePrefix("file://"))
            if (file.exists()) {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } else null
        }
    }
}
