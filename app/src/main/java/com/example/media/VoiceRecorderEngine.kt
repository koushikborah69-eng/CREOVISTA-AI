package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Local voiceover recorder using Android MediaRecorder (M4A/AAC).
 * Requires runtime RECORD_AUDIO permission before calling startRecording().
 */
class VoiceRecorderEngine(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(): Result<String> = runCatching {
        stopRecording()
        val voiceDir = File(context.filesDir, "voice").apply { mkdirs() }
        val file = File(voiceDir, "voiceover_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(96_000)
        mr.setAudioSamplingRate(44_100)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        currentFile = file
        file.absolutePath
    }

    fun stopRecording(): String? {
        val mr = recorder ?: return null
        val path = currentFile?.absolutePath
        runCatching {
            mr.stop()
        }
        runCatching {
            mr.release()
        }
        recorder = null
        return path
    }
}
