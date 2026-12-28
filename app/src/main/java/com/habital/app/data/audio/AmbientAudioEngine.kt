package com.habital.app.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure-Kotlin offline ambient synthesizer using AudioTrack (API 21+ safe).
 * Adds 0 KB of bundled audio files, requires zero extra permissions, and uses
 * no foreground service or wake locks.
 */
class AmbientAudioEngine {
    @Volatile
    private var currentMix: AmbientMixState = AmbientMixState()

    @Volatile
    private var running: Boolean = false

    private var audioThread: Thread? = null
    private val lock = Any()

    fun updateState(mix: AmbientMixState) {
        val safe = mix.clamped()
        currentMix = safe
        if (safe.hasActiveAudio) {
            startIfNeeded()
        } else {
            stop()
        }
    }

    fun startIfNeeded() {
        synchronized(lock) {
            if (running) return
            running = true
            val thread = Thread({ renderLoop() }, "HabitalAmbientAudio").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY + 1
            }
            audioThread = thread
            thread.start()
        }
    }

    fun stop() {
        val toJoin: Thread?
        synchronized(lock) {
            running = false
            toJoin = audioThread
            audioThread = null
        }
        toJoin?.interrupt()
    }

    fun release() {
        stop()
    }

    @Suppress("DEPRECATION")
    private fun renderLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSamples = maxOf(CHUNK_SAMPLES, minBufBytes / 2)
        val buffer = ShortArray(bufferSamples)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bufferSamples * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running = false
            return
        }

        val rng = Random()
        var rainFilter = 0f
        var windFilter = 0f
        var windPhase = 0.0
        var wavePhase = 0.0
        var fireFilter = 0f
        var crackleTimer = 0
        var cricketPhase = 0.0
        var cricketLfo = 0.0

        try {
            track.play()
            while (running && !Thread.currentThread().isInterrupted) {
                val mix = currentMix
                if (!mix.hasActiveAudio) break

                val rainGain = mix.rain * 0.22f
                val windGain = mix.wind * 0.30f
                val fireGain = mix.campfire * 0.28f
                val cricketGain = mix.crickets * 0.08f
                val waveGain = mix.waves * 0.26f

                for (i in buffer.indices) {
                    var sample = 0f

                    if (rainGain > 0f) {
                        val white = rng.nextFloat() * 2f - 1f
                        rainFilter += 0.22f * (white - rainFilter)
                        sample += rainFilter * rainGain
                    }

                    if (windGain > 0f) {
                        val white = rng.nextFloat() * 2f - 1f
                        windFilter += 0.025f * (white - windFilter)
                        windPhase += 0.00018
                        val swell = (0.65 + 0.35 * sin(windPhase)).toFloat()
                        sample += windFilter * windGain * swell
                    }

                    if (fireGain > 0f) {
                        val white = rng.nextFloat() * 2f - 1f
                        fireFilter += 0.06f * (white - fireFilter)
                        var crackle = 0f
                        if (crackleTimer <= 0) {
                            if (rng.nextInt(3200) == 0) {
                                crackleTimer = 18 + rng.nextInt(40)
                            }
                        } else {
                            crackle = (rng.nextFloat() * 2f - 1f) * (crackleTimer / 58f) * 1.4f
                            crackleTimer--
                        }
                        sample += (fireFilter * 0.8f + crackle) * fireGain
                    }

                    if (cricketGain > 0f) {
                        cricketLfo += 0.0014
                        val gate = sin(cricketLfo)
                        if (gate > 0.2) {
                            cricketPhase += (2.0 * PI * 3850.0) / SAMPLE_RATE
                            val chirp = sin(cricketPhase) * (gate - 0.2)
                            sample += chirp.toFloat() * cricketGain
                        }
                    }

                    if (waveGain > 0f) {
                        val white = rng.nextFloat() * 2f - 1f
                        windFilter += 0.015f * (white - windFilter)
                        wavePhase += 0.00028
                        val tide = ((sin(wavePhase) + 1.0) * 0.5).toFloat()
                        val shaped = tide * tide
                        sample += windFilter * waveGain * (0.25f + 0.75f * shaped)
                    }

                    val clamped = (sample * MASTER_GAIN).coerceIn(-0.95f, 0.95f)
                    buffer[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                }

                track.write(buffer, 0, buffer.size)
            }
        } catch (_: Throwable) {
            // Stop quietly if audio hardware rejects playback or thread is interrupted.
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            synchronized(lock) {
                if (audioThread == Thread.currentThread()) {
                    audioThread = null
                }
                running = false
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 22050
        private const val CHUNK_SAMPLES = 2048
        private const val MASTER_GAIN = 0.75f
    }
}
