package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.ExportState
import com.example.domain.model.VideoClipItem
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Media3 Transformer engine for real local MP4 export, clip merging, trimming,
 * speed changes, muting, overlays, thumbnail extraction, and MediaStore saving.
 */
@OptIn(UnstableApi::class)
class VideoEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(Dispatchers.IO)
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    fun resetState() {
        _exportState.value = ExportState.Idle
    }

    fun exportVideo(
        clips: List<VideoClipItem>,
        aspectRatio: AspectRatioPreset,
        overlayText: String,
        backgroundMusicUri: String? = null,
        voiceoverPath: String? = null,
        fileNamePrefix: String = "ai_social_creator"
    ) {
        if (clips.isEmpty()) {
            _exportState.value = ExportState.Error(
                message = "Select at least one photo or video clip before exporting."
            )
            return
        }

        cancelExport(silent = true)
        _exportState.value = ExportState.Preparing("Building Media3 timeline...")

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = "${fileNamePrefix}_${System.currentTimeMillis()}.mp4"
        val tempOutputFile = File(exportDir, safeName)

        mainHandler.post {
            try {
                val editedItems = clips.map { clip ->
                    val uri = Uri.parse(clip.uriString)
                    val mediaItemBuilder = MediaItem.Builder().setUri(uri)
                    if (clip.isVideo) {
                        mediaItemBuilder.setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                                .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 500L))
                                .build()
                        )
                    } else {
                        mediaItemBuilder.setImageDurationMs(clip.durationMs.coerceIn(1000L, 15_000L))
                    }

                    val videoEffects = mutableListOf<Effect>(
                        Presentation.createForWidthAndHeight(
                            aspectRatio.width,
                            aspectRatio.height,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    )

                    if (clip.speed != 1.0f && clip.isVideo) {
                        videoEffects.add(SpeedChangeEffect(clip.speed.coerceIn(0.5f, 2.0f)))
                    }

                    if (overlayText.isNotBlank()) {
                        val styled = SpannableString(overlayText.trim().take(80)).apply {
                            setSpan(ForegroundColorSpan(Color.WHITE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            setSpan(RelativeSizeSpan(1.1f), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        val overlay = TextOverlay.createStaticTextOverlay(
                            styled,
                            androidx.media3.effect.OverlaySettings.Builder()
                                .setBackgroundFrameAnchor(0f, -0.72f)
                                .setOverlayFrameAnchor(0f, 0f)
                                .build()
                        )
                        val overlays: ImmutableList<TextureOverlay> = ImmutableList.of(overlay)
                        videoEffects.add(OverlayEffect(overlays))
                    }

                    EditedMediaItem.Builder(mediaItemBuilder.build())
                        .setRemoveAudio(clip.isMuted || clip.volume <= 0.01f)
                        .setFrameRate(30)
                        .setEffects(Effects(emptyList(), videoEffects))
                        .build()
                }

                val sequences = mutableListOf(EditedMediaItemSequence(editedItems))

                // Optional background audio / voiceover track mixed alongside video sequence
                val validVoiceFile = voiceoverPath
                    ?.let { File(it) }
                    ?.takeIf { it.exists() && it.length() > 0L }
                val audioUri = validVoiceFile?.let { Uri.fromFile(it) }
                    ?: backgroundMusicUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                if (audioUri != null) {
                    val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(audioUri))
                        .setRemoveVideo(true)
                        .build()
                    sequences.add(EditedMediaItemSequence(listOf(audioItem)))
                }

                val composition = Composition.Builder(sequences).build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            stopProgressPolling()
                            activeTransformer = null
                            ioScope.launch {
                                val savedUri = copyMp4ToMovies(tempOutputFile, safeName)
                                val thumbPath = extractThumbnail(tempOutputFile.absolutePath)
                                _exportState.value = ExportState.Success(
                                    outputPath = tempOutputFile.absolutePath,
                                    mediaStoreUri = savedUri?.toString(),
                                    thumbnailPath = thumbPath,
                                    message = if (savedUri != null) {
                                        "Saved MP4 to Movies/AI Social Creator/$safeName"
                                    } else {
                                        "Exported MP4 locally to app cache (MediaStore save unavailable on this device)."
                                    }
                                )
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            stopProgressPolling()
                            activeTransformer = null
                            val friendly = mapExportErrorMessage(exportException)
                            _exportState.value = ExportState.Error(
                                message = friendly,
                                technicalDetail = "${exportException.errorCodeName}: ${exportException.message}"
                            )
                        }
                    })
                    .build()

                activeTransformer = transformer
                transformer.start(composition, tempOutputFile.absolutePath)
                _exportState.value = ExportState.Exporting(progressPercent = 2, stage = "Encoding MP4...")
                startProgressPolling(transformer)
            } catch (t: Throwable) {
                stopProgressPolling()
                _exportState.value = ExportState.Error(
                    message = "Export could not start on this device. Try shorter clips or 1:1 / 9:16 H.264 media.",
                    technicalDetail = t.message
                )
            }
        }
    }

    fun cancelExport(silent: Boolean = false) {
        stopProgressPolling()
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
        }
        if (!silent) {
            _exportState.value = ExportState.Cancelled
        }
    }

    fun readMediaDurationMs(uriString: String, defaultMs: Long = 3500L): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriString))
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(500L)
                ?: defaultMs
        } catch (_: Throwable) {
            defaultMs
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractThumbnail(videoPath: String): String? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val thumbFile = File(outDir, "thumb_${System.currentTimeMillis()}.png")
            FileOutputStream(thumbFile).use { stream ->
                frame.compress(Bitmap.CompressFormat.PNG, 90, stream)
            }
            frame.recycle()
            thumbFile.absolutePath
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun startProgressPolling(transformer: Transformer) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = runCatching { transformer.getProgress(holder) }
                    .getOrDefault(Transformer.PROGRESS_STATE_UNAVAILABLE)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _exportState.value = ExportState.Exporting(
                        progressPercent = holder.progress.coerceIn(0, 99),
                        stage = "Encoding MP4 (${holder.progress}%)"
                    )
                }
                mainHandler.postDelayed(this, 250L)
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun copyMp4ToMovies(sourceFile: File, displayName: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AI Social Creator")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                @Suppress("DEPRECATION")
                val moviesDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "AI Social Creator"
                ).apply { mkdirs() }
                val dest = File(moviesDir, displayName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(dest).use { out -> input.copyTo(out) }
                }
                Uri.fromFile(dest)
            }
        }.getOrNull()
    }

    companion object {
        fun mapExportErrorMessage(error: ExportException): String = when (error.errorCode) {
            ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
            ExportException.ERROR_CODE_DECODER_INIT_FAILED ->
                "This device's codec could not initialize for the selected resolution or format. Try 1:1 or shorter clips."
            ExportException.ERROR_CODE_MUXING_FAILED ->
                "Failed to write the MP4 container. Check free storage space and try again."
            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "One of the selected media files is no longer accessible."
            ExportException.ERROR_CODE_AUDIO_PROCESSING_FAILED ->
                "Audio track could not be processed. Try muting or picking a standard MP3/M4A/WAV file."
            else ->
                "Video export failed (${error.errorCodeName}). Some formats may have hardware limits on Android."
        }
    }
}
