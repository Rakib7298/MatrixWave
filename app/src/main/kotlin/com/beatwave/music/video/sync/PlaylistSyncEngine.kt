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
        /**
         * Smart diff between previously stored channels and freshly parsed channels.
         * Preserves user favorites, custom ordering, playback stats, and measured telemetry.
         */
        fun computeChannelDiff(
            playlist: IptvPlaylistEntity,
            existingChannels: List<IptvChannelEntity>,
            parsedChannels: List<IptvPlaylistParser.ParsedChannel>,
        ): PlaylistSyncDiff {
            val existingByUrl = existingChannels.associateBy { it.streamUrl }
            val seenIds = hashSetOf<String>()
            val toUpsert = mutableListOf<IptvChannelEntity>()

            var added = 0
            var updated = 0
            var preservedFavorites = 0
            var nextCustomOrder = (existingChannels.maxOfOrNull { it.customOrder } ?: -1) + 1

            for ((index, parsed) in parsedChannels.withIndex()) {
                val prev = existingByUrl[parsed.streamUrl]
                if (prev != null) {
                    seenIds.add(prev.id)
                    if (prev.isFavorite) preservedFavorites++
                    val merged = prev.copy(
                        name = parsed.name,
                        logoUrl = parsed.logoUrl ?: prev.logoUrl,
                        groupTitle = parsed.groupTitle,
                        country = parsed.country ?: prev.country,
                        language = parsed.language ?: prev.language,
                        channelNumber = parsed.channelNumber ?: prev.channelNumber,
                        tvgId = parsed.tvgId ?: prev.tvgId,
                        isLiveStream = parsed.isLiveStream,
                    )
                    if (merged != prev) updated++
                    toUpsert.add(merged)
                } else {
                    added++
                    val order = if (existingChannels.isEmpty()) index else nextCustomOrder++
                    toUpsert.add(
                        IptvChannelEntity(
                            playlistId = playlist.id,
                            name = parsed.name,
                            streamUrl = parsed.streamUrl,
                            logoUrl = parsed.logoUrl,
                            groupTitle = parsed.groupTitle,
                            country = parsed.country,
                            language = parsed.language,
                            channelNumber = parsed.channelNumber,
                            tvgId = parsed.tvgId,
                            isLiveStream = parsed.isLiveStream,
                            customOrder = order,
                        ),
                    )
                }
            }

            // Never delete channels that were explicitly favorited by the user even if temporarily dropped upstream
            val toRemove = existingChannels
                .filter { it.id !in seenIds && !it.isFavorite }
                .map { it.id }

            return PlaylistSyncDiff(
                channelsToUpsert = toUpsert,
                channelIdsToRemove = toRemove,
                addedCount = added,
                updatedCount = updated,
                removedCount = toRemove.size,
                preservedFavoritesCount = preservedFavorites,
            )
        }
    }
}
