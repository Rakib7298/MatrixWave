/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils.playlist

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.beatwave.music.db.MusicDatabase
import com.beatwave.music.db.entities.PlaylistEntity
import com.beatwave.music.db.entities.PlaylistSong
import com.beatwave.music.db.entities.PlaylistSongMap
import com.beatwave.music.db.entities.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Bridges Android SAF document URIs with [PlaylistFileCodec] and [MusicDatabase]
 * for safe local M3U / M3U8 / PLS playlist import and export.
 */
object LocalPlaylistIoManager {

    data class ImportSummary(
        val playlistName: String,
        val matchedTracks: Int,
        val totalEntries: Int,
        val skippedInvalid: Int,
    )

    suspend fun importFromUri(
        context: Context,
        database: MusicDatabase,
        uri: Uri,
    ): Result<ImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(context, uri) ?: "Imported Playlist"
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(PlaylistFileCodec.MAX_INPUT_BYTES + 1)
                var total = 0
                while (total < buffer.size) {
                    val read = input.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                if (total > PlaylistFileCodec.MAX_INPUT_BYTES) {
                    throw IllegalArgumentException("Playlist file is larger than 2 MB.")
                }
                buffer.copyOf(total)
            } ?: throw IllegalStateException("Could not open playlist file.")

            val parsed = PlaylistFileCodec.parse(
                rawContent = rawBytes.toString(Charsets.UTF_8),
                fileNameHint = displayName,
            )

            val librarySongs = database.allSongs().first()
            val byId = librarySongs.associateBy { it.id }
            val byNormalizedTitle = librarySongs.groupBy { normalizeKey(it.title) }

            val matchedSongIds = mutableListOf<String>()
            val seenIds = hashSetOf<String>()

            for (entry in parsed.entries) {
                val matched: Song? =
                    byId[entry.location]
                        ?: matchByTitleOrFilename(entry, byNormalizedTitle, librarySongs)

                if (matched != null && seenIds.add(matched.id)) {
                    matchedSongIds.add(matched.id)
                }
            }

            val cleanName = displayName
                .substringBeforeLast('.')
                .ifBlank { "Imported Playlist" }

            val playlistEntity = PlaylistEntity(
                name = cleanName,
                isLocal = true,
            )

            database.withTransaction {
                insert(playlistEntity)
                matchedSongIds.forEachIndexed { index, songId ->
                    insert(
                        PlaylistSongMap(
                            playlistId = playlistEntity.id,
                            songId = songId,
                            position = index,
                        ),
                    )
                }
            }

            ImportSummary(
                playlistName = cleanName,
                matchedTracks = matchedSongIds.size,
                totalEntries = parsed.entries.size,
                skippedInvalid = parsed.skippedInvalidCount,
            )
        }.onFailure { err ->
            Timber.e(err, "Failed to import playlist from %s", uri)
        }
    }

    suspend fun exportToUri(
        context: Context,
        destinationUri: Uri,
        songs: List<PlaylistSong>,
        format: PlaylistFileCodec.Format = PlaylistFileCodec.Format.M3U8,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = songs.map { item ->
                val song = item.song
                PlaylistFileCodec.Entry(
                    location = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name }.ifBlank { null },
                    durationSeconds = song.song.duration,
                    isNetworkUrl = song.id.startsWith("http://") || song.id.startsWith("https://"),
                )
            }
            val payload = when (format) {
                PlaylistFileCodec.Format.PLS -> PlaylistFileCodec.serializeToPls(entries)
                PlaylistFileCodec.Format.M3U,
                PlaylistFileCodec.Format.M3U8,
                -> PlaylistFileCodec.serializeToM3u8(entries)
            }

            context.contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not open destination file for writing.")

            entries.size
        }.onFailure { err ->
            Timber.e(err, "Failed to export playlist to %s", destinationUri)
        }
    }

    private fun matchByTitleOrFilename(
        entry: PlaylistFileCodec.Entry,
        byNormalizedTitle: Map<String, List<Song>>,
        allSongs: List<Song>,
    ): Song? {
        val candidateTitle = entry.title?.let(::normalizeKey)
        if (!candidateTitle.isNullOrBlank()) {
            val matches = byNormalizedTitle[candidateTitle].orEmpty()
            if (matches.size == 1) return matches.first()
            if (matches.size > 1 && !entry.artist.isNullOrBlank()) {
                val targetArtist = normalizeKey(entry.artist)
                matches.firstOrNull { song ->
                    song.artists.any { normalizeKey(it.name).contains(targetArtist) }
                }?.let { return it }
            }
            if (matches.isNotEmpty()) return matches.first()
        }

        // Fallback: compare base filename without extension against song titles.
        val fileStem = entry.location
            .replace('\\', '/')
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .let(::normalizeKey)
        if (fileStem.isBlank()) return null

        return byNormalizedTitle[fileStem]?.firstOrNull()
            ?: allSongs.firstOrNull { normalizeKey(it.title) == fileStem }
    }

    private fun normalizeKey(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
