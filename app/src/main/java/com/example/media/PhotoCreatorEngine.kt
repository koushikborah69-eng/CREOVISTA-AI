package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.VideoTemplateStyle
import java.io.File
import java.io.FileOutputStream

data class PhotoExportResult(
    val cacheFilePath: String,
    val mediaStoreUri: String?,
    val width: Int,
    val height: Int
)

/**
 * Local Bitmap/Canvas renderer for Photo Creator & Thumbnail Creator.
 * Works completely offline with zero external API calls.
 */
class PhotoCreatorEngine(private val context: Context) {

    fun renderStyledBitmap(
        sourceUri: String?,
        fallbackDrawableRes: Int?,
        aspectRatio: AspectRatioPreset,
        style: VideoTemplateStyle,
        headline: String,
        caption: String,
        includeWatermark: Boolean
    ): Bitmap {
        val outW = aspectRatio.width
        val outH = aspectRatio.height
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        // 1. Background image (user gallery or built-in template) or dark gradient
        val sourceBitmap = when {
            !sourceUri.isNullOrBlank() -> decodeSampledFromUri(Uri.parse(sourceUri), outW, outH)
            fallbackDrawableRes != null -> decodeSampledFromResource(fallbackDrawableRes, outW, outH)
            else -> null
        }

        if (sourceBitmap != null) {
            drawCenterCrop(canvas, sourceBitmap, outW, outH)
            sourceBitmap.recycle()
        } else {
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, outW.toFloat(), outH.toFloat(),
                    intArrayOf(Color.parseColor("#0A0612"), Color.parseColor("#2B1152"), Color.parseColor("#0B2A3E")),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)
        }

        // 2. Style mood overlay gradient
        val overlayColors = when (style) {
            VideoTemplateStyle.NEON_PULSE -> intArrayOf(
                Color.argb(40, 157, 78, 221),
                Color.argb(120, 10, 6, 18),
                Color.argb(210, 10, 6, 18)
            )
            VideoTemplateStyle.CLEAN_MINIMAL -> intArrayOf(
                Color.argb(20, 0, 0, 0),
                Color.argb(85, 8, 8, 16),
                Color.argb(185, 8, 8, 16)
            )
            VideoTemplateStyle.WARM_STORY -> intArrayOf(
                Color.argb(50, 255, 46, 147),
                Color.argb(110, 25, 10, 34),
                Color.argb(200, 16, 8, 24)
            )
            VideoTemplateStyle.DARK_CINEMA -> intArrayOf(
                Color.argb(90, 6, 4, 12),
                Color.argb(145, 6, 4, 12),
                Color.argb(225, 4, 2, 8)
            )
        }
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, outH.toFloat(),
                overlayColors,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), scrimPaint)

        // 3. Subtle neon accent border frame
        val borderColor = when (style) {
            VideoTemplateStyle.NEON_PULSE -> Color.parseColor("#00F0FF")
            VideoTemplateStyle.CLEAN_MINIMAL -> Color.parseColor("#B565FF")
            VideoTemplateStyle.WARM_STORY -> Color.parseColor("#FF2E93")
            VideoTemplateStyle.DARK_CINEMA -> Color.parseColor("#9D4EDD")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            this.style = Paint.Style.STROKE
            strokeWidth = (outW * 0.008f).coerceAtLeast(5f)
            alpha = 180
        }
        val inset = (outW * 0.035f)
        canvas.drawRoundRect(
            RectF(inset, inset, outW - inset, outH - inset),
            36f, 36f, borderPaint
        )

        // 4. Headline & Caption text
        val padding = (outW * 0.08f).toInt()
        val textWidth = (outW - padding * 2).coerceAtLeast(200)

        val cleanHeadline = headline.trim()
        val cleanCaption = caption.trim()

        var bottomAnchor = outH - padding - if (includeWatermark) 72 else 24

        if (cleanCaption.isNotBlank()) {
            val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2D6F7")
                textSize = (outW * 0.036f).coerceIn(28f, 44f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val layout = StaticLayout.Builder.obtain(
                cleanCaption, 0, cleanCaption.length, captionPaint, textWidth
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(4).build()
            bottomAnchor -= layout.height + 24
            canvas.save()
            canvas.translate(padding.toFloat(), bottomAnchor.toFloat())
            layout.draw(canvas)
            canvas.restore()
            bottomAnchor -= 20
        }

        if (cleanHeadline.isNotBlank()) {
            val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (outW * 0.068f).coerceIn(48f, 84f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setShadowLayer(12f, 0f, 4f, Color.argb(180, 0, 0, 0))
            }
            val layout = StaticLayout.Builder.obtain(
                cleanHeadline, 0, cleanHeadline.length, headlinePaint, textWidth
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(3).build()
            val y = (bottomAnchor - layout.height).coerceAtLeast(padding)
            canvas.save()
            canvas.translate(padding.toFloat(), y.toFloat())
            layout.draw(canvas)
            canvas.restore()

            // Neon accent pill above headline
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor }
            canvas.drawRoundRect(
                RectF(padding.toFloat(), (y - 30).coerceAtLeast(padding).toFloat(), padding + 140f, (y - 16).coerceAtLeast(padding + 14).toFloat()),
                8f, 8f, pillPaint
            )
        }

        // 5. Optional watermark
        if (includeWatermark) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 244, 238, 255)
                textSize = (outW * 0.024f).coerceIn(20f, 28f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(
                "AI SOCIAL CREATOR",
                padding.toFloat(),
                (outH - padding).toFloat(),
                wmPaint
            )
        }

        return result
    }

    fun saveBitmap(bitmap: Bitmap, filePrefix: String = "creator_photo"): PhotoExportResult {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "${filePrefix}_${System.currentTimeMillis()}.png"
        val cacheFile = File(exportDir, fileName)
        FileOutputStream(cacheFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
        }
        val mediaUri = saveToPictures(cacheFile, fileName)
        return PhotoExportResult(
            cacheFilePath = cacheFile.absolutePath,
            mediaStoreUri = mediaUri?.toString(),
            width = bitmap.width,
            height = bitmap.height
        )
    }

    private fun saveToPictures(file: File, displayName: String): Uri? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AI Social Creator")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "AI Social Creator"
            ).apply { mkdirs() }
            val dest = File(dir, displayName)
            file.copyTo(dest, overwrite = true)
            Uri.fromFile(dest)
        }
    }.getOrNull()

    private fun drawCenterCrop(canvas: Canvas, src: Bitmap, targetW: Int, targetH: Int) {
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val dstRatio = targetW.toFloat() / targetH.toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (src.height * dstRatio).toInt()
            val left = (src.width - cropW) / 2
            Rect(left, 0, left + cropW, src.height)
        } else {
            val cropH = (src.width / dstRatio).toInt()
            val top = (src.height - cropH) / 2
            Rect(0, top, src.width, top + cropH)
        }
        canvas.drawBitmap(src, srcRect, Rect(0, 0, targetW, targetH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun decodeSampledFromUri(uri: Uri, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
        }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }.getOrNull()

    private fun decodeSampledFromResource(resId: Int, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
        }
        BitmapFactory.decodeResource(context.resources, resId, opts)
    }.getOrNull()

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
