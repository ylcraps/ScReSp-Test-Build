// Author: ylcraps
package com.ylcraps.scresp

import android.content.Context
import android.media.*
import android.media.projection.MediaProjection
import android.os.Build

class AudioCaptureEngine(private val context: Context) {
    fun createSystemRecorder(projection: MediaProjection): AudioRecord {
        check(Build.VERSION.SDK_INT >= 29) { "Playback capture requires Android 10+" }
        val cfg=AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build()
        val fmt=AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()
        val min=AudioRecord.getMinBufferSize(48000,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(16384)
        return AudioRecord.Builder().setAudioFormat(fmt).setBufferSizeInBytes(min).setAudioPlaybackCaptureConfig(cfg).build()
    }
    fun createMicRecorder(): AudioRecord {
        val fmt=AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(48000)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        val min=AudioRecord.getMinBufferSize(48000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(8192)
        return AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(fmt).setBufferSizeInBytes(min).build()
    }
}
