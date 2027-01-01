package com.smartcal.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural PCM ambient soundscape synthesizer for the Focus Pomodoro Studio.
 * Supports: "off", "rain" (soft rain wash + stochastic droplets), "waves" (ocean surf LFO),
 * and "brown" (deep warm 1/f^2 focus noise). Zero audio asset size overhead.
 */
class OfflineSoundEngine {
    @Volatile
    private var activeMode: String = "off"
    private var worker: Thread? = null

    fun setMode(mode: String) {
        val target = mode.lowercase()
        if (target == activeMode) return
        stop()
        if (target == "off") return
        activeMode = target
        val thread = Thread({ runSynthLoop(target) }, "SmartCal-AmbientAudio").apply {
            isDaemon = true
        }
        worker = thread
        thread.start()
    }

    fun stop() {
        activeMode = "off"
        worker?.interrupt()
        worker = null
    }

    private fun runSynthLoop(mode: String) {
        val sampleRate = 22_050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                .build()

            track.play()
            val chunk = ShortArray(1024)
            val rng = Random(System.nanoTime())
            var brown = 0.0
            var lp = 0.0
            var dropEnv = 0.0
            var phase = 0.0
            var fadeIn = 0.0

            while (activeMode == mode && !Thread.currentThread().isInterrupted) {
                for (i in chunk.indices) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    fadeIn = (fadeIn + 0.00008).coerceAtMost(1.0)
                    val sample: Double = when (mode) {
                        "rain" -> {
                            lp = lp * 0.82 + white * 0.18
                            if (rng.nextDouble() < 0.0022) {
                                dropEnv = rng.nextDouble(0.25, 0.55)
                            }
                            dropEnv *= 0.985
                            (lp * 0.32 + white * dropEnv * 0.28) * fadeIn
                        }
                        "waves" -> {
                            brown = ((brown + 0.025 * white) / 1.025).coerceIn(-1.0, 1.0)
                            phase += (2.0 * PI * 0.11) / sampleRate
                            if (phase > 2.0 * PI) phase -= 2.0 * PI
                            val swell = 0.22 + 0.78 * ((sin(phase) + 1.0) * 0.5)
                            lp = lp * 0.90 + white * 0.10
                            (brown * 0.42 * swell + lp * 0.12 * swell * swell) * fadeIn
                        }
                        else -> { // "brown" deep focus noise
                            brown = ((brown + 0.02 * white) / 1.02).coerceIn(-1.0, 1.0)
                            (brown * 0.46) * fadeIn
                        }
                    }
                    chunk[i] = (sample.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                val written = track.write(chunk, 0, chunk.size)
                if (written < 0) break
            }
        } catch (_: Exception) {
            // Audio hardware unavailable in headless/muted environments — fail silently.
        } finally {
            try {
                track?.pause()
                track?.flush()
                track?.release()
            } catch (_: Exception) {}
        }
    }
}
