package com.habital.app.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure-Kotlin 8-channel offline ambient synthesizer using AudioTrack (API 21+ safe).
 * Uses a perceptual power curve (slider^2.2), RMS-matched channel calibration, and
 * a soft tanh limiter. Adds 0 KB of bundled audio files, requires zero permissions,
 * and uses no foreground service or wake locks.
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
    private fun createAudioTrack(bufferBytes: Int): AudioTrack {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } else {
            AudioTrack(
                AudioManager.STREAM_MUSIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
                AudioTrack.MODE_STREAM,
            )
        }
    }

    private fun renderLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSamples = maxOf(CHUNK_SAMPLES, minBufBytes / 2)
        val buffer = ShortArray(bufferSamples)

        val track = try {
            createAudioTrack(bufferSamples * 2)
        } catch (_: Throwable) {
            running = false
            return
        }

        val rng = Random()
        var rainFilter = 0f
        var windFilter = 0f
        var windPhase = 0.0
        var waveFilter = 0f
        var wavePhase = 0.0
        var fireFilter = 0f
        var crackleTimer = 0
        var cricketPhase = 0.0
        var cricketLfo = 0.0

        // Thunder state: low filtered rumble swells.
        var thunderFilter = 0f
        var thunderEnv = 0f
        var thunderWait = SAMPLE_RATE * 5

        // Stream state: bright babbling brook (band-ish difference of two low-pass filters).
        var streamLow = 0f
        var streamHigh = 0f
        var streamLfo = 0.0

        // Chimes state: sparse pentatonic sine bells with slow exponential decay.
        var chimePhase = 0.0
        var chimeFreq = PENTATONIC_HZ[0]
        var chimeEnv = 0f
        var chimeWait = SAMPLE_RATE * 3

        try {
            track.play()
            while (running && !Thread.currentThread().isInterrupted) {
                val mix = currentMix
                if (!mix.hasActiveAudio) break

                // Perceptual power curve + RMS-matched calibration per channel.
                val rainGain = AmbientMixState.perceptualGain(mix.rain) * 0.34f
                val windGain = AmbientMixState.perceptualGain(mix.wind) * 0.42f
                val fireGain = AmbientMixState.perceptualGain(mix.campfire) * 0.38f
                val cricketGain = AmbientMixState.perceptualGain(mix.crickets) * 0.14f
                val waveGain = AmbientMixState.perceptualGain(mix.waves) * 0.40f
                val thunderGain = AmbientMixState.perceptualGain(mix.thunder) * 0.58f
                val streamGain = AmbientMixState.perceptualGain(mix.stream) * 0.30f
                val chimesGain = AmbientMixState.perceptualGain(mix.chimes) * 0.18f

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
                        waveFilter += 0.015f * (white - waveFilter)
                        wavePhase += 0.00028
                        val tide = ((sin(wavePhase) + 1.0) * 0.5).toFloat()
                        val shaped = tide * tide
                        sample += waveFilter * waveGain * (0.25f + 0.75f * shaped)
                    }

                    if (thunderGain > 0f) {
                        if (thunderWait <= 0) {
                            thunderEnv = 0.85f + rng.nextFloat() * 0.15f
                            thunderWait = SAMPLE_RATE * (8 + rng.nextInt(14))
                        } else {
                            thunderWait--
                        }
                        if (thunderEnv > 0.002f) {
                            val white = rng.nextFloat() * 2f - 1f
                            thunderFilter += 0.008f * (white - thunderFilter)
                            sample += thunderFilter * thunderEnv * thunderGain
                            thunderEnv *= 0.999935f
                        }
                    }

                    if (streamGain > 0f) {
                        val white = rng.nextFloat() * 2f - 1f
                        streamLow += 0.35f * (white - streamLow)
                        streamHigh += 0.04f * (white - streamHigh)
                        streamLfo += 0.0009
                        val babble = (0.72 + 0.28 * sin(streamLfo)).toFloat()
                        sample += (streamLow - streamHigh) * babble * streamGain
                    }

                    if (chimesGain > 0f) {
                        if (chimeWait <= 0) {
                            chimeFreq = PENTATONIC_HZ[rng.nextInt(PENTATONIC_HZ.size)]
                            chimeEnv = 0.9f
                            chimeWait = SAMPLE_RATE * (3 + rng.nextInt(5))
                        } else {
                            chimeWait--
                        }
                        if (chimeEnv > 0.001f) {
                            chimePhase += (2.0 * PI * chimeFreq) / SAMPLE_RATE
                            val overtone = sin(chimePhase * 2.0) * 0.25
                            val bell = (sin(chimePhase) + overtone).toFloat()
                            sample += bell * chimeEnv * chimesGain
                            chimeEnv *= 0.99986f
                        }
                    }

                    // Soft tanh limiter keeps combined channels natural and clipping-free.
                    val limited = tanh((sample * MASTER_DRIVE).toDouble()).toFloat()
                    buffer[i] = (limited * Short.MAX_VALUE).toInt().toShort()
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
        private const val MASTER_DRIVE = 1.15f
        private val PENTATONIC_HZ = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.00, 1046.50)
    }
}
