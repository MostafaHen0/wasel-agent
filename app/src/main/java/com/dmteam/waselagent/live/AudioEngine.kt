package com.dmteam.waselagent.live

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AudioEngine {
    private var recorder: AudioRecord? = null
    private var track: AudioTrack? = null
    private var recordJob: Job? = null

    @SuppressLint("MissingPermission")
    fun startRecording(scope: CoroutineScope, onPcmBase64: (String) -> Unit) {
        stopRecording()
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        recorder = rec
        rec.startRecording()

        recordJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(1600)
            while (isActive && rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = rec.read(buffer, 0, buffer.size)
                if (read > 0) {
                    onPcmBase64(Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP))
                }
            }
        }
    }

    fun playPcm24k(base64Chunk: String) {
        val bytes = Base64.decode(base64Chunk, Base64.DEFAULT)
        if (track == null) {
            val sampleRate = 24000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4800)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build().apply { play() }
        }
        track?.write(bytes, 0, bytes.size)
    }

    fun stopRecording() {
        recordJob?.cancel()
        recordJob = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
    }

    fun release() {
        stopRecording()
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
    }
}
