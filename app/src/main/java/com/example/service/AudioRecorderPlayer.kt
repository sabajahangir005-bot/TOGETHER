package com.example.service

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

private const val TAG = "AudioRecorderPlayer"

class AudioRecorderPlayer(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var player: MediaPlayer? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            stopRecordingAndGetBytes() // cleanup any stale session
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(32000)
            mr.setAudioSamplingRate(16000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            startTimeMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording", e)
            recorder = null
            false
        }
    }

    fun sampleAmplitudeNormalized(): Float {
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0.08f, 1.0f)
        } catch (_: Exception) {
            0.1f
        }
    }

    fun stopRecordingAndGetBytes(): Pair<ByteArray, Long>? {
        val mr = recorder ?: return null
        val file = outputFile
        recorder = null
        return try {
            mr.stop()
            mr.release()
            val durationMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(500L)
            val bytes = file?.takeIf { it.exists() }?.readBytes()
            file?.delete()
            if (bytes != null && bytes.isNotEmpty()) bytes to durationMs else null
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping recorder", e)
            runCatching { mr.release() }
            file?.delete()
            null
        }
    }

    fun cancelRecording() {
        val mr = recorder ?: return
        recorder = null
        runCatching { mr.stop() }
        runCatching { mr.release() }
        outputFile?.delete()
        outputFile = null
    }

    fun playBytes(audioBytes: ByteArray, speed: Float = 1.0f, onComplete: () -> Unit) {
        stopPlayback()
        try {
            val temp = File(context.cacheDir, "play_${System.currentTimeMillis()}.m4a")
            temp.writeBytes(audioBytes)
            val mp = MediaPlayer()
            mp.setDataSource(temp.absolutePath)
            mp.prepare()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mp.playbackParams = mp.playbackParams.setSpeed(speed)
            }
            mp.setOnCompletionListener {
                temp.delete()
                stopPlayback()
                onComplete()
            }
            mp.start()
            player = mp
        } catch (e: Exception) {
            Log.e(TAG, "Playback error", e)
            onComplete()
        }
    }

    fun stopPlayback() {
        player?.let {
            runCatching { if (it.isPlaying) it.stop() }
            runCatching { it.release() }
        }
        player = null
    }
}
