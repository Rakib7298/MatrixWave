/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils.playlist

import java.net.URI

/**
 * Safe, validated parser and serializer for local and network playlists
 * in M3U, M3U8, and PLS formats.
 *
 * Security & robustness guards:
 * - Rejects oversized payloads (> 2 MiB) and caps entry count (5,000 tracks).
 * - Rejects null bytes, control characters, and parent-directory traversal (`..`).
 * - Restricts network entries to explicit `http` or `https` schemes with a valid host.
 */
object PlaylistFileCodec {

    const val MAX_INPUT_BYTES: Int = 2 * 1024 * 1024
    const val MAX_ENTRIES: Int = 5_000

    enum class Format(val extension: String, val mimeType: String) {
        M3U8("m3u8", "audio/x-mpegurl"),
        M3U("m3u", "audio/x-mpegurl"),
        PLS("pls", "audio/x-scpls"),
    }

    data class Entry(
        val location: String,
        val title: String? = null,
        val artist: String? = null,
        val durationSeconds: Int = -1,
        val isNetworkUrl: Boolean = false,
    )

    data class ParseResult(
        val format: Format,
        val entries: List<Entry>,
        val skippedInvalidCount: Int = 0,
    )

    fun parse(
        rawContent: String,
        fileNameHint: String? = null,
    ): ParseResult {
        require(rawContent.toByteArray(Charsets.UTF_8).size <= MAX_INPUT_BYTES) {
            "Playlist file exceeds maximum supported size (${MAX_INPUT_BYTES / (1024 * 1024)} MB)"
        }

        val cleaned = rawContent.removePrefix("\uFEFF")
        val trimmedStart = cleaned.trimStart()
        val isPls = trimmedStart.startsWith("[playlist]", ignoreCase = true) ||
            fileNameHint?.endsWith(".pls", ignoreCase = true) == true

        return if (isPls) parsePls(cleaned) else parseM3u(cleaned, fileNameHint)
    }

    private fun parseM3u(content: String, fileNameHint: String?): ParseResult {
        val entries = mutableListOf<Entry>()
        var skipped = 0
        var pendingTitle: String? = null
        var pendingArtist: String? = null
        var pendingDuration = -1

        for (rawLine in content.lineSequence()) {
            if (entries.size >= MAX_ENTRIES) break
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = line.substringAfter(":", "")
                val commaIdx = payload.indexOf(',')
                if (commaIdx >= 0) {
                    val durPart = payload.substring(0, commaIdx).trim().substringBefore(' ')
                    pendingDuration = durPart.toIntOrNull() ?: -1
                    val display = payload.substring(commaIdx + 1).trim()
                    val (artist, title) = splitArtistAndTitle(display)
                    pendingArtist = artist
                    pendingTitle = title
                }
                continue
            }

            if (line.startsWith("#")) continue

            val validated = validateLocation(line)
            if (validated == null) {
                skipped++
                pendingTitle = null
                pendingArtist = null
                pendingDuration = -1
                continue
            }

            entries.add(
                Entry(
                    location = validated.location,
                    title = pendingTitle,
                    artist = pendingArtist,
                    durationSeconds = pendingDuration,
                    isNetworkUrl = validated.isNetwork,
                ),
            )
            pendingTitle = null
            pendingArtist = null
            pendingDuration = -1
        }

        val format = if (fileNameHint?.endsWith(".m3u", ignoreCase = true) == true) {
            Format.M3U
        } else {
            Format.M3U8
        }
        return ParseResult(format = format, entries = entries, skippedInvalidCount = skipped)
    }

    private fun parsePls(content: String): ParseResult {
        val files = linkedMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        val lengths = mutableMapOf<Int, Int>()

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";") || line.startsWith("[")) continue
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue

            val key = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()

            when {
                key.startsWith("File", ignoreCase = true) -> {
                    val idx = key.substring(4).toIntOrNull() ?: continue
                    if (files.size < MAX_ENTRIES) files[idx] = value
                }
                key.startsWith("Title", ignoreCase = true) -> {
                    val idx = key.substring(5).toIntOrNull() ?: continue
                    titles[idx] = value
                }
                key.startsWith("Length", ignoreCase = true) -> {
                    val idx = key.substring(6).toIntOrNull() ?: continue
                    lengths[idx] = value.toIntOrNull() ?: -1
                }
            }
        }

        val entries = mutableListOf<Entry>()
        var skipped = 0

        for ((idx, rawLocation) in files.toSortedMap()) {
            val validated = validateLocation(rawLocation)
            if (validated == null) {
                skipped++
                continue
            }
            val (artist, title) = splitArtistAndTitle(titles[idx])
            entries.add(
                Entry(
                    location = validated.location,
                    title = title,
                    artist = artist,
                    durationSeconds = lengths[idx] ?: -1,
                    isNetworkUrl = validated.isNetwork,
                ),
            )
        }

        return ParseResult(format = Format.PLS, entries = entries, skippedInvalidCount = skipped)
    }

    fun serializeToM3u8(entries: List<Entry>): String = buildString {
        appendLine("#EXTM3U")
        for (entry in entries.take(MAX_ENTRIES)) {
            val safeLocation = entry.location.replace("\r", "").replace("\n", "").trim()
            if (safeLocation.isEmpty()) continue
            val display = buildString {
                if (!entry.artist.isNullOrBlank()) {
                    append(entry.artist.trim())
                    append(" - ")
                }
                append((entry.title ?: safeLocation.substringAfterLast('/')).trim())
            }.replace("\r", "").replace("\n", " ")
            appendLine("#EXTINF:${entry.durationSeconds},$display")
            appendLine(safeLocation)
        }
    }

    fun serializeToPls(entries: List<Entry>): String = buildString {
        val valid = entries.take(MAX_ENTRIES).filter { it.location.isNotBlank() }
        appendLine("[playlist]")
        valid.forEachIndexed { idx, entry ->
            val n = idx + 1
            val safeLocation = entry.location.replace("\r", "").replace("\n", "").trim()
            val display = buildString {
                if (!entry.artist.isNullOrBlank()) {
                    append(entry.artist.trim())
                    append(" - ")
                }
                append((entry.title ?: safeLocation.substringAfterLast('/')).trim())
            }.replace("\r", "").replace("\n", " ")
            appendLine("File$n=$safeLocation")
            appendLine("Title$n=$display")
            appendLine("Length$n=${entry.durationSeconds}")
        }
        appendLine("NumberOfEntries=${valid.size}")
        appendLine("Version=2")
    }

    private data class ValidatedLocation(val location: String, val isNetwork: Boolean)

    /**
     * Validates a single playlist target. Returns null if the location is malformed or unsafe.
     */
    fun validateLocation(raw: String): ValidatedLocation? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return null
        if (trimmed.any { it == '\u0000' || (it.code in 1..31) }) return null

        val lower = trimmed.lowercase()

        // Explicit network URLs: allow http(s) only with a non-empty host.
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val host = uri.host?.trim().orEmpty()
            if (host.isEmpty()) return null
            return ValidatedLocation(trimmed, isNetwork = true)
        }

        // Content URIs produced by Android MediaStore.
        if (lower.startsWith("content://")) {
            return ValidatedLocation(trimmed, isNetwork = false)
        }

        // Reject dangerous or unsupported URI schemes (javascript:, data:, intent:, etc.).
        val colonIdx = lower.indexOf(':')
        if (colonIdx > 1) {
            val scheme = lower.substring(0, colonIdx)
            val isWindowsDrive = colonIdx == 1 && lower[0].isLetter()
            if (!isWindowsDrive && scheme != "file") {
                return null
            }
        }

        // Reject path traversal segments on local/file paths.
        val normalizedSlashes = trimmed.replace('\\', '/')
        val segments = normalizedSlashes.split('/')
        if (segments.any { it == ".." }) return null

        return ValidatedLocation(trimmed, isNetwork = false)
    }

    private fun splitArtistAndTitle(raw: String?): Pair<String?, String?> {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null to null
        val sep = clean.indexOf(" - ")
        return if (sep > 0 && sep + 3 < clean.length) {
            clean.substring(0, sep).trim() to clean.substring(sep + 3).trim()
        } else {
            null to clean
        }
    }
}
