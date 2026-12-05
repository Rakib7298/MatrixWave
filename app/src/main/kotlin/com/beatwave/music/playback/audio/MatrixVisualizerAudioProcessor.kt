/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Immutable real-time audio analysis frame computed from actual ExoPlayer PCM buffers.
 *
 * @property bands 32 log-spaced frequency spectrum magnitudes normalized in `0f..1f`.
 * @property waveform 64 time-domain PCM samples normalized in `-1f..1f`.
 * @property leftRms Left-channel RMS level in `0f..1f`.
 * @property rightRms Right-channel RMS level in `0f..1f`.
 * @property bassEnergy Low-frequency energy (`bands[0..5]`) in `0f..1f`.
 * @property midEnergy Mid-frequency energy (`bands[6..18]`) in `0f..1f`.
 * @property trebleEnergy High-frequency energy (`bands[19..31]`) in `0f..1f`.
 */
data class VisualizerFrame(
    val bands: FloatArray = FloatArray(BAND_COUNT),
    val waveform: FloatArray = FloatArray(WAVEFORM_POINTS),
    val leftRms: Float = 0f,
    val rightRms: Float = 0f,
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val trebleEnergy: Float = 0f,
    val timestampMs: Long = 0L,
) {
    companion object {
        const val BAND_COUNT = 32
        const val WAVEFORM_POINTS = 64
        val SILENT = VisualizerFrame()
    }
}

/**
 * Process-wide bus bridging ExoPlayer's audio pipeline and Compose visualizer consumers.
 * When [activeConsumers] is zero, [MatrixVisualizerAudioProcessor] skips all FFT math
 * for zero battery / CPU overhead.
 */
object MatrixVisualizerBus {
    private val activeConsumers = AtomicInteger(0)
    private val _frames = MutableStateFlow(VisualizerFrame.SILENT)
    val frames: StateFlow<VisualizerFrame> = _frames.asStateFlow()

    val isActive: Boolean
        get() = activeConsumers.get() > 0

    fun acquire() {
        activeConsumers.incrementAndGet()
    }

    fun release() {
        val remaining = activeConsumers.decrementAndGet().coerceAtLeast(0)
        if (remaining == 0) {
            activeConsumers.set(0)
            _frames.value = VisualizerFrame.SILENT
        }
    }

    internal fun publish(frame: VisualizerFrame) {
        if (activeConsumers.get() > 0) {
            _frames.value = frame
        }
    }

    fun emitSilence() {
        _frames.value = VisualizerFrame.SILENT
    }
}

/**
 * Pure-Kotlin 256-point Radix-2 Cooley-Tukey FFT engine used by [MatrixVisualizerAudioProcessor]
 * and directly unit-testable without Android dependencies.
 */
object MatrixVisualizerFft {
    const val FFT_SIZE = 256
    private val HANN_WINDOW = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }

    /**
     * Computes 32 log-spaced normalized spectrum bands (`0f..1f`) from [FFT_SIZE] mono PCM samples (`-1f..1f`).
     */
    fun computeSpectrumBands(
        monoSamples: FloatArray,
        bandCount: Int = VisualizerFrame.BAND_COUNT,
    ): FloatArray {
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val limit = minOf(monoSamples.size, FFT_SIZE)
        for (i in 0 until limit) {
            real[i] = monoSamples[i] * HANN_WINDOW[i]
        }

        fftInPlace(real, imag)

        val halfSize = FFT_SIZE / 2
        val magnitudes = FloatArray(halfSize)
        for (bin in 1 until halfSize) {
            val mag = sqrt(real[bin] * real[bin] + imag[bin] * imag[bin]) / (FFT_SIZE * 0.25f)
            // Log compression matches human loudness perception better than linear amplitude
            magnitudes[bin] = (ln(1f + mag * 10f) / ln(11f)).coerceIn(0f, 1f)
        }

        val bands = FloatArray(bandCount)
        val minBin = 1.0
        val maxBin = (halfSize - 1).toDouble()
        val ratio = maxBin / minBin

        for (b in 0 until bandCount) {
            val startF = minBin * Math.pow(ratio, b.toDouble() / bandCount)
            val endF = minBin * Math.pow(ratio, (b + 1).toDouble() / bandCount)
            val startBin = startF.toInt().coerceIn(1, halfSize - 1)
            val endBin = endF.toInt().coerceIn(startBin, halfSize - 1)
            var peak = 0f
            for (k in startBin..endBin) {
                if (magnitudes[k] > peak) peak = magnitudes[k]
            }
            bands[b] = peak.coerceIn(0f, 1f)
        }
        return bands
    }

    internal fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val half = len shr 1
            val angleStep = -2.0 * PI / len
            val wStepR = cos(angleStep).toFloat()
            val wStepI = sin(angleStep).toFloat()
            var i = 0
            while (i < n) {
                var wR = 1f
                var wI = 0f
                for (k in 0 until half) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + half] * wR - imag[i + k + half] * wI
                    val vI = real[i + k + half] * wI + imag[i + k + half] * wR

                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + half] = uR - vR
                    imag[i + k + half] = uI - vI

                    val nextWR = wR * wStepR - wI * wStepI
                    wI = wR * wStepI + wI * wStepR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}

/**
 * Non-destructive real PCM audio tap inserted into ExoPlayer's AudioProcessor chain.
 * Works on every Android version without requiring `RECORD_AUDIO` permission,
 * for both local files and streaming playback.
 */
@UnstableApi
class MatrixVisualizerAudioProcessor : AudioProcessor {

    private var sampleRate = 0
    private var channelCount = 0
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    private val ringBuffer = FloatArray(MatrixVisualizerFft.FFT_SIZE)
    private var ringWritePos = 0
    private val smoothedBands = FloatArray(VisualizerFrame.BAND_COUNT)
    private var lastEmitMs = 0L

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val usable = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount >= 1 &&
            inputAudioFormat.sampleRate > 0

        if (!usable) {
            sampleRate = 0
            channelCount = 0
            return inputAudioFormat
        }

        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        ringBuffer.fill(0f)
        ringWritePos = 0
        return inputAudioFormat
    }

    override fun isActive(): Boolean = sampleRate > 0 && channelCount > 0

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) {
            outputBuffer = EMPTY_BUFFER
            return
        }
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val startPos = inputBuffer.position()
        val byteCount = inputBuffer.remaining()

        if (MatrixVisualizerBus.isActive && channelCount >= 1) {
            analyzePcmBuffer(inputBuffer, startPos, byteCount)
        }

        // Bit-exact passthrough to downstream audio sink
        val out = replaceOutputBuffer(byteCount)
        out.order(ByteOrder.LITTLE_ENDIAN)
        inputBuffer.position(startPos)
        out.put(inputBuffer)
        out.flip()
    }

    private fun analyzePcmBuffer(buffer: ByteBuffer, startPos: Int, byteCount: Int) {
        val frameStride = channelCount * BYTES_PER_SAMPLE
        val frameCount = byteCount / frameStride
        if (frameCount <= 0) return

        var sumLeftSq = 0.0
        var sumRightSq = 0.0

        // Decimate step if buffer is large to keep audio thread ultra-lightweight
        val step = (frameCount / MatrixVisualizerFft.FFT_SIZE).coerceAtLeast(1)
        var samplesCounted = 0

        var frame = 0
        while (frame < frameCount) {
            val offset = startPos + frame * frameStride
            val left = buffer.getShort(offset).toFloat() / 32768f
            val right = if (channelCount >= 2) {
                buffer.getShort(offset + BYTES_PER_SAMPLE).toFloat() / 32768f
            } else {
                left
            }
            val mono = (left + right) * 0.5f

            ringBuffer[ringWritePos] = mono
            ringWritePos = (ringWritePos + 1) % MatrixVisualizerFft.FFT_SIZE

            sumLeftSq += left * left
            sumRightSq += right * right
            samplesCounted++
            frame += step
        }

        val now = System.currentTimeMillis()
        if (now - lastEmitMs < MIN_EMIT_INTERVAL_MS || samplesCounted == 0) return
        lastEmitMs = now

        // Linearize circular ring buffer into chronological order
        val ordered = FloatArray(MatrixVisualizerFft.FFT_SIZE)
        val firstPart = MatrixVisualizerFft.FFT_SIZE - ringWritePos
        System.arraycopy(ringBuffer, ringWritePos, ordered, 0, firstPart)
        if (ringWritePos > 0) {
            System.arraycopy(ringBuffer, 0, ordered, firstPart, ringWritePos)
        }

        val rawBands = MatrixVisualizerFft.computeSpectrumBands(ordered)
        val outBands = FloatArray(VisualizerFrame.BAND_COUNT)
        for (i in outBands.indices) {
            val raw = rawBands[i]
            val prev = smoothedBands[i]
            // Fast attack, smooth decay for fluid visual response
            val next = if (raw > prev) prev * 0.35f + raw * 0.65f else prev * 0.78f + raw * 0.22f
            smoothedBands[i] = next
            outBands[i] = next
        }

        val waveform = FloatArray(VisualizerFrame.WAVEFORM_POINTS) { idx ->
            val srcIdx = (idx * MatrixVisualizerFft.FFT_SIZE) / VisualizerFrame.WAVEFORM_POINTS
            ordered[srcIdx]
        }

        val leftRms = (sqrt(sumLeftSq / samplesCounted).toFloat() * 1.8f).coerceIn(0f, 1f)
        val rightRms = (sqrt(sumRightSq / samplesCounted).toFloat() * 1.8f).coerceIn(0f, 1f)

        var bass = 0f
        for (i in 0..5) bass += outBands[i]
        bass /= 6f

        var mid = 0f
        for (i in 6..18) mid += outBands[i]
        mid /= 13f

        var treble = 0f
        for (i in 19..31) treble += outBands[i]
        treble /= 13f

        MatrixVisualizerBus.publish(
            VisualizerFrame(
                bands = outBands,
                waveform = waveform,
                leftRms = leftRms,
                rightRms = rightRms,
                bassEnergy = abs(bass).coerceIn(0f, 1f),
                midEnergy = abs(mid).coerceIn(0f, 1f),
                trebleEnergy = abs(treble).coerceIn(0f, 1f),
                timestampMs = now,
            ),
        )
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
        ringBuffer.fill(0f)
        ringWritePos = 0
        smoothedBands.fill(0f)
        MatrixVisualizerBus.emitSilence()
    }

    @Deprecated("Deprecated in AudioProcessor")
    override fun reset() {
        flush()
        sampleRate = 0
        channelCount = 0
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
        private const val MIN_EMIT_INTERVAL_MS = 28L // ~35 FPS cap for smooth, battery-friendly visuals
    }
}
