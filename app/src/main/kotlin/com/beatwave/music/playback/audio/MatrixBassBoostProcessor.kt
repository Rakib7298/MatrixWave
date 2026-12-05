/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Dedicated Low-Shelf Biquad Bass Boost DSP processor for ExoPlayer's audio pipeline.
 *
 * Advantages over `android.media.audiofx.BassBoost`:
 * - Zero OEM/device HAL crashes or unsupported-effect failures across API 26–36+.
 * - Smooth coefficient updates with soft-knee headroom limiting to avoid harsh clipping.
 * - Bit-exact passthrough when `strength <= 0.001f`.
 */
@UnstableApi
class MatrixBassBoostProcessor : AudioProcessor {

    /** Normalized bass boost intensity in `0f..1f` (maps to `0..+12 dB` low-shelf at 85 Hz). */
    @Volatile
    var strength: Float = 0f

    private var sampleRate = 0
    private var channelCount = 0

    private var lastAppliedStrength = -1f

    // Normalized biquad coefficients
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    // Per-channel Direct Form II Transposed filter states
    private var z1: DoubleArray = DoubleArray(0)
    private var z2: DoubleArray = DoubleArray(0)

    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val usable = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount in 1..MAX_CHANNELS &&
            inputAudioFormat.sampleRate > 0

        if (!usable) {
            sampleRate = 0
            channelCount = 0
            z1 = DoubleArray(0)
            z2 = DoubleArray(0)
            return inputAudioFormat
        }

        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        z1 = DoubleArray(channelCount)
        z2 = DoubleArray(channelCount)
        lastAppliedStrength = -1f
        return inputAudioFormat
    }

    override fun isActive(): Boolean = sampleRate > 0 && channelCount > 0

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) {
            outputBuffer = EMPTY_BUFFER
            return
        }
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val out = replaceOutputBuffer(inputBuffer.remaining())
        out.order(ByteOrder.LITTLE_ENDIAN)

        val clampedStrength = strength.coerceIn(0f, 1f)
        if (clampedStrength <= 0.001f || sampleRate <= 0 || channelCount <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        if (clampedStrength != lastAppliedStrength) {
            recomputeLowShelfCoefficients(sampleRate, clampedStrength * MAX_GAIN_DB)
            lastAppliedStrength = clampedStrength
        }

        val frameCount = inputBuffer.remaining() / BYTES_PER_SAMPLE / channelCount
        val basePos = inputBuffer.position()
        // Mild pre-attenuation scales gently with boost so headroom stays clean before soft-limiting
        val preGain = 1.0 / (1.0 + clampedStrength * 0.25)

        for (frame in 0 until frameCount) {
            val frameOffset = basePos + frame * channelCount * BYTES_PER_SAMPLE
            for (ch in 0 until channelCount) {
                val rawSample = inputBuffer.getShort(frameOffset + ch * BYTES_PER_SAMPLE).toDouble() / 32768.0
                val x = rawSample * preGain
                val y = b0 * x + z1[ch]
                z1[ch] = b1 * x - a1 * y + z2[ch]
                z2[ch] = b2 * x - a2 * y

                // Soft-knee saturation prevents digital wrap/clipping at high bass boost levels
                val limited = if (y > 0.85 || y < -0.85) tanh(y) else y
                val pcm = (limited * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                out.putShort(pcm)
            }
        }

        inputBuffer.position(basePos + frameCount * channelCount * BYTES_PER_SAMPLE)
        out.flip()
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === EMPTY_BUFFER

    @Deprecated("Deprecated in AudioProcessor")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
        z1.fill(0.0)
        z2.fill(0.0)
    }

    @Deprecated("Deprecated in AudioProcessor")
    override fun reset() {
        flush()
        sampleRate = 0
        channelCount = 0
        z1 = DoubleArray(0)
        z2 = DoubleArray(0)
        lastAppliedStrength = -1f
    }

    /**
     * Robert Bristow-Johnson Audio EQ Cookbook low-shelf biquad filter at [SHELF_FREQ_HZ].
     */
    internal fun recomputeLowShelfCoefficients(fs: Int, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * SHELF_FREQ_HZ / fs.toDouble()
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * SHELF_Q)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (outputBuffer.capacity() < size) {
            outputBuffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }
        return outputBuffer
    }

    companion object {
        private val EMPTY_BUFFER: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
        private const val BYTES_PER_SAMPLE = 2
        private const val MAX_CHANNELS = 8
        const val SHELF_FREQ_HZ = 85.0
        const val SHELF_Q = 0.7071
        const val MAX_GAIN_DB = 12.0f
    }
}
