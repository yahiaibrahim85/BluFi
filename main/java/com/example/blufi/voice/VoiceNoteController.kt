package com.example.blufi.voice

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.UUID

data class RecordedVoiceNote(
    val uriString: String,
    val fileName: String,
    val fileSize: Long,
    val durationMs: Long
)

class VoiceNoteController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var recordingFile: File? = null
    private var startedAt: Long = 0L

    fun startRecording(): Boolean {
        if (recorder != null) return false
        val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return runCatching {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioSamplingRate(44_100)
            mediaRecorder.setAudioEncodingBitRate(128_000)
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            recordingFile = file
            startedAt = System.currentTimeMillis()
            true
        }.getOrElse {
            mediaRecorder.release()
            false
        }
    }

    fun stopRecording(): RecordedVoiceNote? {
        val file = recordingFile ?: return null
        val recorderRef = recorder ?: return null
        return runCatching {
            recorderRef.stop()
            recorderRef.release()
            recorder = null
            recordingFile = null
            val duration = System.currentTimeMillis() - startedAt
            RecordedVoiceNote(
                uriString = Uri.fromFile(file).toString(),
                fileName = file.name,
                fileSize = file.length(),
                durationMs = duration
            )
        }.getOrNull()
    }

    fun play(uriString: String, onCompletion: (() -> Unit)? = null) {
        stopPlayback()
        val mediaPlayer = MediaPlayer().apply {
            setDataSource(context, Uri.parse(uriString))
            setOnCompletionListener {
                onCompletion?.invoke()
                stopPlayback()
            }
            prepare()
            start()
        }
        player = mediaPlayer
    }

    fun stopPlayback() {
        runCatching {
            player?.stop()
        }
        runCatching {
            player?.release()
        }
        player = null
    }

    fun cleanup() {
        runCatching {
            recorder?.release()
        }
        recorder = null
        recordingFile = null
        stopPlayback()
    }
}
