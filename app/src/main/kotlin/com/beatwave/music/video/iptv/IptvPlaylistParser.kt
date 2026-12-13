/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.iptv

import java.net.URI

/**
 * Production IPTV & M3U / M3U8 / Git Playlist Parser with strict untrusted-input validation.
 *
 * Key capabilities:
 * - Parses standard M3U, M3U8 IPTV channel lists, and PLS playlists.
 * - Extracts full `#EXTINF` metadata (`tvg-id`, `tvg-name`, `tvg-logo`, `group-title`,
 *   `tvg-country`, `tvg-language`, `tvg-chno`), `#EXTGRP`, and stream URLs.
 * - Accurately differentiates an **HLS media/master stream** (`#EXT-X-TARGETDURATION`,
 *   `#EXT-X-STREAM-INF`, `#EXT-X-MEDIA-SEQUENCE`) from an **IPTV channel playlist**, so direct
 *   HLS streams are never misparsed as broken `.ts` segment channels.
 * - Converts GitHub/GitLab web blob URLs into raw playlist URLs safely.
 * - Never executes code or scripts; enforces payload size and entry count caps.
 */
object IptvPlaylistParser {

    const val MAX_PLAYLIST_BYTES: Int = 10 * 1024 * 1024 // 10 MiB
    const val MAX_CHANNELS: Int = 25_000

    enum class DetectedPlaylistKind {
        IPTV_M3U,
        IPTV_M3U8,
        HLS_DIRECT_STREAM,
        PLS_LIST,
        UNKNOWN,
    }

    data class ParsedChannel(
        val name: String,
        val streamUrl: String,
        val logoUrl: String? = null,
        val groupTitle: String = "General",
        val country: String? = null,
        val language: String? = null,
        val channelNumber: Int? = null,
        val tvgId: String? = null,
        val isLiveStream: Boolean = true,
        val httpHeaders: Map<String, String> = emptyMap(),
    )

    data class ParseReport(
        val kind: DetectedPlaylistKind,
        val channels: List<ParsedChannel>,
        val totalEntriesSeen: Int,
        val invalidEntryCount: Int,
        val invalidSamples: List<String> = emptyList(),
    )

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*"([^"]*)"""")

    /**
     * Parses raw playlist text. If [sourceUrl] points to an HLS master/media manifest,
     * returns a single playable [DetectedPlaylistKind.HLS_DIRECT_STREAM] channel entry.
     */
    fun parse(
        rawContent: String,
        sourceUrl: String? = null,
        playlistNameFallback: String = "Live Stream",
    ): ParseReport {
        val bytes = rawContent.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_PLAYLIST_BYTES) {
            "Playlist exceeds maximum allowed size (10 MB)."
        }

        val cleaned = rawContent.removePrefix("\uFEFF")
        val trimmed = cleaned.trimStart()
        if (trimmed.isEmpty()) {
            return ParseReport(
                kind = DetectedPlaylistKind.UNKNOWN,
                channels = emptyList(),
                totalEntriesSeen = 0,
                invalidEntryCount = 0,
            )
        }

        // 1. Detect HLS media or master stream manifest (NOT an IPTV channel list!)
        if (isHlsStreamManifest(cleaned)) {
            val validDirect = sourceUrl?.let(::validateStreamUrl)
            return if (validDirect != null) {
                ParseReport(
                    kind = DetectedPlaylistKind.HLS_DIRECT_STREAM,
                    channels = listOf(
                        ParsedChannel(
                            name = playlistNameFallback.ifBlank { "HLS Stream" },
                            streamUrl = validDirect,
                            groupTitle = "HLS Stream",
                            isLiveStream = !cleaned.contains("#EXT-X-ENDLIST", ignoreCase = true),
                        ),
                    ),
                    totalEntriesSeen = 1,
                    invalidEntryCount = 0,
                )
            } else {
                ParseReport(
                    kind = DetectedPlaylistKind.HLS_DIRECT_STREAM,
                    channels = emptyList(),
                    totalEntriesSeen = 1,
                    invalidEntryCount = 1,
                    invalidSamples = listOf("Local HLS media manifest has no remote stream URL"),
                )
            }
        }

        // 2. PLS playlist support
        if (trimmed.startsWith("[playlist]", ignoreCase = true) ||
            sourceUrl?.lowercase()?.substringBefore('?')?.endsWith(".pls") == true
        ) {
            return parsePls(cleaned)
        }

        // 3. Standard IPTV M3U / M3U8 channel list
        return parseM3uChannels(cleaned, sourceUrl)
    }

    /**
     * Distinguishes an HLS playback manifest (master/media playlist) from an IPTV M3U8 channel list.
     */
    fun isHlsStreamManifest(content: String): Boolean {
        val head = content.take(4096)
        val hasHlsTags = head.contains("#EXT-X-TARGETDURATION", ignoreCase = true) ||
            head.contains("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) ||
            head.contains("#EXT-X-STREAM-INF", ignoreCase = true) ||
            head.contains("#EXT-X-PLAYLIST-TYPE", ignoreCase = true)
        if (!hasHlsTags) return false
        // IPTV channel lists use `#EXTINF:-1` with `tvg-` or `group-title` attributes;
        // HLS media manifests use positive segment durations (`#EXTINF:6.006,`) and segment URIs.
        val looksLikeIptvChannelAttrs = head.contains("tvg-id=", ignoreCase = true) ||
            head.contains("tvg-logo=", ignoreCase = true) ||
            head.contains("group-title=", ignoreCase = true)
        return !looksLikeIptvChannelAttrs
    }

    private fun parseM3uChannels(content: String, sourceUrl: String?): ParseReport {
        val channels = mutableListOf<ParsedChannel>()
        val invalidSamples = mutableListOf<String>()
        var totalSeen = 0
        var invalidCount = 0

        var pendingAttrs: Map<String, String> = emptyMap()
        var pendingName: String? = null
        var pendingDuration: Int = -1
        var pendingGroup: String? = null
        val pendingHeaders = mutableMapOf<String, String>()
        val seenUrls = hashSetOf<String>()

        for (rawLine in content.lineSequence()) {
            if (channels.size >= MAX_CHANNELS) break
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val body = line.substringAfter(":", "")
                    // Split last comma outside quotes to safely extract display channel name
                    val splitIdx = findExtInfTitleComma(body)
                    val metaPart = if (splitIdx >= 0) body.substring(0, splitIdx) else body
                    val titlePart = if (splitIdx >= 0) body.substring(splitIdx + 1).trim() else ""

                    pendingDuration = metaPart.trim().substringBefore(' ').substringBefore(',').toDoubleOrNull()?.toInt() ?: -1
                    pendingAttrs = extractAttributes(metaPart)
                    pendingName = titlePart.ifBlank { pendingAttrs["tvg-name"] }
                }

                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    pendingGroup = line.substringAfter(":").trim().takeIf { it.isNotEmpty() }
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":").trim()
                    val k = opt.substringBefore('=', "").trim().lowercase()
                    val v = opt.substringAfter('=', "").trim()
                    if (v.isNotEmpty()) {
                        when (k) {
                            "http-user-agent" -> pendingHeaders["User-Agent"] = v
                            "http-referrer", "http-referer" -> pendingHeaders["Referer"] = v
                            "http-origin" -> pendingHeaders["Origin"] = v
                        }
                    }
                }

                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val prop = line.substringAfter(":").trim()
                    if (prop.startsWith("inputstream.adaptive.stream_headers=", ignoreCase = true)) {
                        prop.substringAfter('=').split('&').forEach { pair ->
                            val hk = pair.substringBefore('=', "").trim()
                            val hv = pair.substringAfter('=', "").trim()
                            if (hk.isNotEmpty() && hv.isNotEmpty()) pendingHeaders[hk] = hv
                        }
                    }
                }

                line.startsWith("#") -> {
                    // Ignore remaining comments / tags safely
                }

                else -> {
                    totalSeen++
                    val validUrl = validateStreamUrl(line)
                    if (validUrl == null) {
                        invalidCount++
                        if (invalidSamples.size < 10) invalidSamples.add(line.take(120))
                    } else if (seenUrls.add(validUrl.lowercase())) {
                        val group = pendingAttrs["group-title"]?.takeIf { it.isNotBlank() }
                            ?: pendingGroup
                            ?: "General"
                        val name = pendingName?.takeIf { it.isNotBlank() }
                            ?: pendingAttrs["tvg-name"]?.takeIf { it.isNotBlank() }
                            ?: validUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Channel ${channels.size + 1}" }
                        val logo = pendingAttrs["tvg-logo"]?.let(::validateLogoUrl)
                        val chNo = pendingAttrs["tvg-chno"]?.toIntOrNull()
                            ?: pendingAttrs["channel-id"]?.toIntOrNull()

                        channels.add(
                            ParsedChannel(
                                name = name,
                                streamUrl = validUrl,
                                logoUrl = logo,
                                groupTitle = group,
                                country = pendingAttrs["tvg-country"]?.takeIf { it.isNotBlank() },
                                language = pendingAttrs["tvg-language"]?.takeIf { it.isNotBlank() },
                                channelNumber = chNo,
                                tvgId = pendingAttrs["tvg-id"]?.takeIf { it.isNotBlank() },
                                isLiveStream = pendingDuration <= 0,
                                httpHeaders = pendingHeaders.toMap(),
                            ),
                        )
                    }
                    pendingAttrs = emptyMap()
                    pendingName = null
                    pendingDuration = -1
                    pendingGroup = null
                    pendingHeaders.clear()
                }
            }
        }

        val kind = if (sourceUrl?.lowercase()?.substringBefore('?')?.endsWith(".m3u8") == true) {
            DetectedPlaylistKind.IPTV_M3U8
        } else {
            DetectedPlaylistKind.IPTV_M3U
        }
        return ParseReport(
            kind = kind,
            channels = channels,
            totalEntriesSeen = totalSeen,
            invalidEntryCount = invalidCount,
            invalidSamples = invalidSamples,
        )
    }

    private fun parsePls(content: String): ParseReport {
        val files = linkedMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        val lengths = mutableMapOf<Int, Int>()

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";") || line.startsWith("[")) continue
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val k = line.substring(0, eq).trim()
            val v = line.substring(eq + 1).trim()
            when {
                k.startsWith("File", ignoreCase = true) -> k.substring(4).toIntOrNull()?.let { files[it] = v }
                k.startsWith("Title", ignoreCase = true) -> k.substring(5).toIntOrNull()?.let { titles[it] = v }
                k.startsWith("Length", ignoreCase = true) -> k.substring(6).toIntOrNull()?.let { lengths[it] = v.toIntOrNull() ?: -1 }
            }
        }

        val channels = mutableListOf<ParsedChannel>()
        val invalidSamples = mutableListOf<String>()
        var invalidCount = 0

        for ((idx, rawUrl) in files.toSortedMap()) {
            if (channels.size >= MAX_CHANNELS) break
            val valid = validateStreamUrl(rawUrl)
            if (valid == null) {
                invalidCount++
                if (invalidSamples.size < 10) invalidSamples.add(rawUrl.take(120))
                continue
            }
            channels.add(
                ParsedChannel(
                    name = titles[idx]?.takeIf { it.isNotBlank() } ?: "Channel $idx",
                    streamUrl = valid,
                    groupTitle = "General",
                    isLiveStream = (lengths[idx] ?: -1) <= 0,
                ),
            )
        }
        return ParseReport(
            kind = DetectedPlaylistKind.PLS_LIST,
            channels = channels,
            totalEntriesSeen = files.size,
            invalidEntryCount = invalidCount,
            invalidSamples = invalidSamples,
        )
    }

    private fun findExtInfTitleComma(text: String): Int {
        var inQuotes = false
        var lastCommaOutsideQuotes = -1
        for (i in text.indices) {
            when (text[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) lastCommaOutsideQuotes = i
            }
        }
        return lastCommaOutsideQuotes
    }

    private fun extractAttributes(meta: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        attrRegex.findAll(meta).forEach { m ->
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].trim()
            if (value.isNotEmpty()) map[key] = value
        }
        return map
    }

    /**
     * Strict URL sanitizer for IPTV stream targets. Allows only well-formed `http://`, `https://`,
     * or `rtsp://` URLs with a non-empty host and no control characters.
     */
    fun validateStreamUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return null
        if (trimmed.any { it.code < 32 }) return null
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("rtsp://")) {
            return null
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) return null
        return trimmed
    }

    private fun validateLogoUrl(raw: String): String? {
        val trimmed = raw.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        return if (!uri.host.isNullOrBlank()) trimmed else null
    }

    /**
     * Normalizes GitHub / GitLab web file URLs into direct raw download URLs,
     * and extracts `(owner, repo)` if the user pasted a root GitHub repository URL for discovery.
     */
    object GitPlaylistResolver {
        data class GitResolution(
            val directRawUrl: String? = null,
            val githubRepoOwner: String? = null,
            val githubRepoName: String? = null,
        )

        fun resolve(inputUrl: String): GitResolution {
            val trimmed = inputUrl.trim()
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return GitResolution()
            val host = uri.host?.lowercase().orEmpty()
            val segments = uri.path.orEmpty().trim('/').split('/').filter { it.isNotEmpty() }

            return when {
                // Already raw GitHub / GitLab file
                host == "raw.githubusercontent.com" -> GitResolution(directRawUrl = trimmed)

                // https://github.com/{owner}/{repo}/blob/{branch}/{path...}
                host == "github.com" && segments.size >= 5 && segments[2] == "blob" -> {
                    val owner = segments[0]
                    val repo = segments[1]
                    val branch = segments[3]
                    val filePath = segments.drop(4).joinToString("/")
                    GitResolution(directRawUrl = "https://raw.githubusercontent.com/$owner/$repo/$branch/$filePath")
                }

                // https://github.com/{owner}/{repo}/raw/{branch}/{path...}
                host == "github.com" && segments.size >= 5 && segments[2] == "raw" -> {
                    val owner = segments[0]
                    val repo = segments[1]
                    val branch = segments[3]
                    val filePath = segments.drop(4).joinToString("/")
                    GitResolution(directRawUrl = "https://raw.githubusercontent.com/$owner/$repo/$branch/$filePath")
                }

                // https://github.com/{owner}/{repo} -> discover .m3u / .m3u8 files safely via GitHub Contents API
                host == "github.com" && segments.size >= 2 -> {
                    val owner = segments[0]
                    val repo = segments[1].removeSuffix(".git")
                    GitResolution(githubRepoOwner = owner, githubRepoName = repo)
                }

                // https://gitlab.com/{group}/{project}/-/blob/{branch}/{path...}
                host == "gitlab.com" && segments.contains("blob") -> {
                    GitResolution(directRawUrl = trimmed.replace("/-/blob/", "/-/raw/"))
                }

                else -> GitResolution(directRawUrl = validateStreamUrl(trimmed))
            }
        }
    }
}
