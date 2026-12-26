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
 * Official Android Share Intent integration for Facebook Personal Professional Mode.
 * Does NOT scrape Facebook, use unsupported endpoints, or automate UI via Accessibility.
 * User always completes the final Share action inside Facebook.
 */
object FacebookShareHelper {

    private const val FACEBOOK_PKG = "com.facebook.katana"
    private const val FACEBOOK_LITE_PKG = "com.facebook.lite"

    fun isFacebookInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return isPackageInstalled(pm, FACEBOOK_PKG) || isPackageInstalled(pm, FACEBOOK_LITE_PKG)
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean = runCatching {
        pm.getPackageInfo(pkg, 0)
        true
    }.getOrDefault(false)

    fun copyCaptionToClipboard(context: Context, captionAndHashtags: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("AI Social Creator Caption", captionAndHashtags))
    }

    fun launchShareIntent(
        context: Context,
        captionAndHashtags: String,
        mediaUriOrPath: String?,
        mimeType: String,
        preferFacebookApp: Boolean = true
    ): Result<String> = runCatching {
        // Always copy caption so user can paste seamlessly if Facebook strips EXTRA_TEXT for media shares.
        if (captionAndHashtags.isNotBlank()) {
            copyCaptionToClipboard(context, captionAndHashtags)
        }

        val shareUri: Uri? = resolveShareableUri(context, mediaUriOrPath)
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

        val targetPackage = when {
            !preferFacebookApp -> null
            isPackageInstalled(context.packageManager, FACEBOOK_PKG) -> FACEBOOK_PKG
            isPackageInstalled(context.packageManager, FACEBOOK_LITE_PKG) -> FACEBOOK_LITE_PKG
            else -> null
        }

        val targeted = if (targetPackage != null) {
            Intent(intent).setPackage(targetPackage)
        } else null

        val canHandleTarget = targeted != null &&
            targeted.resolveActivity(context.packageManager) != null

        val launchIntent = if (canHandleTarget) {
            targeted
        } else {
            Intent.createChooser(intent, "Share approved post")
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)

        val missingSuffix = if (hasMissingMedia) " (Media file missing; sharing text only.)" else ""
        if (canHandleTarget) {
            "Opened Facebook official share sheet (caption copied). Complete the final Share tap in Facebook.$missingSuffix"
        } else {
            "Opened Android share chooser (caption copied). Select Facebook or another app to finish sharing.$missingSuffix"
        }
    }

    private fun resolveShareableUri(context: Context, mediaUriOrPath: String?): Uri? {
        if (mediaUriOrPath.isNullOrBlank()) return null
        return if (mediaUriOrPath.startsWith("content://")) {
            Uri.parse(mediaUriOrPath)
        } else {
            val cleanPath = mediaUriOrPath.removePrefix("file://")
            val file = File(cleanPath)
            if (file.exists()) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            } else null
        }
    }
}
