package com.beatwave.music.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MatrixVisualizerFftTest {

    @Test
    fun silentInput_producesZeroSpectrumBands() {
        val silence = FloatArray(MatrixVisualizerFft.FFT_SIZE)
        val bands = MatrixVisualizerFft.computeSpectrumBands(silence)

        assertEquals(VisualizerFrame.BAND_COUNT, bands.size)
        assertTrue(bands.all { it == 0f })
    }

    @Test
    fun lowFrequencySine_concentratesEnergyInLowerBands() {
        val sampleRate = 44_100.0
        val freqHz = 345.0 // Bin ~2 of 256-pt FFT at 44.1kHz
        val samples = FloatArray(MatrixVisualizerFft.FFT_SIZE) { i ->
            sin(2.0 * PI * freqHz * i / sampleRate).toFloat()
        }

        val bands = MatrixVisualizerFft.computeSpectrumBands(samples)
        val lowBandMax = bands.slice(0..5).maxOrNull() ?: 0f
        val highBandMax = bands.slice(20..31).maxOrNull() ?: 0f

        assertTrue("Expected significant low-band energy, got $lowBandMax", lowBandMax > 0.35f)
        assertTrue("Expected low-band ($lowBandMax) > high-band ($highBandMax)", lowBandMax > highBandMax * 3f)
    }

    @Test
    fun highFrequencySine_concentratesEnergyInUpperBands() {
        val sampleRate = 44_100.0
        val freqHz = 12_000.0 // Upper spectrum bin
        val samples = FloatArray(MatrixVisualizerFft.FFT_SIZE) { i ->
            sin(2.0 * PI * freqHz * i / sampleRate).toFloat()
        }

        val bands = MatrixVisualizerFft.computeSpectrumBands(samples)
        val lowBandMax = bands.slice(0..5).maxOrNull() ?: 0f
        val highBandMax = bands.slice(22..31).maxOrNull() ?: 0f

        assertTrue("Expected significant high-band energy, got $highBandMax", highBandMax > 0.35f)
        assertTrue("Expected high-band ($highBandMax) > low-band ($lowBandMax)", highBandMax > lowBandMax * 3f)
    }
}
