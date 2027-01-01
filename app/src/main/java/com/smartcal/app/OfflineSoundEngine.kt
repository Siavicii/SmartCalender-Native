package com.smartcal.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural PCM ambient soundscape synthesizer for the Focus Pomodoro Studio.
 * Three clearly different soundscapes (they previously shared one brown-noise
 * base and sounded alike):
 *  - "rain":  bright high-passed hiss + frequent short droplet patter, steady level.
 *  - "waves": deep surf that swells and recedes on an ~9 s cycle with foam
 *             noise at the crest and near-silence in the trough.
 *  - "brown": deep warm 1/f^2 rumble only, no hiss, no patter, constant.
 * Zero audio asset size overhead.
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
            var lp1 = 0.0
            var lp2 = 0.0
            var hpPrevIn = 0.0
            var hpPrevOut = 0.0
            var dropEnv = 0.0
            var dropTone = 0.0
            var dropPhase = 0.0
            var phase = 0.0
            var fadeIn = 0.0

            while (activeMode == mode && !Thread.currentThread().isInterrupted) {
                for (i in chunk.indices) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    fadeIn = (fadeIn + 0.00008).coerceAtMost(1.0)
                    val sample: Double = when (mode) {
                        "rain" -> {
                            // Bright wash: high-pass removes the rumble entirely.
                            val hp = 0.92 * (hpPrevOut + white - hpPrevIn)
                            hpPrevIn = white; hpPrevOut = hp
                            lp1 = lp1 * 0.55 + hp * 0.45
                            // Droplet patter: short pitched pings, several per second.
                            if (rng.nextDouble() < 0.0016) {
                                dropEnv = rng.nextDouble(0.35, 0.8)
                                dropTone = rng.nextDouble(1400.0, 3400.0)
                                dropPhase = 0.0
                            }
                            dropEnv *= 0.9965
                            dropPhase += 2.0 * PI * dropTone / sampleRate
                            val ping = sin(dropPhase) * dropEnv * 0.35
                            (lp1 * 0.30 + ping) * fadeIn
                        }
                        "waves" -> {
                            // Surf: brown body + foam hiss, both gated by a slow
                            // asymmetric swell (fast rise, long recede, quiet trough).
                            brown = ((brown + 0.03 * white) / 1.03).coerceIn(-1.0, 1.0)
                            phase += (2.0 * PI * 0.11) / sampleRate
                            if (phase > 2.0 * PI) phase -= 2.0 * PI
                            val cyc = (sin(phase) + 1.0) * 0.5
                            val swell = cyc * cyc * (3.0 - 2.0 * cyc) // smoothstep
                            val hp = 0.85 * (hpPrevOut + white - hpPrevIn)
                            hpPrevIn = white; hpPrevOut = hp
                            lp1 = lp1 * 0.80 + hp * 0.20
                            val foam = lp1 * swell * swell * 0.55
                            ((brown * 0.55 + foam) * (0.06 + 0.94 * swell)) * fadeIn
                        }
                        else -> { // "brown" deep focus noise: rumble only, double low-pass
                            brown = ((brown + 0.015 * white) / 1.015).coerceIn(-1.0, 1.0)
                            lp1 = lp1 * 0.92 + brown * 0.08
                            lp2 = lp2 * 0.92 + lp1 * 0.08
                            (lp2 * 1.15) * fadeIn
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
