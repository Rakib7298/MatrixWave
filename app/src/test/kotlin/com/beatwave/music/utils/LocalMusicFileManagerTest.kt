package com.beatwave.music.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMusicFileManagerTest {

    @Test
    fun `normalizeRelativeAudioFolder preserves valid scoped roots and prevents traversal`() {
        assertEquals("Music", LocalMusicFileManager.normalizeRelativeAudioFolder(""))
        assertEquals("Music", LocalMusicFileManager.normalizeRelativeAudioFolder("   ///   "))
        assertEquals("Music/Bollywood", LocalMusicFileManager.normalizeRelativeAudioFolder("Bollywood"))
        assertEquals("Music/Favorites/Chill", LocalMusicFileManager.normalizeRelativeAudioFolder("/music/Favorites/Chill/"))
        assertEquals("Music/Safe", LocalMusicFileManager.normalizeRelativeAudioFolder("../../Safe"))
        assertEquals("Podcasts/Tech", LocalMusicFileManager.normalizeRelativeAudioFolder("podcasts\\Tech"))
        assertEquals("Download/Songs", LocalMusicFileManager.normalizeRelativeAudioFolder("Downloads/Songs"))
        assertEquals("Ringtones/Custom", LocalMusicFileManager.normalizeRelativeAudioFolder("ringtones/Custom"))
    }

    @Test
    fun `scoped audio vs download folder classification is accurate`() {
        assertTrue(LocalMusicFileManager.isValidMediaStoreAudioPath("Music/Favorites"))
        assertTrue(LocalMusicFileManager.isValidMediaStoreAudioPath("Podcasts"))
        assertTrue(LocalMusicFileManager.isValidMediaStoreAudioPath("Ringtones/Alerts"))
        assertFalse(LocalMusicFileManager.isValidMediaStoreAudioPath("Download/Music"))
        assertTrue(LocalMusicFileManager.isDownloadFolderPath("Download/Music"))
        assertFalse(LocalMusicFileManager.isDownloadFolderPath("Music/Download"))
    }

    @Test
    fun `resolveUniqueFileName appends incrementing suffix case-insensitively`() {
        val existing = setOf("Mishri.mp3", "mishri (1).mp3", "Track")
        assertEquals("Bin Tere.mp3", LocalMusicFileManager.resolveUniqueFileName("Bin Tere.mp3", existing))
        assertEquals("Mishri (2).mp3", LocalMusicFileManager.resolveUniqueFileName("Mishri.mp3", existing))
        assertEquals("Track (1)", LocalMusicFileManager.resolveUniqueFileName("Track", existing))
    }

    @Test
    fun `isSameFolder ignores case and leading or trailing slashes`() {
        assertTrue(LocalMusicFileManager.isSameFolder("Music/Hindi/", "/music/hindi"))
        assertTrue(LocalMusicFileManager.isSameFolder("Download\\Songs", "download/songs/"))
        assertFalse(LocalMusicFileManager.isSameFolder("Music/Hindi", "Music/English"))
        assertFalse(LocalMusicFileManager.isSameFolder("", ""))
    }

    @Test
    fun `inferAudioMimeType handles common formats and fallback`() {
        assertEquals("audio/mpeg", LocalMusicFileManager.inferAudioMimeType("Mishri.MP3"))
        assertEquals("audio/flac", LocalMusicFileManager.inferAudioMimeType("Lossless.flac"))
        assertEquals("audio/mp4", LocalMusicFileManager.inferAudioMimeType("Song.m4a"))
        assertEquals("audio/wav", LocalMusicFileManager.inferAudioMimeType("Master.wav"))
        assertEquals("audio/opus", LocalMusicFileManager.inferAudioMimeType("Voice.opus"))
        assertEquals("audio/ogg", LocalMusicFileManager.inferAudioMimeType("unknown.bin", "audio/ogg"))
        assertEquals("audio/mpeg", LocalMusicFileManager.inferAudioMimeType("unknown.bin", "application/octet-stream"))
    }

    @Test
    fun `formatFileSize formats bytes cleanly`() {
        assertEquals("Unknown size", LocalMusicFileManager.formatFileSize(0L))
        assertEquals("512 KB", LocalMusicFileManager.formatFileSize(512 * 1024L))
        assertEquals("4.5 MB", LocalMusicFileManager.formatFileSize((4.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `LocalArtworkFallback resolves deterministic opaque 3-color atmospheric palettes`() {
        val first = LocalArtworkFallback.resolveFallbackAtmosphereColors("content://media/external/audio/media/42_Mishri", isDark = true)
        val second = LocalArtworkFallback.resolveFallbackAtmosphereColors("content://media/external/audio/media/42_Mishri", isDark = true)
        assertEquals(3, first.size)
        assertEquals(first, second)
        assertTrue(first.all { it.alpha == 1f })
        assertTrue(LocalArtworkFallback.isLocalContentUri("content://media/external/audio/media/42"))
        assertTrue(LocalArtworkFallback.isLocalContentUri("file:///sdcard/Music/song.mp3"))
        assertFalse(LocalArtworkFallback.isLocalContentUri("https://lh3.googleusercontent.com/art"))
    }
}
