package com.pealsegram.app.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Small wrapper around MediaRecorder for chat voice notes. Files are written
 * to the app cache and can be moved to the media cache after sending.
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var output: File? = null
    private var startedAt: Long = 0L

    fun start(): Result<File> = runCatching {
        check(recorder == null) { "Запись уже идёт" }
        val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44_100)
            setAudioEncodingBitRate(96_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mediaRecorder
        output = file
        startedAt = System.currentTimeMillis()
        file
    }

    fun stop(): Result<Pair<File, Int>> = runCatching {
        val mediaRecorder = recorder ?: error("Запись не начата")
        val file = output ?: error("Файл записи не создан")
        val seconds = ((System.currentTimeMillis() - startedAt) / 1000L)
            .toInt().coerceAtLeast(1)
        mediaRecorder.stop()
        mediaRecorder.release()
        recorder = null
        output = null
        file to seconds
    }

    fun cancel() {
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        output?.delete()
        output = null
    }
}
