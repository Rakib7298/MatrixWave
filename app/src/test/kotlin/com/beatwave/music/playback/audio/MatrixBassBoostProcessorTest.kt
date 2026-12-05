@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class MatrixBassBoostProcessorTest {

    @Test
    fun zeroStrength_isBitExactPassthrough() {
        val processor = MatrixBassBoostProcessor()
        processor.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        processor.strength = 0f

        val input = buildStereoSineBuffer(freqHz = 60.0, frames = 512, amplitude = 8000.0)
        val original = shortArrayFrom(input.duplicate())

        processor.queueInput(input)
        val out = processor.getOutput()
        val processed = shortArrayFrom(out)

        assertEquals(original.size, processed.size)
        for (i in original.indices) {
            assertEquals(original[i], processed[i])
        }
    }

    @Test
    fun fullStrength_boostsLowFrequencySignalMoreThanHighFrequency() {
        val bassProc = MatrixBassBoostProcessor().apply {
            configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
            strength = 1.0f
        }
        val lowIn = buildStereoSineBuffer(freqHz = 55.0, frames = 2048, amplitude = 4000.0)
        val lowInRms = rmsOf(shortArrayFrom(lowIn.duplicate()))
        bassProc.queueInput(lowIn)
        val lowOutRms = rmsOf(shortArrayFrom(bassProc.getOutput()))

        val trebleProc = MatrixBassBoostProcessor().apply {
            configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
            strength = 1.0f
        }
        val highIn = buildStereoSineBuffer(freqHz = 5000.0, frames = 2048, amplitude = 4000.0)
        val highInRms = rmsOf(shortArrayFrom(highIn.duplicate()))
        trebleProc.queueInput(highIn)
        val highOutRms = rmsOf(shortArrayFrom(trebleProc.getOutput()))

        val lowGainRatio = lowOutRms / lowInRms
        val highGainRatio = highOutRms / highInRms

        assertTrue(
            "Expected low-freq boost ratio ($lowGainRatio) to significantly exceed high-freq ratio ($highGainRatio)",
            lowGainRatio > highGainRatio * 1.8,
        )
    }

    private fun buildStereoSineBuffer(freqHz: Double, frames: Int, amplitude: Double): ByteBuffer {
        val buf = ByteBuffer.allocateDirect(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * freqHz * i / 44_100.0) * amplitude).toInt().toShort()
            buf.putShort(s)
            buf.putShort(s)
        }
        buf.flip()
        return buf
    }

    private fun shortArrayFrom(buffer: ByteBuffer): ShortArray {
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        val count = buffer.remaining() / 2
        val result = ShortArray(count)
        for (i in 0 until count) {
            result[i] = buffer.getShort()
        }
        return result
    }

    private fun rmsOf(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSq = 0.0
        // Skip first 25% transient frames for steady-state RMS
        val start = samples.size / 4
        for (i in start until samples.size) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / (samples.size - start))
    }
}
