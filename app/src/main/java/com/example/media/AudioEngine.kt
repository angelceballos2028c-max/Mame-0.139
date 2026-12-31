package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.example.core.MameCore
import com.example.data.EmulatorSettingsState
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Real low-latency AudioTrack PCM output engine reading exclusively from
 * [MameCore.pullAudioSamples]. Never emits synthetic/fake audio when no core runs.
 */
class AudioEngine(private val mameCore: MameCore) {
    private var audioTrack: AudioTrack? = null
    private var workerThread: Thread? = null
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)

    @Volatile
    private var volumeGain: Float = 0.9f
    private var currentSampleRate: Int = 48000
    private var currentStereo: Boolean = true

    fun start(settings: EmulatorSettingsState) {
        if (!settings.audioEnabled || !mameCore.isCoreExecutable) {
            stop()
            return
        }
        volumeGain = settings.volume.coerceIn(0f, 1f)
        if (running.get() && currentSampleRate == settings.sampleRate && currentStereo == settings.stereoAudio) {
            resume()
            return
        }
        stop()

        currentSampleRate = settings.sampleRate.coerceIn(22050, 48000)
        currentStereo = settings.stereoAudio
        val channelMask = if (currentStereo) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val channels = if (currentStereo) 2 else 1
        val minBufBytes = AudioTrack.getMinBufferSize(
            currentSampleRate,
            channelMask,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(currentSampleRate)
                    .setChannelMask(channelMask)
                    .build(),
            )
            .setBufferSizeInBytes(minBufBytes * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = runCatching { builder.build() }.getOrNull() ?: return
        track.setVolume(volumeGain)
        track.play()
        audioTrack = track
        running.set(true)
        paused.set(false)

        val framesPerChunk = 512
        val pcmBuffer = ShortArray(framesPerChunk * channels)
        workerThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            while (running.get()) {
                if (paused.get()) {
                    try {
                        Thread.sleep(16)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }
                val framesRead = mameCore.pullAudioSamples(pcmBuffer, framesPerChunk)
                if (framesRead > 0) {
                    val sampleCount = framesRead * channels
                    track.write(pcmBuffer, 0, sampleCount)
                } else {
                    try {
                        Thread.sleep(8)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            }
        }, "AFBN-AudioThread").apply { start() }
    }

    fun updateVolume(volume: Float) {
        volumeGain = volume.coerceIn(0f, 1f)
        audioTrack?.setVolume(volumeGain)
    }

    fun pause() {
        paused.set(true)
        runCatching { audioTrack?.pause() }
    }

    fun resume() {
        if (running.get()) {
            paused.set(false)
            runCatching { audioTrack?.play() }
        }
    }

    fun stop() {
        running.set(false)
        paused.set(false)
        workerThread?.interrupt()
        workerThread = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
    }
}
