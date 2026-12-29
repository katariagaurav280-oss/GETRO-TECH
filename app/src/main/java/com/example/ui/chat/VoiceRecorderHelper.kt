package com.example.ui.chat

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.File

private const val TAG = "VoiceNoteHelper"

data class RecordedVoiceNote(
    val durationSec: Long,
    val base64Data: String?,
    val fileName: String
)

class VoiceNoteHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Boolean {
        stopRecording(discard = true)
        return try {
            val outFile = File(context.cacheDir, "getro_voice_${System.currentTimeMillis()}.m4a")
            activeFile = outFile
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16000)
            r.setAudioEncodingBitRate(24000)
            r.setMaxDuration(30_000)
            r.setOutputFile(outFile.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            startTimeMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            stopRecording(discard = true)
            false
        }
    }

    fun stopRecording(discard: Boolean = false): RecordedVoiceNote? {
        val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Recorder stop error", e)
        } finally {
            try {
                recorder?.release()
            } catch (_: Exception) {
            }
            recorder = null
        }

        val file = activeFile ?: return null
        if (discard || !file.exists()) {
            file.delete()
            activeFile = null
            return null
        }

        val bytes = try {
            file.readBytes()
        } catch (_: Exception) {
            ByteArray(0)
        }
        // Keep Base64 safely under Firestore rule limit (~290KB chars -> ~210KB raw audio)
        val b64 = if (bytes.isNotEmpty() && bytes.size <= 190_000) {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } else null
        val name = file.name
        activeFile = null
        return RecordedVoiceNote(
            durationSec = elapsedSec,
            base64Data = b64,
            fileName = name
        )
    }

    fun playBase64Audio(base64Data: String, onFinished: () -> Unit): Boolean {
        stopPlayback()
        return try {
            val bytes = Base64.decode(base64Data, Base64.NO_WRAP)
            val temp = File(context.cacheDir, "play_${System.currentTimeMillis()}.m4a")
            temp.writeBytes(bytes)
            player = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    temp.delete()
                    onFinished()
                }
                setOnErrorListener { _, _, _ ->
                    temp.delete()
                    onFinished()
                    true
                }
                prepare()
                start()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play voice note", e)
            onFinished()
            false
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun release() {
        stopRecording(discard = true)
        stopPlayback()
    }
}
