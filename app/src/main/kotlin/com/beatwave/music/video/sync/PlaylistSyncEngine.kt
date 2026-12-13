/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.sync

import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.data.IptvPlaylistEntity
import com.beatwave.music.video.iptv.IptvPlaylistParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class PlaylistSyncDiff(
    val channelsToUpsert: List<IptvChannelEntity>,
    val channelIdsToRemove: List<String>,
    val addedCount: Int,
    val updatedCount: Int,
    val removedCount: Int,
    val preservedFavoritesCount: Int,
)

data class DiscoveredGitPlaylist(
    val fileName: String,
    val rawUrl: String,
    val sizeBytes: Long,
)

data class PlaylistFetchPreview(
    val resolvedUrl: String,
    val suggestedName: String,
    val report: IptvPlaylistParser.ParseReport,
)

/**
 * Pure diff computation + safe HTTP/Git playlist fetcher.
 *
 * Guarantees:
 * - Preserves user favorites, custom ordering, playback counters, and health telemetry on refresh.
 * - Never deletes stored playlists when a fetch or parse fails.
 * - Never executes code from Git repositories.
 */
@Singleton
class PlaylistSyncEngine @Inject constructor() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchAndPreviewUrl(
        rawInputUrl: String,
        nameHint: String? = null,
    ): Result<PlaylistFetchPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val resolution = IptvPlaylistParser.GitPlaylistResolver.resolve(rawInputUrl.trim())
            val targetUrl = resolution.directRawUrl
                ?: throw IllegalArgumentException(
                    if (resolution.githubRepoOwner != null) {
                        "This is a GitHub repository root URL. Tap \"Discover Repo Playlists\" to choose an M3U/M3U8 file inside it."
                    } else {
                        "Invalid playlist URL. Enter a valid http:// or https:// link."
                    },
                )

            val content = downloadTextSafely(targetUrl)
            val fallbackName = nameHint?.takeIf { it.isNotBlank() }
                ?: targetUrl.substringAfterLast('/').substringBefore('?').substringBeforeLast('.')
                    .replace('_', ' ').replace('-', ' ').ifBlank { "IPTV Playlist" }

            val report = IptvPlaylistParser.parse(
                rawContent = content,
                sourceUrl = targetUrl,
                playlistNameFallback = fallbackName,
            )
            if (report.channels.isEmpty()) {
                throw IllegalStateException("No valid playable channels or streams found in this playlist.")
            }

            PlaylistFetchPreview(
                resolvedUrl = targetUrl,
                suggestedName = fallbackName,
                report = report,
            )
        }
    }

    /**
     * Discovers `.m3u` / `.m3u8` files in a public GitHub repository root (and `streams/` / `playlists/` folders)
     * strictly as read-only JSON metadata via GitHub Contents API. Never executes scripts.
     */
    suspend fun discoverGitHubPlaylists(repoUrl: String): Result<List<DiscoveredGitPlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val res = IptvPlaylistParser.GitPlaylistResolver.resolve(repoUrl.trim())
            val owner = res.githubRepoOwner
                ?: throw IllegalArgumentException("Enter a GitHub repository URL such as https://github.com/owner/repo")
            val repo = res.githubRepoName
                ?: throw IllegalArgumentException("Could not determine GitHub repository name.")

            val found = mutableListOf<DiscoveredGitPlaylist>()
            val pathsToInspect = listOf("", "streams", "playlists")
            for (subPath in pathsToInspect) {
                val apiUrl = if (subPath.isEmpty()) {
                    "https://api.github.com/repos/$owner/$repo/contents"
                } else {
                    "https://api.github.com/repos/$owner/$repo/contents/$subPath"
                }
                val body = runCatching { downloadTextSafely(apiUrl, maxBytes = 2 * 1024 * 1024) }.getOrNull()
                    ?: continue
                val arr = runCatching { JSONArray(body) }.getOrNull() ?: continue
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    if (obj.optString("type") != "file") continue
                    val name = obj.optString("name")
                    val lower = name.lowercase()
                    if (!lower.endsWith(".m3u") && !lower.endsWith(".m3u8") && !lower.endsWith(".pls")) continue
                    val dlUrl = obj.optString("download_url")
                    if (dlUrl.startsWith("https://")) {
                        found.add(
                            DiscoveredGitPlaylist(
                                fileName = if (subPath.isEmpty()) name else "$subPath/$name",
                                rawUrl = dlUrl,
                                sizeBytes = obj.optLong("size", 0L),
                            ),
                        )
                    }
                }
            }
            if (found.isEmpty()) {
                throw IllegalStateException("No .m3u or .m3u8 playlist files found in $owner/$repo (checked root, streams/, playlists/).")
            }
            found.sortedBy { it.fileName.lowercase() }
        }
    }

    private fun downloadTextSafely(
        url: String,
        maxBytes: Int = IptvPlaylistParser.MAX_PLAYLIST_BYTES,
    ): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MatrixWave/1.0.1")
            .header("Accept", "*/*")
            .build()

        httpClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Server returned HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty server response")
            val stream = body.byteStream()
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Playlist file exceeds maximum size limit (${maxBytes / (1024 * 1024)} MB).")
                }
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    companion object {
        fun buildStableChannelKey(
            tvgId: String?,
            name: String,
            groupTitle: String,
            streamUrl: String,
        ): String = when {
            !tvgId.isNullOrBlank() -> "tvg:${tvgId.trim().lowercase()}"
            name.isNotBlank() -> "name:${name.trim().lowercase()}|${groupTitle.trim().lowercase()}"
            else -> "url:${streamUrl.trim().lowercase()}"
        }

        /**
         * Dictionary-based diff between stored channels and freshly parsed channels.
         *
         * Guarantees:
         * - Matches existing channels stably by stream URL or canonical `stableKey`.
         * - Preserves persistent channel numbers, user-defined positions, favorites, favoriteOrder,
         *   and playback/health telemetry without ever rearranging existing channels.
         * - Appends brand-new channels sequentially after the existing highest number/order.
         * - Marks missing channels (`isMissing = true`) before removal so user data is never lost unexpectedly.
         */
        fun computeChannelDiff(
            playlist: IptvPlaylistEntity,
            existingChannels: List<IptvChannelEntity>,
            parsedChannels: List<IptvPlaylistParser.ParsedChannel>,
            globalMaxPersistentNumber: Int = existingChannels.maxOfOrNull { it.persistentNumber } ?: 0,
            globalMaxCustomOrder: Int = existingChannels.maxOfOrNull { it.customOrder } ?: -1,
        ): PlaylistSyncDiff {
            val now = System.currentTimeMillis()
            val existingByUrl = linkedMapOf<String, IptvChannelEntity>()
            val existingByStableKey = linkedMapOf<String, IptvChannelEntity>()
            val usedNumbers = hashSetOf<Int>()

            for (ch in existingChannels) {
                existingByUrl.putIfAbsent(ch.streamUrl, ch)
                val key = ch.stableKey.ifBlank {
                    buildStableChannelKey(ch.tvgId, ch.name, ch.groupTitle, ch.streamUrl)
                }
                existingByStableKey.putIfAbsent(key, ch)
                if (ch.persistentNumber > 0) usedNumbers.add(ch.persistentNumber)
            }

            val seenIds = hashSetOf<String>()
            val toUpsert = mutableListOf<IptvChannelEntity>()

            var added = 0
            var updated = 0
            var preservedFavorites = 0
            var nextCustomOrder = maxOf(globalMaxCustomOrder, existingChannels.maxOfOrNull { it.customOrder } ?: -1) + 1
            var nextNumber = maxOf(globalMaxPersistentNumber, usedNumbers.maxOrNull() ?: 0) + 1

            for ((index, parsed) in parsedChannels.withIndex()) {
                val parsedKey = buildStableChannelKey(parsed.tvgId, parsed.name, parsed.groupTitle, parsed.streamUrl)
                val prev = existingByUrl[parsed.streamUrl]?.takeIf { it.id !in seenIds }
                    ?: existingByStableKey[parsedKey]?.takeIf { it.id !in seenIds }

                val headersJson = com.beatwave.music.video.engine.UniversalVideoPlayerFactory.encodeHeadersJson(parsed.httpHeaders)

                if (prev != null) {
                    seenIds.add(prev.id)
                    if (prev.isFavorite) preservedFavorites++
                    val preservedNum = when {
                        prev.persistentNumber > 0 -> prev.persistentNumber
                        prev.channelNumber != null && prev.channelNumber > 0 -> prev.channelNumber
                        parsed.channelNumber != null && parsed.channelNumber > 0 && usedNumbers.add(parsed.channelNumber) -> parsed.channelNumber
                        else -> {
                            while (usedNumbers.contains(nextNumber)) nextNumber++
                            usedNumbers.add(nextNumber)
                            nextNumber++
                        }
                    }
                    val merged = prev.copy(
                        name = parsed.name,
                        streamUrl = parsed.streamUrl,
                        logoUrl = parsed.logoUrl ?: prev.logoUrl,
                        groupTitle = parsed.groupTitle,
                        country = parsed.country ?: prev.country,
                        language = parsed.language ?: prev.language,
                        channelNumber = preservedNum,
                        persistentNumber = preservedNum,
                        stableKey = prev.stableKey.ifBlank { parsedKey },
                        tvgId = parsed.tvgId ?: prev.tvgId,
                        isLiveStream = parsed.isLiveStream,
                        isMissing = false,
                        missingSince = null,
                        lastUpdatedAt = now,
                        httpHeadersJson = headersJson ?: prev.httpHeadersJson,
                    )
                    if (merged != prev) updated++
                    toUpsert.add(merged)
                } else {
                    added++
                    val order = if (existingChannels.isEmpty() && globalMaxCustomOrder < 0) index else nextCustomOrder++
                    val assignedNum = if (parsed.channelNumber != null && parsed.channelNumber > 0 && usedNumbers.add(parsed.channelNumber)) {
                        parsed.channelNumber
                    } else {
                        while (usedNumbers.contains(nextNumber)) nextNumber++
                        usedNumbers.add(nextNumber)
                        nextNumber++
                    }
                    toUpsert.add(
                        IptvChannelEntity(
                            playlistId = playlist.id,
                            name = parsed.name,
                            streamUrl = parsed.streamUrl,
                            logoUrl = parsed.logoUrl,
                            groupTitle = parsed.groupTitle,
                            country = parsed.country,
                            language = parsed.language,
                            channelNumber = assignedNum,
                            tvgId = parsed.tvgId,
                            isLiveStream = parsed.isLiveStream,
                            customOrder = order,
                            addedAt = now,
                            stableKey = parsedKey,
                            persistentNumber = assignedNum,
                            favoriteOrder = null,
                            isEnabled = true,
                            isMissing = false,
                            missingSince = null,
                            lastUpdatedAt = now,
                            httpHeadersJson = headersJson,
                        ),
                    )
                }
            }

            // Mark missing channels rather than unexpectedly deleting them during sync
            var markedMissing = 0
            for (ch in existingChannels) {
                if (ch.id !in seenIds) {
                    if (!ch.isMissing) {
                        toUpsert.add(
                            ch.copy(
                                isMissing = true,
                                missingSince = ch.missingSince ?: now,
                                lastUpdatedAt = now,
                            ),
                        )
                    }
                    markedMissing++
                }
            }

            return PlaylistSyncDiff(
                channelsToUpsert = toUpsert,
                channelIdsToRemove = emptyList(),
                addedCount = added,
                updatedCount = updated,
                removedCount = markedMissing,
                preservedFavoritesCount = preservedFavorites,
            )
        }
    }
}
