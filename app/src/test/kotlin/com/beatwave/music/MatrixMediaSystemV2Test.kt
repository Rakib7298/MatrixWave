package com.beatwave.music

import androidx.media3.common.C
import androidx.media3.common.Format
import com.beatwave.music.ui.player.formatRealTimeAudioMetadata
import com.beatwave.music.utils.LocalAudioProperties
import com.beatwave.music.video.engine.DeviceCodecCapabilities
import com.beatwave.music.video.engine.UniversalVideoPlayerFactory
import com.beatwave.music.video.vault.VaultMediaLocker
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatrixMediaSystemV2Test {

    @Test
    fun realTimeAudioMetadataFormatsMp3AndHiResFlacAccurately() {
        val mp3Format = Format.Builder()
            .setSampleMimeType("audio/mpeg")
            .setAverageBitrate(320_000)
            .setSampleRate(44_100)
            .setChannelCount(2)
            .build()
        assertEquals(
            "320 kbps | MP3 | 44.1 kHz | Stereo",
            formatRealTimeAudioMetadata(mp3Format, null, null),
        )

        val flacProps = LocalAudioProperties(
            mimeType = "audio/flac",
            sampleRateHz = 96_000,
            channelCount = 2,
            bitrateBps = 2_800_000,
            bitsPerSample = 24,
        )
        assertEquals(
            "24-bit | FLAC | 96 kHz | Stereo",
            formatRealTimeAudioMetadata(null, null, flacProps),
        )

        val flacFormat = Format.Builder()
            .setSampleMimeType("audio/flac")
            .setSampleRate(96_000)
            .setChannelCount(2)
            .setPcmEncoding(C.ENCODING_PCM_24BIT)
            .build()
        assertEquals(
            "24-bit | FLAC | 96 kHz | Stereo",
            formatRealTimeAudioMetadata(flacFormat, null, null),
        )
    }

    @Test
    fun vaultKeystreamEncryptDecryptSupportsArbitrarySeekOffsets() {
        val masterKey = ByteArray(32) { (it * 7 + 13).toByte() }
        val vaultId = "vault-item-123".toByteArray(Charsets.UTF_8)
        val original = "Matrix Wave Player Encrypted Vault Media Payload — Seek Test 0123456789!".toByteArray(Charsets.UTF_8)

        val encrypted = original.copyOf()
        VaultMediaLocker.transformBytesInPlace(masterKey, vaultId, 0L, encrypted, 0, encrypted.size)
        // Must differ from plaintext
        assertTrue(!encrypted.contentEquals(original))

        // Full decrypt
        val decrypted = encrypted.copyOf()
        VaultMediaLocker.transformBytesInPlace(masterKey, vaultId, 0L, decrypted, 0, decrypted.size)
        assertArrayEquals(original, decrypted)

        // Random-access slice decrypt starting at non-block-aligned offset 17
        val sliceOffset = 17
        val slice = encrypted.copyOfRange(sliceOffset, encrypted.size)
        VaultMediaLocker.transformBytesInPlace(masterKey, vaultId, sliceOffset.toLong(), slice, 0, slice.size)
        assertArrayEquals(original.copyOfRange(sliceOffset, original.size), slice)
    }

    @Test
    fun headerSerializationAndContainerDetectionWorkAccurately() {
        val headers = mapOf("User-Agent" to "CustomAgent/1.0", "Referer" to "https://example.com")
        val json = UniversalVideoPlayerFactory.encodeHeadersJson(headers)
        val decoded = UniversalVideoPlayerFactory.parseHeadersJson(json)
        assertEquals(headers, decoded)

        assertEquals("HLS", DeviceCodecCapabilities.detectContainerLabel("https://cdn.test/live/stream.m3u8?token=abc"))
        assertEquals("DASH", DeviceCodecCapabilities.detectContainerLabel("https://cdn.test/vod/manifest.mpd"))
        assertEquals("RTSP", DeviceCodecCapabilities.detectContainerLabel("rtsp://cam.test/stream1"))
        assertEquals("MKV (Matroska)", DeviceCodecCapabilities.detectContainerLabel("file:///sdcard/Movies/demo.mkv"))
    }
}
